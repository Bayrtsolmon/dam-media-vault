package com.architecture.capstone.domain.model;

/** A business rule of the aggregate refused a command. Mapped to HTTP 409 Conflict. */
public class DomainRuleViolation extends RuntimeException {
    public DomainRuleViolation(String message) {
        super(message);
    }
}
