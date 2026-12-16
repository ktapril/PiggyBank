package com.example.piggybank.model;

/** Расход вместе с данными категории — результат JOIN для списка операций. */
public class ExpenseItem {

    private final long id;
    private final long categoryId;
    private final String categoryName;
    private final String categoryColor;
    private final long amountKopecks;
    private final String comment;
    private final String spentAt;

    public ExpenseItem(long id, long categoryId, String categoryName, String categoryColor,
                       long amountKopecks, String comment, String spentAt) {
        this.id = id;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.categoryColor = categoryColor;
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

    public String getCategoryName() {
        return categoryName;
    }

    public String getCategoryColor() {
        return categoryColor;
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