package com.user.integrator.model;

import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.http.HttpMethod;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "api_configs")
public class ApiConfig {
    @Id
    private String id;

    private String systemName;
    private String baseUrl;
    private String endpointPath;
    private HttpMethod httpMethod;
    private Map<String, String> headers;
    private Map<String, String> queryParams;

    private Map<String, Object> bodyTemplate;
    private PaginationConfig pagination;
    private boolean enabled;
    // nango connectionId
    private String connectionId;
    private String providerKey;

    // json path to array of records in API response "$.data[*]" or "$.collection[*]"
    private String responseItemsPath;
}

