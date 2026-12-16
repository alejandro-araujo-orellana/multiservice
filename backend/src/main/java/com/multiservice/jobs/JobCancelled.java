import com.multiservice.jobs;

public record JobCancelled(
    UUID jobId,
    UUID clientId,
    UUID technicianId
) {}