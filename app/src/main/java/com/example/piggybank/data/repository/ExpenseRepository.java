package com.example.piggybank.data.repository;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.piggybank.data.db.DatabaseHelper;
import com.example.piggybank.data.db.DbContract;
import com.example.piggybank.model.CategoryStat;
import com.example.piggybank.model.Expense;
import com.example.piggybank.model.ExpenseItem;
import com.example.piggybank.util.DateUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Все SQL-запросы по расходам. Методы синхронные и должны вызываться
 * только через AppExecutors (query / diskIO), никогда из UI-потока.
 */
public class ExpenseRepository {

    private static final String SELECT_MONTH_ITEMS =
            "SELECT e.id, e.category_id, c.name AS category_name, "
                    + "c.color_hex AS category_color, e.amount, e.comment, e.spent_at "
                    + "FROM expenses e "
                    + "INNER JOIN categories c ON e.category_id = c.id "
                    + "WHERE e.spent_at BETWEEN ? AND ?";

    private static final String FILTER_BY_CATEGORY = " AND e.category_id = ?";

    private static final String ORDER_BY_DATE = " ORDER BY e.spent_at DESC, e.id DESC";

    private static final String SELECT_MONTH_TOTAL =
            "SELECT COALESCE(SUM(amount), 0) AS month_total "
                    + "FROM expenses WHERE spent_at BETWEEN ? AND ?";

    private static final String SELECT_CATEGORY_STATS =
            "SELECT c.id AS category_id, c.name AS category_name, "
                    + "c.color_hex AS category_color, SUM(e.amount) AS total_amount "
                    + "FROM expenses e "
                    + "INNER JOIN categories c ON e.category_id = c.id "
                    + "WHERE e.spent_at BETWEEN ? AND ? "
                    + "GROUP BY c.id, c.name, c.color_hex "
                    + "ORDER BY total_amount DESC";

    private final DatabaseHelper dbHelper;

    public ExpenseRepository(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /** Расходы за месяц с данными категории (JOIN). Фильтр категории — только для списка. */
    public List<ExpenseItem> getExpensesForMonth(YearMonth month, Long categoryFilter) {
        String[] bounds = DateUtils.monthBounds(month);
        String sql;
        String[] args;
        if (categoryFilter == null) {
            sql = SELECT_MONTH_ITEMS + ORDER_BY_DATE;
            args = bounds;
        } else {
            sql = SELECT_MONTH_ITEMS + FILTER_BY_CATEGORY + ORDER_BY_DATE;
            args = new String[]{bounds[0], bounds[1], String.valueOf(categoryFilter)};
        }

        List<ExpenseItem> result = new ArrayList<>();
        try (Cursor cursor = dbHelper.getReadableDatabase().rawQuery(sql, args)) {
            while (cursor.moveToNext()) {
                result.add(new ExpenseItem(
                        cursor.getLong(0),
                        cursor.getLong(1),
                        cursor.getString(2),
                        cursor.getString(3),
                        cursor.getLong(4),
                        cursor.isNull(5) ? null : cursor.getString(5),
                        cursor.getString(6)));
            }
        }
        return result;
    }

    /** Общая сумма месяца в копейках (SUM + COALESCE). */
    public long getMonthTotalKopecks(YearMonth month) {
        try (Cursor cursor = dbHelper.getReadableDatabase()
                .rawQuery(SELECT_MONTH_TOTAL, DateUtils.monthBounds(month))) {
            return cursor.moveToFirst() ? cursor.getLong(0) : 0L;
        }
    }

    /** Статистика по категориям (GROUP BY) с процентами через BigDecimal. */
    public List<CategoryStat> getCategoryStats(YearMonth month) {
        List<long[]> totals = new ArrayList<>();
        List<String[]> names = new ArrayList<>();
        long monthSum = 0L;

        try (Cursor cursor = dbHelper.getReadableDatabase()
                .rawQuery(SELECT_CATEGORY_STATS, DateUtils.monthBounds(month))) {
            while (cursor.moveToNext()) {
                long categoryId = cursor.getLong(0);
                long total = cursor.getLong(3);
                totals.add(new long[]{categoryId, total});
                names.add(new String[]{cursor.getString(1), cursor.getString(2)});
                monthSum += total;
            }
        }

        List<CategoryStat> result = new ArrayList<>();
        if (monthSum <= 0) {
            return result;
        }
        BigDecimal hundred = BigDecimal.valueOf(100);
        BigDecimal sum = BigDecimal.valueOf(monthSum);
        for (int i = 0; i < totals.size(); i++) {
            long total = totals.get(i)[1];
            // BigDecimal защищает от переполнения long при total * 100.
            float percentage = BigDecimal.valueOf(total)
                    .multiply(hundred)
                    .divide(sum, 4, RoundingMode.HALF_UP)
                    .floatValue();
            result.add(new CategoryStat(
                    totals.get(i)[0], names.get(i)[0], names.get(i)[1], total, percentage));
        }
        return result;
    }

    public long insert(Expense expense) {
        validateAmount(expense.getAmountKopecks());
        return dbHelper.getWritableDatabase().insertOrThrow(
                DbContract.Expenses.TABLE, null, toValues(expense));
    }

    public int update(Expense expense) {
        validateAmount(expense.getAmountKopecks());
        return dbHelper.getWritableDatabase().update(
                DbContract.Expenses.TABLE, toValues(expense),
                DbContract.Expenses.ID + " = ?",
                new String[]{String.valueOf(expense.getId())});
    }

    public int delete(long expenseId) {
        return dbHelper.getWritableDatabase().delete(
                DbContract.Expenses.TABLE,
                DbContract.Expenses.ID + " = ?",
                new String[]{String.valueOf(expenseId)});
    }

    private void validateAmount(long amountKopecks) {
        if (amountKopecks <= 0) {
            throw new IllegalArgumentException("Сумма должна быть больше нуля");
        }
    }

    private ContentValues toValues(Expense expense) {
        ContentValues values = new ContentValues();
        values.put(DbContract.Expenses.CATEGORY_ID, expense.getCategoryId());
        values.put(DbContract.Expenses.AMOUNT, expense.getAmountKopecks());
        values.put(DbContract.Expenses.COMMENT, expense.getComment());
        values.put(DbContract.Expenses.SPENT_AT, expense.getSpentAt());
        return values;
    }
}