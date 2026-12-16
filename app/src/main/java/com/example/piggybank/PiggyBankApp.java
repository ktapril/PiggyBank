package com.example.piggybank;

import android.app.Application;

import com.example.piggybank.data.db.DatabaseHelper;
import com.example.piggybank.data.repository.AppExecutors;
import com.example.piggybank.data.repository.BudgetRepository;
import com.example.piggybank.data.repository.CategoryRepository;
import com.example.piggybank.data.repository.ExpenseRepository;

/**
 * Точка сборки зависимостей приложения (без статического состояния).
 * База данных здесь НЕ открывается — первое обращение к SQLite произойдёт
 * в фоновом потоке при первом запросе репозитория.
 */
public class PiggyBankApp extends Application {

    private AppExecutors executors;
    private ExpenseRepository expenseRepository;
    private CategoryRepository categoryRepository;
    private BudgetRepository budgetRepository;

    @Override
    public void onCreate() {
        super.onCreate();
        executors = new AppExecutors();
        DatabaseHelper databaseHelper = new DatabaseHelper(this);
        expenseRepository = new ExpenseRepository(databaseHelper);
        categoryRepository = new CategoryRepository(databaseHelper);
        budgetRepository = new BudgetRepository(databaseHelper);
    }

    public AppExecutors executors() {
        return executors;
    }

    public ExpenseRepository expenseRepository() {
        return expenseRepository;
    }

    public CategoryRepository categoryRepository() {
        return categoryRepository;
    }

    public BudgetRepository budgetRepository() {
        return budgetRepository;
    }
}