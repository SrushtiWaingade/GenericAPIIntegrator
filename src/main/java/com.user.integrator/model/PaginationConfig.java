package com.user.integrator.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaginationConfig {
    private PaginationType type;
    private PaginationLocation location;

    private String cursorParam;
    private String cursorField;

    private String limitParam;

    private Integer pageSize;
}
