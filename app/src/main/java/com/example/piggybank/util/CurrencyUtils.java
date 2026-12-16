package com.example.piggybank.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Деньги — только long в копейках и BigDecimal. float/double для денежных
 * расчётов не используются. Формат отображения: «12 450,00 ₽».
 */
public final class CurrencyUtils {

    /** Разумный потолок: 10 млрд ₽. Защищает SUM от переполнения long. */
    public static final long MAX_AMOUNT_KOPECKS = 1_000_000_000_000L;

    private CurrencyUtils() {
    }

    public static String format(long kopecks) {
        BigDecimal value = BigDecimal.valueOf(kopecks)
                .movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
        boolean negative = value.signum() < 0;
        value = value.abs();
        String plain = value.toPlainString();
        int dot = plain.indexOf('.');
        String intPart = plain.substring(0, dot);
        String fraction = plain.substring(dot + 1);

        StringBuilder grouped = new StringBuilder();
        for (int i = 0; i < intPart.length(); i++) {
            if (i > 0 && (intPart.length() - i) % 3 == 0) {
                grouped.append('\u00A0');
            }
            grouped.append(intPart.charAt(i));
        }
        return (negative ? "−" : "") + grouped + "," + fraction + "\u00A0₽";
    }

    /**
     * Парсит пользовательский ввод в копейки.
     * Пробелы удаляются, запятая заменяется на точку, далее BigDecimal,
     * умножение на 100, HALF_UP до целого и longValueExact().
     *
     * @param allowZero true для бюджета (0 сбрасывает лимит)
     * @throws IllegalArgumentException с сообщением для пользователя
     */
    public static long parseToKopecks(String raw, boolean allowZero) {
        if (raw == null) {
            throw new IllegalArgumentException("Введите сумму");
        }
        String cleaned = raw.replaceAll("[\\s\\u00A0\\u202F]", "").replace(',', '.');
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("Введите сумму");
        }
        if (cleaned.length() > 16) {
            throw new IllegalArgumentException("Слишком большая сумма");
        }
        final BigDecimal rubles;
        try {
            rubles = new BigDecimal(cleaned);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Некорректная сумма");
        }
        if (rubles.scale() > 2) {
            throw new IllegalArgumentException("Не более двух знаков после запятой");
        }
        if (rubles.signum() < 0) {
            throw new IllegalArgumentException("Сумма не может быть отрицательной");
        }
        if (rubles.signum() == 0 && !allowZero) {
            throw new IllegalArgumentException("Сумма должна быть больше нуля");
        }
        try {
            long kopecks = rubles.movePointRight(2)
                    .setScale(0, RoundingMode.HALF_UP).longValueExact();
            if (kopecks > MAX_AMOUNT_KOPECKS) {
                throw new IllegalArgumentException("Слишком большая сумма");
            }
            return kopecks;
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Слишком большая сумма");
        }
    }

    /** Значение для предзаполнения поля ввода: «12450,50» или «12450». */
    public static String toInput(long kopecks) {
        BigDecimal value = BigDecimal.valueOf(kopecks).movePointLeft(2).stripTrailingZeros();
        return value.toPlainString().replace('.', ',');
    }

    /** «23,4%», «100%». Значение может быть больше 100. */
    public static String formatPercent(float percent) {
        BigDecimal value = BigDecimal.valueOf(percent)
                .setScale(1, RoundingMode.HALF_UP).stripTrailingZeros();
        return value.toPlainString().replace('.', ',') + "%";
    }
}