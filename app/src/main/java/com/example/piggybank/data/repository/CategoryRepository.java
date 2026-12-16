package com.example.piggybank.data.repository;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;

import com.example.piggybank.data.db.DatabaseHelper;
import com.example.piggybank.data.db.DbContract;
import com.example.piggybank.model.Category;
import com.example.piggybank.util.CategoryColors;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Категории: получение, добавление с проверкой уникальности названия
 * (без учёта регистра) и цвета (по каноническому #RRGGBB), удаление с
 * защитой от удаления используемых категорий.
 * Вызывать только через AppExecutors.
 */
public class CategoryRepository {

    public static final int MAX_NAME_LENGTH = 28;

    private static final String SELECT_ALL =
            "SELECT id, name, color_hex FROM categories ORDER BY id ASC";

    private final DatabaseHelper dbHelper;

    public CategoryRepository(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    public List<Category> getAllCategories() {
        List<Category> result = new ArrayList<>();
        try (Cursor cursor = dbHelper.getReadableDatabase().rawQuery(SELECT_ALL, null)) {
            while (cursor.moveToNext()) {
                result.add(new Category(
                        cursor.getLong(0), cursor.getString(1), cursor.getString(2)));
            }
        }
        return result;
    }

    public long addCategory(String rawName, String colorHex) {
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Введите название категории");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "Название слишком длинное (максимум " + MAX_NAME_LENGTH + " символов)");
        }

        String normalizedName = name.toLowerCase(Locale.ROOT);
        String normalizedColor = CategoryColors.normalize(colorHex);

        // Один проход по существующим категориям: и название, и цвет.
        for (Category existing : getAllCategories()) {
            if (existing.getName().toLowerCase(Locale.ROOT).equals(normalizedName)) {
                throw new IllegalArgumentException("Категория «" + name + "» уже существует");
            }
            if (CategoryColors.normalize(existing.getColorHex()).equals(normalizedColor)) {
                throw new IllegalArgumentException(
                        "Этот цвет уже занят категорией «" + existing.getName()
                                + "». Выберите свободный цвет.");
            }
        }

        ContentValues values = new ContentValues();
        values.put(DbContract.Categories.NAME, name);
        // Новые цвета пишутся в каноническом виде; существующие не изменяются.
        values.put(DbContract.Categories.COLOR_HEX, normalizedColor);
        try {
            return dbHelper.getWritableDatabase()
                    .insertOrThrow(DbContract.Categories.TABLE, null, values);
        } catch (SQLiteConstraintException e) {
            // Страховка на уровне UNIQUE-ограничения SQLite.
            throw new IllegalArgumentException("Категория с таким названием уже существует");
        }
    }

    public int deleteCategory(long categoryId) {
        try {
            return dbHelper.getWritableDatabase().delete(
                    DbContract.Categories.TABLE,
                    DbContract.Categories.ID + " = ?",
                    new String[]{String.valueOf(categoryId)});
        } catch (SQLiteConstraintException e) {
            // Сработал FOREIGN KEY ... ON DELETE RESTRICT.
            throw new IllegalArgumentException(
                    "Нельзя удалить категорию: с ней связаны расходы. "
                            + "Сначала удалите или перенесите эти расходы.");
        }
    }
}