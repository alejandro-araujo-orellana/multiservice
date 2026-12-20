package com.multiservice.identity.domain;

import com.multiservice.shared.error.ConflictException;

public class EmailAlreadyRegistered extends ConflictException {
    public EmailAlreadyRegistered() {
        super("EMAIL_ALREADY_REGISTERED", "An account with this email already exists.");
    }
}
