package com.user.integrator.repository;

import com.user.integrator.model.FieldMapping;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface FieldMappingRepository extends MongoRepository<FieldMapping, String> {
    List<FieldMapping> findBySystemNameIgnoreCase(String systemName);
}

