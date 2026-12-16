package com.example.piggybank.util;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Даты: хранение ISO YYYY-MM-DD, отображение dd-MM-yy,
 * границы месяца через YearMonth (корректно для февраля и високосных лет).
 */
public final class DateUtils {

    public static final Locale RU = new Locale("ru", "RU");

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd-MM-yy");
    private static final DateTimeFormatter MONTH_TITLE = DateTimeFormatter.ofPattern("LLLL yyyy", RU);

    private DateUtils() {
    }

    /** [первый день, последний день] месяца в ISO — для WHERE spent_at BETWEEN ? AND ?. */
    public static String[] monthBounds(YearMonth month) {
        return new String[]{
                month.atDay(1).format(ISO),
                month.atEndOfMonth().format(ISO)};
    }

    /** Ключ месяца YYYY-MM. */
    public static String monthKey(YearMonth month) {
        return month.toString();
    }

    /** «Декабрь 2026». */
    public static String monthTitle(YearMonth month) {
        String title = month.format(MONTH_TITLE);
        return Character.toUpperCase(title.charAt(0)) + title.substring(1);
    }

    public static String toIso(LocalDate date) {
        return date.format(ISO);
    }

    public static LocalDate fromIso(String iso) {
        return LocalDate.parse(iso, ISO);
    }

    public static String displayDate(String iso) {
        return fromIso(iso).format(DISPLAY);
    }

    /**
     * Дата по умолчанию для нового расхода: сегодня в текущем месяце,
     * иначе — последний день выбранного месяца (не подставляем «сегодня»
     * при работе с прошлым месяцем).
     */
    public static LocalDate defaultDateFor(YearMonth month) {
        return month.equals(YearMonth.now()) ? LocalDate.now() : month.atEndOfMonth();
    }
}