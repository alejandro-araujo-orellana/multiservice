package com.multiservice.identity.application;

import java.util.UUID;

import com.multiservice.identity.domain.Email;
import com.multiservice.identity.domain.User;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, UUID>{
    boolean existsByEmail(Email email);
}
