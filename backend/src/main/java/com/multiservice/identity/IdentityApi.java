package com.multiservice.identity;

import java.util.UUID;

public interface IdentityApi {
    void suspendUser(UUID userId);
    void grantTechnicianRole(UUID userId);    
}
