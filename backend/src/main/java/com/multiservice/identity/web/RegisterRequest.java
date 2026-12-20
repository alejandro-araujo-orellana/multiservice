package com.multiservice.identity.web;

import com.multiservice.shared.validation.MaxBytes;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest (
    @NotBlank @Email
    String email,
    @NotBlank 
    @Size(min = 8, message = "must be at least 8 characters")
    @MaxBytes(72)
    String password,
    @NotBlank
    String fullName
) {}