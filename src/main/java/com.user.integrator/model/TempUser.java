package com.user.integrator.model;

import java.time.Instant;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "temp_users")
public class TempUser {
    @Id
    private String id;
    private String externalSystem;
    private String externalUserId;
    private String name;
    private String email;
    private Map<String, Object> rawPayload;
    private Instant fetchedAt;
}

