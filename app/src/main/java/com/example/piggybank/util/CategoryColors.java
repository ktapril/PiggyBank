package com.example.piggybank.util;

import android.graphics.Color;

import androidx.core.graphics.ColorUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Канонизация и уникальность цветов категорий.
 * Сравнение всегда идёт по нормальному виду #RRGGBB в верхнем регистре,
 * поэтому #abc, #AABBCC, 0xaabbcc и #FFAABBCC считаются одним цветом.
 */
public final class CategoryColors {

    private static final int FALLBACK = 0xFF607D8B;

    private CategoryColors() {
    }

    /** Канонический вид цвета: #RRGGBB. */
    public static String normalize(String hex) {
        return toHex(parse(hex));
    }

    public static String toHex(int color) {
        return String.format(Locale.US, "#%06X", 0xFFFFFF & color);
    }

    /** Разбирает #RGB, #RRGGBB, #AARRGGBB, 0xRRGGBB и вариант без префикса. */
    public static int parse(String hex) {
        String value = hex == null ? "" : hex.trim();
        if (value.startsWith("#")) {
            value = value.substring(1);
        } else if (value.length() > 2 && (value.startsWith("0x") || value.startsWith("0X"))) {
            value = value.substring(2);
        }
        if (value.length() == 3) {
            StringBuilder expanded = new StringBuilder(6);
            for (int i = 0; i < 3; i++) {
                expanded.append(value.charAt(i)).append(value.charAt(i));
            }
            value = expanded.toString();
        }
        if (value.length() != 6 && value.length() != 8) {
            return FALLBACK;
        }
        try {
            return Color.parseColor("#" + value);
        } catch (IllegalArgumentException e) {
            return FALLBACK; // некорректный HEX — нейтральный цвет
        }
    }

    /** Контрастный текст/иконка поверх цвета категории. */
    public static int onColor(int color) {
        return ColorUtils.calculateLuminance(color) > 0.45 ? 0xFF111827 : 0xFFFFFFFF;
    }

    /** Затемнённый оттенок того же цвета — для обводки выбранного Chip. */
    public static int darker(int color) {
        return Color.rgb(
                (int) (Color.red(color) * 0.72f),
                (int) (Color.green(color) * 0.72f),
                (int) (Color.blue(color) * 0.72f));
    }

    /**
     * Палитра для выбора: базовая; если свободных цветов не осталось —
     * добавляется расширение; если и оно занято — генерируются новые
     * различимые оттенки (шаг по золотому углу в HSV).
     */
    public static int[] buildPalette(int[] base, int[] extended, Set<String> usedNormalized) {
        if (countFree(base, usedNormalized) > 0) {
            return base.clone();
        }
        int[] withExtended = concat(base, extended);
        if (countFree(withExtended, usedNormalized) > 0) {
            return withExtended;
        }
        List<Integer> generated = new ArrayList<>();
        float hue = 17f;
        for (int attempt = 0; attempt < 360 && generated.size() < 8; attempt++) {
            hue = (hue + 137.508f) % 360f;
            float saturation = attempt % 2 == 0 ? 0.62f : 0.80f;
            float brightness = attempt % 3 == 0 ? 0.70f : 0.90f;
            int color = Color.HSVToColor(new float[]{hue, saturation, brightness});
            if (!usedNormalized.contains(toHex(color)) && !containsColor(generated, color)) {
                generated.add(color);
            }
        }
        int[] extra = new int[generated.size()];
        for (int i = 0; i < extra.length; i++) {
            extra[i] = generated.get(i);
        }
        return concat(withExtended, extra);
    }

    public static int countFree(int[] palette, Set<String> usedNormalized) {
        int free = 0;
        for (int color : palette) {
            if (!usedNormalized.contains(toHex(color))) {
                free++;
            }
        }
        return free;
    }

    private static boolean containsColor(List<Integer> colors, int color) {
        for (int existing : colors) {
            if (existing == color) {
                return true;
            }
        }
        return false;
    }

    private static int[] concat(int[] first, int[] second) {
        int[] result = new int[first.length + second.length];
        System.arraycopy(first, 0, result, 0, first.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }
}