package com.multiservice.jobs;

import java.util.UUID;

public interface JobsApi {
    boolean hasActiveJob(UUID userId);
}