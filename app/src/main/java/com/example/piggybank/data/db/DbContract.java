package com.example.piggybank.data.db;

/**
 * Контракт базы данных: имена таблиц, столбцов и SQL-команды создания.
 */
public final class DbContract {

    public static final String DATABASE_NAME = "piggybank.db";
    public static final int DATABASE_VERSION = 1;

    private DbContract() {
    }

    public static final class Categories {
        public static final String TABLE = "categories";
        public static final String ID = "id";
        public static final String NAME = "name";
        public static final String COLOR_HEX = "color_hex";

        public static final String CREATE =
                "CREATE TABLE " + TABLE + " ("
                        + ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + NAME + " TEXT NOT NULL UNIQUE, "
                        + COLOR_HEX + " TEXT NOT NULL DEFAULT '#607D8B')";

        private Categories() {
        }
    }

    public static final class Expenses {
        public static final String TABLE = "expenses";
        public static final String ID = "id";
        public static final String CATEGORY_ID = "category_id";
        public static final String AMOUNT = "amount";
        public static final String COMMENT = "comment";
        public static final String SPENT_AT = "spent_at";

        public static final String CREATE =
                "CREATE TABLE " + TABLE + " ("
                        + ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + CATEGORY_ID + " INTEGER NOT NULL, "
                        + AMOUNT + " INTEGER NOT NULL CHECK(" + AMOUNT + " > 0), "
                        + COMMENT + " TEXT, "
                        + SPENT_AT + " TEXT NOT NULL, "
                        + "FOREIGN KEY(" + CATEGORY_ID + ") REFERENCES "
                        + Categories.TABLE + "(" + Categories.ID + ") ON DELETE RESTRICT)";

        private Expenses() {
        }
    }

    public static final class MonthlyBudgets {
        public static final String TABLE = "monthly_budgets";
        public static final String ID = "id";
        public static final String MONTH_KEY = "month_key";
        public static final String LIMIT_AMOUNT = "limit_amount";

        public static final String CREATE =
                "CREATE TABLE " + TABLE + " ("
                        + ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + MONTH_KEY + " TEXT NOT NULL UNIQUE, "
                        + LIMIT_AMOUNT + " INTEGER NOT NULL CHECK(" + LIMIT_AMOUNT + " >= 0))";

        private MonthlyBudgets() {
        }
    }

    public static final String CREATE_INDEX_SPENT_AT =
            "CREATE INDEX idx_expenses_spent_at ON " + Expenses.TABLE
                    + "(" + Expenses.SPENT_AT + ")";

    public static final String CREATE_INDEX_CATEGORY_ID =
            "CREATE INDEX idx_expenses_category_id ON " + Expenses.TABLE
                    + "(" + Expenses.CATEGORY_ID + ")";
}