import com.multiservice.jobs.domain;
public class InvalidJobTransition extends RuntimeException {
    public InvalidJobTransition(JobStatus from, JobStatus to) {
        super("Cannot transition job from " + from + " to " + to);
    }
    
}
