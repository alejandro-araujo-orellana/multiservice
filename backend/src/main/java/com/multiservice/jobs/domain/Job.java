@Entity
@Table(schema = "jobs", name = "jobs")
public class Job extends AbstractAggregateRoot<Job>{
    @Id private UUID id;
    private UUID serviceRequestId;
    private UUID offerId;
    private UUID clientId;
    private UUID technicianId;

    @Enumerated(EnumType.STRING) 
    private JobStatus status;
    @Enumerated(EnumType.STRING) 
    private JobOutcome outcome;

    @Embedded
    @AttributeOverride(name = "cents", column = @Column(name = "visit_fee_cents"))
    private Money visitFee;

    @Embedded
    @AttributeOverride(name = "cents", column = @Column(name = "final_amount_cents"))
    private Money finalAmount;

    @Enumerated(EnumType.STRING) @Column(name = "tier_snapshot")
    private Tier tier;

    private Instant completedAt;
    private Instant disputeWindowEndsAt;

    @Version private long version;

    protected Job() {}

    public static Job assign(
        UUID requestId,
        UUID offerId,
        UUID clientId,
        UUID technicianId,
        Money visitFee,
        Tier tier
    ){
        if(clientId.equals(technicianId)) throw new ClientCannotHireThemselves();

        var job = new Job();

        job.id = Ids.newV7();
        job.serviceRequestId = requestId;
        job.offerId = offerId;
        job.clientId = clientId;
        job.technicianId = technicianId;
        job.visitFee = visitFee;
        job.tier = tier;
        job.status = JobStatus.ASSIGNED;

        job.registerEvent(new JobAssigned(job.id, clientId, technicianId));
        return job;
    }

    public void startTrip(UUID actorId){
        requireTechnician(actorId);
        transitionTo(JobStatus.EN_ROUTE);
    }

    public void complete(UUID actorId, Money acceptedQuotesTotal, Instant now, Duration disputeWindow){
        requireTechnician(actorId);
        transitionTo(JobStatus.COMPLETED);
        this.outcome = JobOutcome.FULL_SERVICE;
        this.completedAt = now;
        this.disputeWindowEndsAt = now.plus(disputeWindow);
        this.finalAmount = visitFee.plus(acceptedQuotesTotal);
        registerEvent(new JobCompleted(id, clientId, technicianId, finalAmount, completedAt, disputeWindowEndsAt));
    }

    public void cancel(UUID actorId, Instant cancelledAt){
        if(!clientId.equals(actorId) && !technicianId.equals(actorId)){ 
            throw new NotAssignedActor(id, actorId);
        }else if(clientId.equals(actorId)){
            transitionTo(JobStatus.CANCELLED);
            registerEvent(new JobCancelled(id, clientId, technicianId, cancelledAt, CancelledBy.CLIENT));
        }else if(technicianId.equals(actorId)){
            transitionTo(JobStatus.CANCELLED);
            registerEvent(new JobCancelled(id, clientId, technicianId, cancelledAt, CancelledBy.TECHNICIAN));
        } 
    }

    public void acceptQuote(UUID clientId){
        requireClient(clientId);
        transitionTo(JobStatus.IN_PROGRESS);
    }

    public void rejectQuote(UUID clientId, Instant completedAt, Duration disputeWindow){
        requireClient(clientId);
        transitionTo(JobStatus.COMPLETED);
        this.outcome = JobOutcome.VISIT_ONLY;
        this.finalAmount = visitFee;
        this.completedAt = completedAt;
        this.disputeWindowEndsAt = completedAt.plus(disputeWindow);
        registerEvent(new JobCompleted(clientId, outcome, finalAmount, completedAt, disputeWindowEndsAt));
    }
    
    private void requireClient(UUID actorId){
        if(!clientId.equals(actorId)) throw new NotAssignedClient(id, actorId);
    }

    private void requireTechnician(UUID actorId){
        if(!technicianId.equals(actorId)) throw new NotAssignedTechnician(id, actorId);
    }

    private void transitionTo(JobStatus next){
        if(!status.canTransitionTo(next)) throw new InvalidJobTransition(status, next);
        this.status = next;
    }
} 