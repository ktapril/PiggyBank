package com.example.piggybank.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Состояние бюджета месяца. Фактический процент не ограничивается,
 * визуальный прогресс ограничен 0–100. Проценты считаются через
 * BigDecimal, чтобы избежать переполнения long.
 */
public class BudgetState {

    public enum Status {NOT_SET, WITHIN_LIMIT, EXCEEDED}

    private final Status status;
    private final long limitAmountKopecks;
    private final long spentAmountKopecks;
    private final long remainingAmountKopecks;
    private final float actualPercentage;
    private final int progressBarValue;

    private BudgetState(Status status, long limitAmountKopecks, long spentAmountKopecks,
                        long remainingAmountKopecks, float actualPercentage, int progressBarValue) {
        this.status = status;
        this.limitAmountKopecks = limitAmountKopecks;
        this.spentAmountKopecks = spentAmountKopecks;
        this.remainingAmountKopecks = remainingAmountKopecks;
        this.actualPercentage = actualPercentage;
        this.progressBarValue = progressBarValue;
    }

    public static BudgetState compute(long limitKopecks, long spentKopecks) {
        if (limitKopecks <= 0) {
            return new BudgetState(Status.NOT_SET, 0L, spentKopecks, 0L, 0f, 0);
        }
        BigDecimal percent = BigDecimal.valueOf(spentKopecks)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(limitKopecks), 2, RoundingMode.HALF_UP);
        float actual = percent.floatValue();
        int progress = Math.max(0, Math.min(100,
                percent.setScale(0, RoundingMode.HALF_UP).intValue()));
        Status status = spentKopecks > limitKopecks ? Status.EXCEEDED : Status.WITHIN_LIMIT;
        long remaining = limitKopecks - spentKopecks;
        return new BudgetState(status, limitKopecks, spentKopecks, remaining, actual, progress);
    }

    public Status getStatus() {
        return status;
    }

    public long getLimitAmountKopecks() {
        return limitAmountKopecks;
    }

    public long getSpentAmountKopecks() {
        return spentAmountKopecks;
    }

    /** Остаток (отрицательный при превышении). */
    public long getRemainingAmountKopecks() {
        return remainingAmountKopecks;
    }

    public float getActualPercentage() {
        return actualPercentage;
    }

    public int getProgressBarValue() {
        return progressBarValue;
    }
}