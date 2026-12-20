package com.multiservice.identity.domain;

import com.multiservice.shared.error.BusinessRuleViolation;

public class InvalidEmail extends BusinessRuleViolation{
    public InvalidEmail() {
        super("INVALID_EMAIL", "The provided email is invalid.");
    }
}
