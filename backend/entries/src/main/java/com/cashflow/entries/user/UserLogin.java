package com.cashflow.entries.user;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class UserLogin {
    private final AccountRepository accounts;
    private final PasswordEncoder passwords;
    private final String dummyHash;

    UserLogin(AccountRepository accounts, PasswordEncoder passwords) {
        this.accounts = accounts;
        this.passwords = passwords;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    Account authenticate(String login, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw invalidCredentials();
        }
        var account = accounts.findByLogin(login);
        String hash = account.map(Account::passwordHash).orElse(dummyHash);
        if (!passwords.matches(password, hash) || account.isEmpty()) {
            throw invalidCredentials();
        }
        return account.get();
    }

    private static ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
    }
}
