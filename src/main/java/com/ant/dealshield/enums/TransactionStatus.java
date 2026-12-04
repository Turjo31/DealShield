package com.ant.dealshield.enums;

public enum TransactionStatus {
    CREATED,
    PROCESSING,
    SUCCEEDED,
    FAILED,
    CANCELLED;

    public boolean canTransitionTo(TransactionStatus nextStatus) {
        return switch (this) {
            case CREATED -> nextStatus == PROCESSING
                    || nextStatus == SUCCEEDED
                    || nextStatus == FAILED
                    || nextStatus == CANCELLED;
            case PROCESSING -> nextStatus == SUCCEEDED
                    || nextStatus == FAILED
                    || nextStatus == CANCELLED;
            case SUCCEEDED, FAILED, CANCELLED -> false;
        };
    }
}
