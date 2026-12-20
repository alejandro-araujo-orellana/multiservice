package com.multiservice.identity.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Embeddable
public record RoleGrant(
    Instant grantedAt,
    UUID grantedBy
) {

    public RoleGrant(
        Instant grantedAt,
        UUID grantedBy
    ){
        this.grantedAt = grantedAt;
        this.grantedBy = grantedBy;
    }
}
