package com.multiservice.jobs;

import java.util.UUID;

public record JobClosed(
    UUID jobId,
    UUID clientId,
    UUID technicianId
) {}