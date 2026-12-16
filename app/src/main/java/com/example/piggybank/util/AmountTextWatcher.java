package com.example.piggybank.util;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

/**
 * Живое форматирование суммы при вводе с сохранением позиции курсора.
 * Курсор привязывается к значащим символам (цифры и разделитель), а не к
 * индексам строки, поэтому редактирование середины числа работает корректно.
 * Удаление разделителя групп не «залипает»: вместе с пробелом удаляется
 * цифра слева от него.
 */
public final class AmountTextWatcher implements TextWatcher {

    private final EditText editText;

    private boolean selfEdit;
    private String textBefore = "";
    private int changeStart;
    private int changeBefore;
    private int changeCount;

    public AmountTextWatcher(EditText editText) {
        this.editText = editText;
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        if (selfEdit) {
            return;
        }
        textBefore = s.toString();
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
        if (selfEdit) {
            return;
        }
        changeStart = start;
        changeBefore = before;
        changeCount = count;
    }

    @Override
    public void afterTextChanged(Editable s) {
        if (selfEdit) {
            return;
        }

        String raw = s.toString();
        int caret = Math.max(0, editText.getSelectionStart());
        String working = raw;
        int workingCaret = Math.min(caret, raw.length());

        // Backspace по пробелу-разделителю: удаляем и цифру слева от него.
        if (changeCount == 0 && changeBefore > 0
                && changeStart > 0 && changeStart <= raw.length()) {
            int from = Math.min(changeStart, textBefore.length());
            int to = Math.min(changeStart + changeBefore, textBefore.length());
            if (from < to) {
                String removed = textBefore.substring(from, to);
                if (isOnlySeparators(removed)) {
                    working = raw.substring(0, changeStart - 1) + raw.substring(changeStart);
                    workingCaret = changeStart - 1;
                }
            }
        }

        int significantBefore = countSignificant(working, workingCaret);
        String formatted = CurrencyUtils.formatForInput(working);
        int newCaret = mapCaret(formatted, significantBefore);

        if (formatted.equals(raw) && newCaret == caret) {
            return;
        }

        selfEdit = true;
        try {
            s.replace(0, s.length(), formatted);
            int limit = String.valueOf(editText.getText()).length();
            editText.setSelection(Math.max(0, Math.min(newCaret, limit)));
        } finally {
            selfEdit = false;
        }
    }

    private static boolean isOnlySeparators(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != ' ' && c != '\u00A0' && c != '\u202F') {
                return false;
            }
        }
        return true;
    }

    private static boolean isSignificant(char c) {
        return (c >= '0' && c <= '9') || c == ',' || c == '.';
    }

    /** Количество значащих символов до позиции (первый разделитель учитывается один раз). */
    private static int countSignificant(String text, int end) {
        int count = 0;
        boolean separatorSeen = false;
        int limit = Math.min(end, text.length());
        for (int i = 0; i < limit; i++) {
            char c = text.charAt(i);
            if (c >= '0' && c <= '9') {
                count++;
            } else if ((c == ',' || c == '.') && !separatorSeen) {
                separatorSeen = true;
                count++;
            }
        }
        return count;
    }

    /**
     * Самая ранняя позиция с нужным количеством значащих символов:
     * курсор никогда не оказывается сразу после пробела.
     */
    private static int mapCaret(String formatted, int significantBefore) {
        int seen = 0;
        for (int i = 0; i < formatted.length(); i++) {
            if (seen == significantBefore) {
                return i;
            }
            char c = formatted.charAt(i);
            if (c >= '0' && c <= '9' || c == ',') {
                seen++;
            }
        }
        return formatted.length();
    }
}