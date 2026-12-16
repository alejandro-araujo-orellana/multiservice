@Service
class CompleteJob {

    private final JobRepository jobs;
    private final QuoteRepository quotes;
    private final Clock clock;
    private final JobsProperties props;

    public CompleteJob(JobRepository jobs, QuoteRepository quotes, Clock clock, JobsProperties props) {
        this.jobs = jobs;
        this.quotes = quotes;
        this.clock = clock;
        this.props = props;
    }

    @Transactional
    public void handle(CompleteJobCommand command) {
        Job job = jobs.findById(command.jobId())
                .orElseThrow(() -> new JobNotFound(command.jobId()));
        Money quotesTotal = quotes.sumAccepted(command.jobId());
        job.complete(command.actorId(), quotesTotal, clock.instant(), props.disputeWindow());
        jobs.save(job);
    }
}
