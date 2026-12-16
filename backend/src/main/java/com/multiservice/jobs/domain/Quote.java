import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;


@Entity
@Table(schema = "jobs", name = "quotes")
public class Quote {
    @Id private UUID id;
    private UUID jobId;
    private String description;
    private String[] photoBlobKeys;


    @Embedded
    @AttributeOverride(name = "cents", column = @Column(name = "amount_cents"))
    private Money amount;

    private Instant submittedAt;
    private Instant decidedAt;

    @Enumerated(EnumType.STRING)
    private QuoteStatus status;
    @Enumerated (EnumType.STRING)
    private StepUpMethod acceptedVia;

    private UUID stepUpProofId;

    private String snapshotSha256;

    protected Quote() {}

    public static Quote submit (
        UUID jobId,
        String description,
        Money amount,
        Instant submittedAt
    ){
        var quote = new Quote();
        quote.id = Ids.newV7();
        quote.jobId = jobId;
        quote.description = description;
        quote.status = QuoteStatus.PENDING;
        quote.amount = amount;
        quote.submittedAt = submittedAt;
        return quote;
    }

    public void accept(StepUpMethod acceptedVia, Instant decidedAt, UUID stepUpProofId, String snapshotSha256){
        transitionTo(QuoteStatus.ACCEPTED);
        this.acceptedVia = acceptedVia;
        this.decidedAt = decidedAt;
        this.stepUpProofId = stepUpProofId;
        this.snapshotSha256 = snapshotSha256;
    }

    public void reject(Instant now){
        transitionTo(QuoteStatus.REJECTED);
        this.decidedAt = now;
    }

    private void transitionTo(QuoteStatus next){
        if(!this.status.canTransitionTo(next)) throw new InvalidQuoteStatusTransition(this.status, next);
        this.status = next;
    }


    public UUID getId() {
        return id;
    }
    public UUID getJobId() {
        return jobId;
    }
    public QuoteStatus getStatus() {
        return status;
    }
}