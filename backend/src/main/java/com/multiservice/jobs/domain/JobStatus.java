public enum JobStatus {
    ASSIGNED, EN_ROUTE, ON_SITE, QUOTE_PENDING, IN_PROGRESS, COMPLETED, DISPUTED, CLOSED, CANCELLED;

    private static final Map<JobStatus, Set<JobStatus>> ALLOWED = Map.of(
        ASSIGNED,      Set.of(EN_ROUTE, CANCELLED),
        EN_ROUTE,      Set.of(ON_SITE, CANCELLED),
        ON_SITE,       Set.of(QUOTE_PENDING, CANCELLED),
        QUOTE_PENDING, Set.of(IN_PROGRESS, COMPLETED),
        IN_PROGRESS,    Set.of(QUOTE_PENDING, COMPLETED),
        COMPLETED,     Set.of(DISPUTED, CLOSED),
        DISPUTED,      Set.of(CLOSED),
        CLOSED,        Set.of(),
        CANCELLED,     Set.of()
    );

    public boolean canTransitionTo(JobStatus next){
        return ALLOWED.get(this).contains(next);
    }
}