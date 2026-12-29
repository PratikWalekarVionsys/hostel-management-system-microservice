package com.hms.fee.entity;

public enum PlanDuration {
    MONTHLY(1),
    THREE_MONTHS(3),
    SIX_MONTHS(6),
    YEARLY(12);

    private final int months;

    PlanDuration(int months) {
        this.months = months;
    }

    public int getMonths() {
        return months;
    }
}
