import com.multiservice.jobs.domain;
import java.util.UUID;
public class JobNotFound extends RuntimeException {
    public JobNotFound(UUID jobId) {
        super("Job not found: " + jobId);
    }
    
}
