public enum QuoteStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
    SUPERSEDED;

    private static final Map<QuoteStatus, Set<QuoteStatus>> ALLOWED = Map.of(
        PENDING,  Set.of(ACCEPTED, REJECTED, SUPERSEDED),
        ACCEPTED, Set.of(),
        REJECTED, Set.of(),
        SUPERSEDED, Set.of()
    );

    public boolean canTransitionTo(QuoteStatus next){
        return ALLOWED.get(this).contains(next);
    }
}
