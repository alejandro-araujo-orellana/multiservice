import com.multiservice.jobs.infrastructure;

import com.multiservice.jobs.domain.Quote;
import com.multiservice.jobs.shared.Money;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface QuoteRepository extends JpaRepository<Quote, UUID> {
    @Query("""
        SELECT COALESCE(SUM(q.amount.cents), 0) 
        FROM Quote q 
        WHERE q.jobId = :jobId AND q.status = 'ACCEPTED'
    """)
    long sumAcceptedCents(UUID jobId);
    
    default Money sumAccepted(UUID jobId){
        return new Money(sumAcceptedCents(jobId));
    }

}
