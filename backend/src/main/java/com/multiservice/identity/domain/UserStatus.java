package com.multiservice.identity.domain;

import java.util.Map;
import java.util.Set;

public enum UserStatus {
    ACTIVE, SUSPENDED, PENDING_DELETION, PURGED;
    private static final Map<UserStatus, Set<UserStatus>> ALLOWED = Map.of(
        ACTIVE,             Set.of(SUSPENDED, PENDING_DELETION),
        SUSPENDED,          Set.of(ACTIVE),
        PENDING_DELETION,   Set.of(ACTIVE, PURGED),
        PURGED,             Set.of()
    );

    public boolean canTransitionTo(UserStatus next){
        return ALLOWED.get(this).contains(next);
    }
}
