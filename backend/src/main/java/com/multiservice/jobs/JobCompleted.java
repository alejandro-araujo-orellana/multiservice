package com.multiservice.jobs;

import com.multiservice.shared.Money;
import java.util.UUID;

public record JobCompleted(
    UUID jobId,
    UUID clientId,
    UUID technicianId,
    Money finalAmount
){}