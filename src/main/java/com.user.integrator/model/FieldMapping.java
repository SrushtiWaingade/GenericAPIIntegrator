package com.user.integrator.model;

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
@Document(collection = "field_mappings")
public class FieldMapping {
    @Id
    private String id;
    private String systemName;
    private String sourceField;
    private String targetField;
}

