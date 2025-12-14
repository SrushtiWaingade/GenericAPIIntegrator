package com.user.integrator.service;

import com.user.integrator.model.ApiConfig;
import com.user.integrator.model.PaginationConfig;
import com.user.integrator.model.PaginationLocation;
import com.user.integrator.model.PaginationType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class GenericApiClient {

    private static final Configuration JSON_CONF = Configuration.defaultConfiguration().addOptions(Option.DEFAULT_PATH_LEAF_TO_NULL);

    private static final MediaType JSON = MediaType.get("application/json");

    private final OkHttpClient okHttpClient =
            new OkHttpClient.Builder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .readTimeout(Duration.ofSeconds(30))
                    .build();

    private final ObjectMapper objectMapper;

    public List<JsonNode> fetchAll(ApiConfig config) {

        validateConfig(config);

        PaginationConfig pagination = config.getPagination();
        PaginationType paginationType = pagination != null && pagination.getType() != null ? pagination.getType() : PaginationType.NONE;
        boolean usePagination = pagination != null && paginationType != PaginationType.NONE;

        String cursor = null;
        int offset = 0;
        List<JsonNode> collected = new ArrayList<>();

        while (true) {
            String url = buildUrl(config, pagination, usePagination, paginationType, cursor, offset);
            String bodyPayload = buildBody(config, pagination, usePagination, paginationType, cursor, offset);

            // Call the API and collect results.
            String responseBody = execute(config, url, bodyPayload);
            List<JsonNode> pageResults = extractRecords(responseBody, config.getResponseItemsPath());
            collected.addAll(pageResults);

            if (!usePagination) {
                break;
            }

            if (paginationType == PaginationType.CURSOR) {
                // read next cursor from response.
                if (StringUtils.hasText(pagination.getCursorField())) {
                    try {
                        Object next = JsonPath.using(JSON_CONF).parse(responseBody).read(pagination.getCursorField());
                        cursor = next == null ? null : Objects.toString(next, null);
                    } catch (Exception e) {
                        log.debug("No cursor found with path {}", pagination.getCursorField());
                        cursor = null;
                    }
                } else {
                    cursor = null;
                }
                if (!StringUtils.hasText(cursor)) {
                    break;
                }
            } else if (paginationType == PaginationType.OFFSET) {
                // move offset forward.
                Integer limit = pagination.getPageSize();
                if (limit == null || pageResults.size() < limit) {
                    break;
                }
                offset += limit;
            } else {
                break;
            }
        }

        return collected;
    }

    private void validateConfig(ApiConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("API config is required");
        }
        if (!StringUtils.hasText(config.getSystemName()) || !StringUtils.hasText(config.getBaseUrl())) {
            throw new IllegalArgumentException("Config must include systemName and baseUrl");
        }
        if (!StringUtils.hasText(config.getEndpointPath())) {
            throw new IllegalArgumentException("Config must include endpointPath");
        }
    }

    private void applyHeaders(ApiConfig config, Request.Builder builder) {
        if (!CollectionUtils.isEmpty(config.getHeaders())) {
            config.getHeaders().forEach(builder::header);
        }
    }

    private String resolveCursorParam(PaginationConfig pagination) {
        if (StringUtils.hasText(pagination.getCursorParam())) {
            return pagination.getCursorParam();
        }
        return pagination.getCursorField();
    }

    private String buildUrl(
            ApiConfig config, PaginationConfig pagination, boolean usePagination, PaginationType paginationType, String cursor, int offset) {
        // Build base URL, path, query params, and pagination params.
        HttpUrl base = HttpUrl.parse(config.getBaseUrl());
        if (base == null) {
            throw new IllegalArgumentException("Invalid baseUrl: " + config.getBaseUrl());
        }
        HttpUrl.Builder builder = base.newBuilder();
        String path = config.getEndpointPath();
        if (path != null && path.startsWith("/")) {
            path = path.substring(1);
        }
        if (StringUtils.hasText(path)) {
            builder.addEncodedPathSegments(path);
        }

        if (!CollectionUtils.isEmpty(config.getQueryParams())) {
            config.getQueryParams().forEach(builder::addQueryParameter);
        }

        if (usePagination && pagination != null && pagination.getLocation() != PaginationLocation.BODY) {
            if (paginationType == PaginationType.CURSOR) {
                if (StringUtils.hasText(cursor)) {
                    builder.addQueryParameter(resolveCursorParam(pagination), cursor);
                }
                if (pagination.getPageSize() != null && StringUtils.hasText(pagination.getLimitParam())) {
                    builder.addQueryParameter(pagination.getLimitParam(), Integer.toString(pagination.getPageSize()));
                }
            } else if (paginationType == PaginationType.OFFSET) {
                builder.addQueryParameter(resolveCursorParam(pagination), Integer.toString(offset));
                if (pagination.getPageSize() != null && StringUtils.hasText(pagination.getLimitParam())) {
                    builder.addQueryParameter(pagination.getLimitParam(), Integer.toString(pagination.getPageSize()));
                }
            }
        }
        return builder.build().toString();
    }

    private String buildBody(
            ApiConfig config, PaginationConfig pagination, boolean usePagination, PaginationType paginationType, String cursor, int offset) {
        // Only build a body for methods that support it.
        HttpMethod method = Optional.ofNullable(config.getHttpMethod()).orElse(HttpMethod.GET);
        boolean supportsBody = method == POST || method == PUT || method == PATCH;
        if (!supportsBody) {
            return null;
        }

        Map<String, Object> body = new HashMap<>();
        if (!CollectionUtils.isEmpty(config.getBodyTemplate())) {
            body.putAll(config.getBodyTemplate());
        }

        if (usePagination && pagination != null && pagination.getLocation() == PaginationLocation.BODY) {
            if (paginationType == PaginationType.CURSOR) {
                if (StringUtils.hasText(cursor)) {
                    body.put(resolveCursorParam(pagination), cursor);
                }
                if (pagination.getPageSize() != null && StringUtils.hasText(pagination.getLimitParam())) {
                    body.put(pagination.getLimitParam(), pagination.getPageSize());
                }
            } else if (paginationType == PaginationType.OFFSET) {
                body.put(resolveCursorParam(pagination), offset);
                if (pagination.getPageSize() != null && StringUtils.hasText(pagination.getLimitParam())) {
                    body.put(pagination.getLimitParam(), pagination.getPageSize());
                }
            }
        }

        try {
            return objectMapper.writeValueAsString(body);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize request body", e);
        }
    }




    private String execute(ApiConfig config, String url, String bodyPayload) {
        // Execute the request and return the body as text.
        HttpMethod method = Optional.ofNullable(config.getHttpMethod()).orElse(HttpMethod.GET);
        Request.Builder builder = new Request.Builder().url(url);
        applyHeaders(config, builder);

        switch (method.name()) {
            case "POST", "PUT", "PATCH" -> {
                RequestBody body = RequestBody.create(
                        bodyPayload != null ? bodyPayload : "", JSON);
                builder.method(method.name(), body);
            }
            default -> builder.get();
        }

        Request request = builder.build();

        try (Response response = okHttpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String snippet = response.body() != null ? response.body().string() : "";
                String message = "API call failed (" + response.code() + ") " + url + ": " + snippet;
                throw new IllegalStateException(message);
            }
            return response.body() != null ? response.body().string() : "";
        } catch (IOException e) {
            throw new IllegalStateException("Request error for " + url + ": " + e.getMessage(), e);
        }
    }

    private List<JsonNode> extractRecords(String responseBody, String recordsPath) {
        // Turn the raw response into a list of JsonNodes.
        if (!StringUtils.hasText(responseBody)) {
            return new ArrayList<>();
        }
        try {
            if (StringUtils.hasText(recordsPath)) {
                List<Object> nodes = JsonPath.using(JSON_CONF).parse(responseBody).read(recordsPath);
                // Normalize each object to JsonNode so the rest of the code can treat them the same.
                List<JsonNode> result = new ArrayList<>(nodes.size());
                for (Object node : nodes) {
                    result.add(objectMapper.valueToTree(node));
                }
                return result;
            }

            JsonNode root = objectMapper.readTree(responseBody);
            if (root.isArray()) {
                List<JsonNode> list = new ArrayList<>();
                root.forEach(list::add);
                return list;
            }
            return List.of(root);
        } catch (Exception e) {
            log.error("Failed to parse response items with path {}", recordsPath, e);
            return List.of();
        }
    }
}