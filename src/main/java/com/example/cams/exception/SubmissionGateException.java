package com.example.cams.exception;

public class SubmissionGateException extends BusinessRuleException {

    private final long total;
    private final long audited;
    private final long pending;

    public SubmissionGateException(long total, long audited) {
        super("Audit cannot be submitted for review: "
                + audited + " of " + total + " controls have been answered. "
                + (total - audited) + " remain.");
        this.total = total;
        this.audited = audited;
        this.pending = total - audited;
    }

    public long getTotal() {
        return total;
    }

    public long getAudited() {
        return audited;
    }

    public long getPending() {
        return pending;
    }
}
