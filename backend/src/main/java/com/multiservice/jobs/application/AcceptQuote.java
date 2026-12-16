import org.springframework.transaction.annotation.Transactional;
@Service
class AcceptQuote {
    private final JobRepository jobs;
    private final QuoteRepository quotes;
    private final Clock clock;

    public AcceptQuote(JobRepository jobs, QuoteRepository quotes, Clock clock) {
        this.jobs = jobs;
        this.quotes = quotes;
        this.clock = clock;
    }

    @Transactional
    public void handle(AcceptQuoteCommand command) {
        Job job = jobs.findById(command.jobId())
                .orElseThrow(() -> new JobNotFound(command.jobId()));
        Quote quote = quotes.findById(command.quoteId())
                .orElseThrow(() -> new QuoteNotFound(command.quoteId()));
                
        if (!quote.jobId().equals(job.id())) {
            throw new QuoteNotBelongingToJob(quote.id(), job.id());
        }

        quote.accept(command.acceptedVia(), clock.instant(), command.stepUpProofId(), command.snapshotSha256());
        job.acceptQuote(command.actorId());
        quotes.save(quote);
        jobs.save(job);
    }
}
