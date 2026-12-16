@Service
class CancelJob {

    private final JobRepository jobs;
    private final Clock clock;

    @Transactional
    public void handle(CancelJobCommand command) {
        Job job = jobs.findById(command.jobId())
                .orElseThrow(() -> new JobNotFound(command.jobId()));
        job.cancel(command.actorId());
        jobs.save(job);
    }
}