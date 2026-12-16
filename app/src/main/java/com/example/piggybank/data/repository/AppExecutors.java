package com.example.piggybank.data.repository;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Единый фоновый поток для всех операций SQLite и возврат результатов
 * в главный поток через Handler(Looper.getMainLooper()).
 */
public final class AppExecutors {

    private static final String TAG = "AppExecutors";

    private final ExecutorService dbExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface ResultCallback<T> {
        void onSuccess(T result);

        void onError(Exception error);
    }

    public void diskIO(Runnable task) {
        dbExecutor.execute(task);
    }

    public void mainThread(Runnable task) {
        mainHandler.post(task);
    }

    /**
     * Выполняет работу с базой в фоновом потоке, результат или ошибку
     * доставляет в главный поток. Исключения не проглатываются:
     * логируются и передаются в onError.
     */
    public <T> void query(Callable<T> dbWork, ResultCallback<T> callback) {
        dbExecutor.execute(() -> {
            try {
                final T result = dbWork.call();
                mainHandler.post(() -> callback.onSuccess(result));
            } catch (Exception e) {
                Log.e(TAG, "Ошибка операции с базой данных", e);
                mainHandler.post(() -> callback.onError(e));
            }
        });
    }

    /**
     * Сообщение, пригодное для показа пользователю, либо null —
     * тогда UI показывает общее сообщение об ошибке.
     */
    public static String userMessage(Exception error) {
        if (error instanceof IllegalArgumentException || error instanceof IllegalStateException) {
            String message = error.getMessage();
            if (message != null && !message.trim().isEmpty()) {
                return message;
            }
        }
        return null;
    }
}