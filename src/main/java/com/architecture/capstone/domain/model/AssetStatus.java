package com.architecture.capstone.domain.model;

/**
 * GoF STATE pattern (behavioral): each lifecycle state decides which transitions it allows.
 * The aggregate delegates to the current state instead of a growing if/else chain.
 *
 * DRAFT --submit--> IN_REVIEW --approve--> PUBLISHED --archive--> ARCHIVED
 *                      |--reject--> DRAFT
 * DRAFT / IN_REVIEW / PUBLISHED --archive--> ARCHIVED (terminal)
 */
public enum AssetStatus {

    DRAFT {
        @Override public AssetStatus submit() { return IN_REVIEW; }
        @Override public AssetStatus archive() { return ARCHIVED; }
        @Override public boolean acceptsNewVersions() { return true; }
    },
    IN_REVIEW {
        @Override public AssetStatus approve() { return PUBLISHED; }
        @Override public AssetStatus reject() { return DRAFT; }
        @Override public AssetStatus archive() { return ARCHIVED; }
    },
    PUBLISHED {
        @Override public AssetStatus archive() { return ARCHIVED; }
        @Override public boolean isDownloadable() { return true; }
    },
    ARCHIVED;

    public AssetStatus submit() { throw refused("submit for review"); }
    public AssetStatus approve() { throw refused("approve"); }
    public AssetStatus reject() { throw refused("reject"); }
    public AssetStatus archive() { throw refused("archive"); }
    public boolean acceptsNewVersions() { return false; }
    public boolean isDownloadable() { return false; }

    protected DomainRuleViolation refused(String action) {
        return new DomainRuleViolation("Cannot " + action + " an asset in status " + this);
    }
}
