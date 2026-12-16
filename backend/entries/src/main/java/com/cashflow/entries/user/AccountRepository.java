package com.cashflow.entries.user;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

interface AccountRepository extends Repository<Account, UUID> {
    Optional<Account> findByLogin(String login);
}
