package kz.iitu.spring_lab_1.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import kz.iitu.spring_lab_1.domain.Account;

public record AccountDto(Long id, String ownerName, BigDecimal balance, String status) implements Serializable {
    public static AccountDto from(Account account) {
        return new AccountDto(account.getId(), account.getOwnerName(), account.getBalance(), account.getStatus());
    }
}
