package com.cashflow.entries.user;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "user_account")
public class Account {
    @Id
    private UUID id;
    private String login;
    private String passwordHash;
    @Enumerated(EnumType.STRING)
    private Role role;

    protected Account() {
    }

    public UUID id() {
        return id;
    }

    String passwordHash() {
        return passwordHash;
    }

    enum Role {
        EMPLOYEE("FUNCIONARIO"),
        ACCOUNTANT("CONTADOR"),
        MANAGER("GESTOR");

        private final String externalValue;

        Role(String externalValue) {
            this.externalValue = externalValue;
        }

        String externalValue() {
            return externalValue;
        }
    }

    public String profile() {
        return role.externalValue();
    }
}
