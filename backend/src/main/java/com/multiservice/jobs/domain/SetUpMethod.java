public enum SetUpMethod {
    BIOMETRIC, PIN, PASSWORD;

    private static final Map<SetUpMethod, Set<SetUpMethod>> ALLOWED = Map.of(
        BIOMETRIC, Set.of(PIN, PASSWORD),
        PIN,       Set.of(BIOMETRIC, PASSWORD),
        PASSWORD,  Set.of(BIOMETRIC, PIN)
    );
}
