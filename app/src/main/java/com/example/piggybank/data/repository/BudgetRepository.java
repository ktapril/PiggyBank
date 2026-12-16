package com.example.piggybank.data.repository;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.piggybank.data.db.DatabaseHelper;
import com.example.piggybank.data.db.DbContract;
import com.example.piggybank.util.DateUtils;

import java.time.YearMonth;

/**
 * Месячный бюджет. Хранится отдельно для каждого месяца (month_key YYYY-MM).
 * Совместимо со старыми версиями SQLite на minSdk 24: UPDATE, затем INSERT
 * внутри транзакции (без ON CONFLICT DO UPDATE). Вызывать через AppExecutors.
 */
public class BudgetRepository {

    private static final String SELECT_LIMIT =
            "SELECT limit_amount FROM monthly_budgets WHERE month_key = ?";

    private final DatabaseHelper dbHelper;

    public BudgetRepository(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /** Лимит в копейках; 0 означает, что бюджет не установлен. */
    public long getLimitKopecks(YearMonth month) {
        try (Cursor cursor = dbHelper.getReadableDatabase()
                .rawQuery(SELECT_LIMIT, new String[]{DateUtils.monthKey(month)})) {
            return cursor.moveToFirst() ? cursor.getLong(0) : 0L;
        }
    }

    public void setLimitKopecks(YearMonth month, long limitKopecks) {
        if (limitKopecks < 0) {
            throw new IllegalArgumentException("Лимит не может быть отрицательным");
        }
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String monthKey = DateUtils.monthKey(month);
        db.beginTransaction();
        try {
            ContentValues values = new ContentValues();
            values.put(DbContract.MonthlyBudgets.LIMIT_AMOUNT, limitKopecks);
            int updated = db.update(DbContract.MonthlyBudgets.TABLE, values,
                    DbContract.MonthlyBudgets.MONTH_KEY + " = ?",
                    new String[]{monthKey});
            if (updated == 0) {
                values.put(DbContract.MonthlyBudgets.MONTH_KEY, monthKey);
                db.insertOrThrow(DbContract.MonthlyBudgets.TABLE, null, values);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
}