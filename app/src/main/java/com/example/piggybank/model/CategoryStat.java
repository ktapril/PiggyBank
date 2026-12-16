package com.example.piggybank.model;

/** Строка статистики GROUP BY: категория, сумма за месяц и доля в процентах. */
public class CategoryStat {

    private final long categoryId;
    private final String categoryName;
    private final String categoryColor;
    private final long totalAmountKopecks;
    private final float percentage;

    public CategoryStat(long categoryId, String categoryName, String categoryColor,
                        long totalAmountKopecks, float percentage) {
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.categoryColor = categoryColor;
        this.totalAmountKopecks = totalAmountKopecks;
        this.percentage = percentage;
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

    public long getTotalAmountKopecks() {
        return totalAmountKopecks;
    }

    public float getPercentage() {
        return percentage;
    }
}