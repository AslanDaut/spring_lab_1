package kz.iitu.spring_lab_1.service;

import java.math.BigDecimal;
import kz.iitu.spring_lab_1.domain.Account;
import kz.iitu.spring_lab_1.domain.AccountRepository;
import kz.iitu.spring_lab_1.exception.AccountNotFoundException;
import kz.iitu.spring_lab_1.dto.AccountDto;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
    private final AccountRepository repository;
    private final AuditService auditService;

    public AccountService(AccountRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "accounts", key = "#id", unless = "#result == null")
    public AccountDto byId(Long id) {
        return AccountDto.from(requireAccount(id));
    }

    @Transactional
    @Caching(evict = {
            @CacheEvict(cacheNames = "accounts", key = "#fromId"),
            @CacheEvict(cacheNames = "accounts", key = "#toId")
    })
    public void transfer(Long fromId, Long toId, BigDecimal amount, boolean simulateError) {
        Account from = requireAccount(fromId);
        Account to = requireAccount(toId);

        if ("BLOCKED".equals(from.getStatus())) {
            throw new IllegalStateException("Blocked source account cannot make transfers");
        }

        from.debit(amount);
        to.credit(amount);

        repository.save(from);
        repository.save(to);

        // Запись аудита в отдельной транзакции (REQUIRES_NEW)
        auditService.logAuditRecord("Transfer initiated from " + fromId + " to " + toId);

        if (simulateError) {
            // Unchecked исключение приведет к откату перевода, аудит при этом сохранится.
            throw new RuntimeException("Simulated error to trigger rollback!");
        }
    }

    @Transactional
    @CacheEvict(cacheNames = "accounts", key = "#id")
    public AccountDto updateOwnerName(Long id, String ownerName) {
        Account account = requireAccount(id);
        account.setOwnerName(ownerName);
        return AccountDto.from(repository.save(account));
    }

    private Account requireAccount(Long id) {
        return repository.findById(id).orElseThrow(() -> new AccountNotFoundException(id));
    }
}
