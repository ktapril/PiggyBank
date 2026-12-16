package com.example.piggybank.model;

/** Расход для записи в базу. Сумма — в целых копейках, дата — ISO YYYY-MM-DD. */
public class Expense {

    private final long id;
    private final long categoryId;
    private final long amountKopecks;
    private final String comment;
    private final String spentAt;

    public Expense(long id, long categoryId, long amountKopecks, String comment, String spentAt) {
        this.id = id;
        this.categoryId = categoryId;
        this.amountKopecks = amountKopecks;
        this.comment = comment;
        this.spentAt = spentAt;
    }

    public long getId() {
        return id;
    }

    public long getCategoryId() {
        return categoryId;
    }

    public long getAmountKopecks() {
        return amountKopecks;
    }

    public String getComment() {
        return comment;
    }

    public String getSpentAt() {
        return spentAt;
    }
}