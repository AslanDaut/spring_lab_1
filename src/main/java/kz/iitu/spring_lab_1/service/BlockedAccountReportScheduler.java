package kz.iitu.spring_lab_1.service;

import kz.iitu.spring_lab_1.domain.AccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class BlockedAccountReportScheduler {
    private static final Logger log = LoggerFactory.getLogger(BlockedAccountReportScheduler.class);
    private final AccountRepository accounts;

    public BlockedAccountReportScheduler(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Scheduled(fixedDelay = 30, timeUnit = java.util.concurrent.TimeUnit.SECONDS)
    public void reportBlockedAccounts() {
        int count = accounts.findByStatus("BLOCKED").size();
        log.info("{} blocked accounts (thread {})", count, Thread.currentThread().getName());
    }
}
