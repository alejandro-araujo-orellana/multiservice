import com.multiservice.jobs.application;
import java.util.UUID;
public record CompleteJobCommand (UUID jonId, UUID actorId){}