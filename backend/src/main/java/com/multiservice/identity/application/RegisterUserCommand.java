package com.multiservice.identity.application;

public record RegisterUserCommand (String email, String password, String fullName) {}