package com.example.piggybank.util;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Даты: хранение ISO yyyy-MM-dd, отображение dd-MM-yyyy,
 * границы месяца через YearMonth (корректно для февраля и високосных лет).
 */
public final class DateUtils {

    public static final Locale RU = new Locale("ru", "RU");

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE;
    // Locale.US гарантирует ASCII-цифры независимо от локали устройства.
    private static final DateTimeFormatter DISPLAY =
            DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.US);

    /**
     * Названия месяцев в именительном падеже.
     * Таблица не зависит от локальных данных устройства и desugaring:
     * формат LLLL мог вернуть пустое название месяца.
     */
    private static final String[] MONTH_NAMES = {
            "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
            "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
    };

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

    /** «Декабрь 2026» — все 12 месяцев отображаются полностью. */
    public static String monthTitle(YearMonth month) {
        String name = MONTH_NAMES[month.getMonthValue() - 1];
        return name + " " + month.getYear();
    }

    public static String toIso(LocalDate date) {
        return date.format(ISO);
    }

    public static LocalDate fromIso(String iso) {
        return LocalDate.parse(iso, ISO);
    }

    /** Полный год: «17-12-2026». */
    public static String displayDate(String iso) {
        return fromIso(iso).format(DISPLAY);
    }

    /**
     * Дата по умолчанию для нового расхода: сегодня в текущем месяце,
     * иначе — последний день выбранного месяца.
     */
    public static LocalDate defaultDateFor(YearMonth month) {
        return month.equals(YearMonth.now()) ? LocalDate.now() : month.atEndOfMonth();
    }
}