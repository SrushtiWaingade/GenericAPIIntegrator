package com.user.integrator.service;

import com.user.integrator.dto.FetchUsersResponse;
import com.user.integrator.exception.NotFoundException;
import com.user.integrator.model.ApiConfig;
import com.user.integrator.model.FieldMapping;
import com.user.integrator.model.TempUser;
import com.user.integrator.repository.ApiConfigRepository;
import com.user.integrator.repository.FieldMappingRepository;
import com.user.integrator.repository.TempUserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserFetchService {

    private static final Configuration JSON_CONF = Configuration.defaultConfiguration().addOptions(Option.DEFAULT_PATH_LEAF_TO_NULL);

    private final ApiConfigRepository apiConfigRepository;
    private final FieldMappingRepository fieldMappingRepository;
    private final TempUserRepository tempUserRepository;
    private final GenericApiClient genericApiClient;
    private final ObjectMapper objectMapper;

    public FetchUsersResponse fetchUsers(String systemName) {

        ApiConfig apiConfig = apiConfigRepository
                .findFirstBySystemNameIgnoreCaseAndEnabledTrue(systemName)
                .orElseThrow(() -> new NotFoundException("No API config found for system " + systemName));

        List<FieldMapping> mappings = fieldMappingRepository.findBySystemNameIgnoreCase(systemName);
        List<JsonNode> fetchedUsers = genericApiClient.fetchAll(apiConfig);

        if (CollectionUtils.isEmpty(fetchedUsers)) {
            log.info("No users found for system {}", systemName);
            return FetchUsersResponse.builder().systemName(systemName).usersFetched(0).build();
        }

        List<TempUser> userBatch = new ArrayList<>(fetchedUsers.size());

        for (JsonNode userNode : fetchedUsers) {
            TempUser user = toTempUser(systemName, userNode, mappings);
            userBatch.add(user);
        }

        tempUserRepository.saveAll(userBatch);

        int stored = userBatch.size();
        log.info("Stored {} users for system {}", stored, systemName);
        return FetchUsersResponse.builder().systemName(systemName).usersFetched(stored).build();
    }

    private TempUser toTempUser(String systemName, JsonNode userNode, List<FieldMapping> mappings) {
        String externalId = null;
        String name = null;
        String email = null;

        if (!CollectionUtils.isEmpty(mappings)) {
            DocumentContext ctx = JsonPath.using(JSON_CONF).parse(userNode.toString());
            for (FieldMapping mapping : mappings) {
                if (!StringUtils.hasText(mapping.getSourceField()) || !StringUtils.hasText(mapping.getTargetField())) {
                    continue;
                }
                Object value;
                try {
                    value = ctx.read(mapping.getSourceField());
                } catch (Exception e) {
                    log.info("error when reading value : {}", e.getMessage());
                    value = null; // if path is missing or invalid skip it
                }
                String stringValue = value != null ? Objects.toString(value, null) : null;
                switch (mapping.getTargetField().toLowerCase()) {
                    case "externalid" -> externalId = stringValue;
                    case "name" -> name = stringValue;
                    case "email" -> email = stringValue;
                    default -> {
                        // extra fields are kept in raw payload
                    }
                }
            }
        }

        Map<String, Object> raw = objectMapper.convertValue(userNode, new TypeReference<>() {});
        return TempUser.builder()
                .externalSystem(systemName)
                .externalUserId(externalId)
                .name(name)
                .email(email)
                .rawPayload(raw)
                .fetchedAt(Instant.now())
                .build();
    }
}

