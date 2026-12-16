package com.example.piggybank.data.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

/**
 * Создание базы, индексов, включение внешних ключей и начальные категории.
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String TAG = "DatabaseHelper";

    public DatabaseHelper(Context context) {
        super(context.getApplicationContext(),
                DbContract.DATABASE_NAME, null, DbContract.DATABASE_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        // Обязательно: без этого FOREIGN KEY ... ON DELETE RESTRICT не работает.
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // SQLiteOpenHelper сам оборачивает onCreate в транзакцию,
        // поэтому создание таблиц и начальные категории атомарны.
        db.execSQL(DbContract.Categories.CREATE);
        db.execSQL(DbContract.Expenses.CREATE);
        db.execSQL(DbContract.MonthlyBudgets.CREATE);
        db.execSQL(DbContract.CREATE_INDEX_SPENT_AT);
        db.execSQL(DbContract.CREATE_INDEX_CATEGORY_ID);
        seedCategories(db);
    }

    /** Начальные категории добавляются только при первом создании базы. */
    private void seedCategories(SQLiteDatabase db) {
        insertSeed(db, "Еда", "#F4735E");
        insertSeed(db, "Транспорт", "#14B8A6");
        insertSeed(db, "Покупки", "#8B5CF6");
        insertSeed(db, "Развлечения", "#F59E0B");
        insertSeed(db, "Здоровье", "#EC4899");
        insertSeed(db, "Дом", "#3B82F6");
    }

    private void insertSeed(SQLiteDatabase db, String name, String colorHex) {
        ContentValues values = new ContentValues();
        values.put(DbContract.Categories.NAME, name);
        values.put(DbContract.Categories.COLOR_HEX, colorHex);
        db.insertOrThrow(DbContract.Categories.TABLE, null, values);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Текущая версия схемы — 1, путей миграции пока нет.
        // Данные пользователя не удаляются. При росте DATABASE_VERSION
        // сюда добавляются пошаговые миграции (ALTER TABLE и т.п.).
        Log.i(TAG, "onUpgrade: " + oldVersion + " -> " + newVersion
                + ", миграции для версии 1 не требуются");
    }
}