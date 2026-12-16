package com.example.piggybank.ui.dialogs;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.example.piggybank.PiggyBankApp;
import com.example.piggybank.R;
import com.example.piggybank.data.repository.AppExecutors;
import com.example.piggybank.ui.main.MainActivity;
import com.example.piggybank.util.AmountTextWatcher;
import com.example.piggybank.util.CurrencyUtils;
import com.example.piggybank.util.DateUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.time.YearMonth;

/**
 * Установка / изменение / сброс лимита месяца. Значение 0 сбрасывает лимит.
 * Сумма форматируется прямо при вводе; при ошибке диалог не закрывается.
 */
public class SetBudgetDialogFragment extends DialogFragment {

    private static final String ARG_MONTH = "arg_month";
    private static final String ARG_LIMIT = "arg_limit";

    public static SetBudgetDialogFragment newInstance(YearMonth month, long currentLimitKopecks) {
        Bundle args = new Bundle();
        args.putString(ARG_MONTH, DateUtils.monthKey(month));
        args.putLong(ARG_LIMIT, currentLimitKopecks);
        SetBudgetDialogFragment fragment = new SetBudgetDialogFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        PiggyBankApp app = (PiggyBankApp) requireActivity().getApplication();
        YearMonth month = YearMonth.parse(requireArguments().getString(ARG_MONTH));
        long currentLimit = requireArguments().getLong(ARG_LIMIT, 0L);

        View view = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_set_budget, null);
        TextInputLayout inputLayout = view.findViewById(R.id.budgetInputLayout);
        TextInputEditText input = view.findViewById(R.id.inputBudget);
        inputLayout.setHelperText(getString(
                R.string.budget_dialog_helper, DateUtils.monthTitle(month)));

        input.addTextChangedListener(new AmountTextWatcher(input));
        if (currentLimit > 0) {
            input.setText(CurrencyUtils.toInput(currentLimit));
            input.setSelection(String.valueOf(input.getText()).length());
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.budget_dialog_title)
                .setView(view)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();

        // Переопределяем клик после show, чтобы при ошибке диалог оставался открытым.
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(button -> {
                    inputLayout.setError(null);
                    final long kopecks;
                    try {
                        kopecks = CurrencyUtils.parseToKopecks(
                                String.valueOf(input.getText()), true);
                    } catch (IllegalArgumentException e) {
                        inputLayout.setError(e.getMessage());
                        return;
                    }
                    button.setEnabled(false);
                    app.executors().query(() -> {
                        app.budgetRepository().setLimitKopecks(month, kopecks);
                        return true;
                    }, new AppExecutors.ResultCallback<Boolean>() {
                        @Override
                        public void onSuccess(Boolean result) {
                            if (!isAdded()) {
                                return;
                            }
                            getParentFragmentManager().setFragmentResult(
                                    MainActivity.RESULT_BUDGET_CHANGED, new Bundle());
                            dismissAllowingStateLoss();
                        }

                        @Override
                        public void onError(Exception error) {
                            if (!isAdded()) {
                                return;
                            }
                            button.setEnabled(true);
                            String message = AppExecutors.userMessage(error);
                            inputLayout.setError(message != null
                                    ? message : getString(R.string.generic_error));
                        }
                    });
                }));
        return dialog;
    }
}