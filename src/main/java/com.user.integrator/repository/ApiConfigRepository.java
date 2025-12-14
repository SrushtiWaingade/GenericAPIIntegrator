package com.user.integrator.repository;

import com.user.integrator.model.ApiConfig;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ApiConfigRepository extends MongoRepository<ApiConfig, String> {
    Optional<ApiConfig> findFirstBySystemNameIgnoreCaseAndEnabledTrue(String systemName);
}

