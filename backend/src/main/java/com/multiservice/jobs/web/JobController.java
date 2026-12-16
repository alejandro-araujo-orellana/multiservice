import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.service.annotation.GetExchange;

import jakarta.websocket.server.PathParam;

@RestController
@RequestMapping("/api/v1/jobs")
public class JobController {
    private final AcceptQuote acceptQuote;
    private final CompleteJob completeJob;
    private final CancelJob cancelJob;

    public JobController(AcceptQuote acceptQuote, CompleteJob completeJob, CancelJob cancelJob) {
        this.acceptQuote = acceptQuote;
        this.completeJob = completeJob;
        this.cancelJob = cancelJob;
    }

    @GetMapping(value = ("/{id}/complete"), method = RequestMethod.POST)
    public void completeJob(@PathParam("id") @RequestBody CompleteJobCommand command) {
        completeJob.handle(command);
    }

    @GetMapping(value = ("/{id}/cancel"), method = RequestMethod.POST)
    public void cancelJob(@PathParam("id") @RequestBody CancelJobCommand command) {
        cancelJob.handle(command);
    }

    @GetMapping(value = ("/{id}/quotes/{quoteId}/accept"), method = RequestMethod.POST)
    public void acceptQuote(@PathParam("id") @PathParam("quoteId") @RequestBody AcceptQuoteCommand command) {
        acceptQuote.handle(command);
    }
}