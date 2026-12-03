package kz.iitu.spring_lab_1.service;

import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class LoanNotificationService {
    private static final Logger log = LoggerFactory.getLogger(LoanNotificationService.class);

    @Async
    public CompletableFuture<Void> loanConfirmed(long loanId) {
        log.info("sending confirmation for loan {} on {}", loanId, Thread.currentThread().getName());
        sleepTwoSeconds();
        return CompletableFuture.completedFuture(null);
    }

    public void invokeThroughSelf(long loanId) {
        log.info("self-invocation caller on {}", Thread.currentThread().getName());
        this.loanConfirmed(loanId);
    }

    private void sleepTwoSeconds() {
        try {
            Thread.sleep(2_000);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Confirmation was interrupted", exception);
        }
    }
}
