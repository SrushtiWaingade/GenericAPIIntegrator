package com.user.integrator.repository;

import com.user.integrator.model.TempUser;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface TempUserRepository extends MongoRepository<TempUser, String> {}

