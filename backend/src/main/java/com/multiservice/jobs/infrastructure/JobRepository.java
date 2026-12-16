import com.multiservice.jobs.infrastructure;

import com.multiservice.jobs.domain.Job;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface JobRepository extends JpaRepository<Job, UUID> {
    @Query("""
        
        """);

    
}
