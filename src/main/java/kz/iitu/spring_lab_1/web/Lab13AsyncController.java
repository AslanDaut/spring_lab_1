package kz.iitu.spring_lab_1.web;

import java.util.Map;
import kz.iitu.spring_lab_1.service.LoanNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/lab13/async")
public class Lab13AsyncController {
    private static final Logger log = LoggerFactory.getLogger(Lab13AsyncController.class);
    private final LoanNotificationService notifications;

    public Lab13AsyncController(LoanNotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping("/{loanId}")
    public Map<String, Object> enqueue(@PathVariable long loanId) {
        String caller = Thread.currentThread().getName();
        notifications.loanConfirmed(loanId);
        log.info("request continued on {} after scheduling confirmation", caller);
        return Map.of("accepted", true, "callerThread", caller);
    }

    @GetMapping("/self/{loanId}")
    public Map<String, Object> selfInvocation(@PathVariable long loanId) {
        String caller = Thread.currentThread().getName();
        notifications.invokeThroughSelf(loanId);
        return Map.of("completed", true, "callerThread", caller);
    }
}
