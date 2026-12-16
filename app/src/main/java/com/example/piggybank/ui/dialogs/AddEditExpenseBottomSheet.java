package com.example.piggybank.ui.dialogs;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.fragment.app.Fragment;

import com.example.piggybank.PiggyBankApp;
import com.example.piggybank.R;
import com.example.piggybank.data.repository.AppExecutors;
import com.example.piggybank.data.repository.CategoryRepository;
import com.example.piggybank.data.repository.ExpenseRepository;
import com.example.piggybank.model.Category;
import com.example.piggybank.model.Expense;
import com.example.piggybank.model.ExpenseItem;
import com.example.piggybank.ui.custom.DonutChartView;
import com.example.piggybank.ui.main.MainActivity;
import com.example.piggybank.util.AmountTextWatcher;
import com.example.piggybank.util.CategoryColors;
import com.example.piggybank.util.CurrencyUtils;
import com.example.piggybank.util.DateUtils;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * Единый компонент создания и редактирования расхода:
 * сумма с живым форматированием, категория (ChipGroup с контрастным выбором),
 * дата (MaterialDatePicker), комментарий.
 */
public class AddEditExpenseBottomSheet extends BottomSheetDialogFragment {

    private static final String ARG_ID = "arg_id";
    private static final String ARG_CATEGORY_ID = "arg_category_id";
    private static final String ARG_AMOUNT = "arg_amount";
    private static final String ARG_COMMENT = "arg_comment";
    private static final String ARG_DATE = "arg_date";
    private static final String STATE_CATEGORY_ID = "state_category_id";
    private static final String STATE_DATE = "state_date";
    private static final String TAG_DATE_PICKER = "date_picker";
    private static final String TAG_CATEGORIES = "categories_dialog";

    public static AddEditExpenseBottomSheet newInstance(@Nullable ExpenseItem item,
                                                        YearMonth month) {
        Bundle args = new Bundle();
        args.putLong(ARG_ID, item != null ? item.getId() : -1L);
        args.putLong(ARG_CATEGORY_ID, item != null ? item.getCategoryId() : -1L);
        args.putLong(ARG_AMOUNT, item != null ? item.getAmountKopecks() : 0L);
        args.putString(ARG_COMMENT, item != null ? item.getComment() : null);
        args.putString(ARG_DATE, item != null
                ? item.getSpentAt()
                : DateUtils.toIso(DateUtils.defaultDateFor(month)));
        AddEditExpenseBottomSheet sheet = new AddEditExpenseBottomSheet();
        sheet.setArguments(args);
        return sheet;
    }

    private PiggyBankApp app;
    private ExpenseRepository expenseRepository;
    private CategoryRepository categoryRepository;

    private long expenseId;
    private long selectedCategoryId;
    private String selectedDateIso;
    private List<Category> categories = new ArrayList<>();
    private boolean rebuildingChips;
    private boolean saving;

    private TextInputLayout amountLayout;
    private TextInputEditText inputAmount;
    private ChipGroup categoryChipGroup;
    private TextView emptyCategoriesHint;
    private TextView categoryError;
    private MaterialButton btnDate;
    private TextInputEditText inputComment;
    private TextView sheetError;
    private MaterialButton btnSave;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = requireArguments();
        expenseId = args.getLong(ARG_ID, -1L);
        selectedCategoryId = args.getLong(ARG_CATEGORY_ID, -1L);
        selectedDateIso = args.getString(ARG_DATE);
        if (savedInstanceState != null) {
            selectedCategoryId = savedInstanceState.getLong(STATE_CATEGORY_ID, selectedCategoryId);
            selectedDateIso = savedInstanceState.getString(STATE_DATE, selectedDateIso);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_expense, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        app = (PiggyBankApp) requireActivity().getApplication();
        expenseRepository = app.expenseRepository();
        categoryRepository = app.categoryRepository();

        TextView sheetTitle = view.findViewById(R.id.sheetTitle);
        amountLayout = view.findViewById(R.id.amountLayout);
        inputAmount = view.findViewById(R.id.inputAmount);
        categoryChipGroup = view.findViewById(R.id.categoryChipGroup);
        emptyCategoriesHint = view.findViewById(R.id.emptyCategoriesHint);
        categoryError = view.findViewById(R.id.categoryError);
        btnDate = view.findViewById(R.id.btnDate);
        inputComment = view.findViewById(R.id.inputComment);
        sheetError = view.findViewById(R.id.sheetError);
        btnSave = view.findViewById(R.id.btnSave);

        // Форматирование подключается до предзаполнения, чтобы оно тоже прошло через него.
        inputAmount.addTextChangedListener(new AmountTextWatcher(inputAmount));

        boolean isEdit = expenseId > 0;
        sheetTitle.setText(isEdit ? R.string.sheet_edit : R.string.sheet_new);
        btnSave.setText(isEdit ? R.string.action_save_changes : R.string.action_save);
        if (isEdit) {
            inputAmount.setText(CurrencyUtils.toInput(requireArguments().getLong(ARG_AMOUNT)));
            inputAmount.setSelection(String.valueOf(inputAmount.getText()).length());
            String comment = requireArguments().getString(ARG_COMMENT);
            if (comment != null) {
                inputComment.setText(comment);
            }
        }

        updateDateButton();
        btnDate.setOnClickListener(v -> showDatePicker());
        reattachDatePickerListener();

        categoryChipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (rebuildingChips) {
                return;
            }
            selectedCategoryId = checkedIds.isEmpty() ? -1L : checkedIds.get(0);
            categoryError.setVisibility(View.GONE);
        });

        getChildFragmentManager().setFragmentResultListener(
                MainActivity.RESULT_CATEGORIES_CHANGED, getViewLifecycleOwner(),
                (requestKey, result) -> {
                    long newId = result.getLong(MainActivity.KEY_NEW_CATEGORY_ID, -1L);
                    Long selectAfter = newId > 0 ? newId
                            : (selectedCategoryId > 0 ? selectedCategoryId : null);
                    loadCategories(selectAfter);
                });

        btnSave.setOnClickListener(v -> save());

        if (getDialog() != null && getDialog().getWindow() != null) {
            getDialog().getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }

        loadCategories(selectedCategoryId > 0 ? selectedCategoryId : null);
    }

    @Override
    public void onStart() {
        super.onStart();
        Dialog dialog = getDialog();
        if (dialog instanceof BottomSheetDialog) {
            FrameLayout sheet = dialog.findViewById(
                    com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(sheet);
                behavior.setSkipCollapsed(true);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            }
        }
    }

    private void loadCategories(@Nullable Long selectAfter) {
        app.executors().query(categoryRepository::getAllCategories,
                new AppExecutors.ResultCallback<List<Category>>() {
                    @Override
                    public void onSuccess(List<Category> result) {
                        if (!isAdded()) {
                            return;
                        }
                        categories = result;
                        rebuildChips(selectAfter);
                    }

                    @Override
                    public void onError(Exception error) {
                        if (!isAdded()) {
                            return;
                        }
                        showError(categoryError, error);
                    }
                });
    }

    private void rebuildChips(@Nullable Long selectId) {
        rebuildingChips = true;
        categoryChipGroup.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        float density = getResources().getDisplayMetrics().density;
        int surface = ContextCompat.getColor(requireContext(), R.color.card);
        int textPrimary = ContextCompat.getColor(requireContext(), R.color.text_primary);
        int border = ContextCompat.getColor(requireContext(), R.color.border);

        long resolvedSelection = -1L;
        for (Category category : categories) {
            Chip chip = (Chip) inflater.inflate(
                    R.layout.item_category_chip, categoryChipGroup, false);
            chip.setId((int) category.getId());
            chip.setText(category.getName());

            int color = DonutChartView.parseColorSafe(category.getColorHex());
            int onColor = CategoryColors.onColor(color);
            applyChipSelectionStyle(chip, color, onColor, surface, textPrimary, border, density);

            if (selectId != null && category.getId() == selectId) {
                chip.setChecked(true);
                resolvedSelection = category.getId();
            }
            categoryChipGroup.addView(chip);
        }

        Chip addChip = (Chip) inflater.inflate(
                R.layout.item_add_category_chip, categoryChipGroup, false);
        addChip.setOnClickListener(v -> openAddCategory());
        categoryChipGroup.addView(addChip);
        rebuildingChips = false;

        selectedCategoryId = resolvedSelection;
        emptyCategoriesHint.setVisibility(categories.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /**
     * Выбранная категория: плотная заливка цветом категории, контрастный текст,
     * затемнённая обводка и галочка. Невыбранная: белая поверхность и тонкая граница.
     */
    private void applyChipSelectionStyle(Chip chip, int color, int onColor,
                                         int surface, int textPrimary, int border,
                                         float density) {
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{}
        };
        chip.setChipBackgroundColor(new ColorStateList(states, new int[]{color, surface}));
        chip.setTextColor(new ColorStateList(states, new int[]{onColor, textPrimary}));
        chip.setChipStrokeColor(new ColorStateList(states,
                new int[]{CategoryColors.darker(color), border}));
        chip.setChipStrokeWidth(2f * density);
        chip.setChipIconTint(ColorStateList.valueOf(color));
        chip.setCheckedIconTint(ColorStateList.valueOf(onColor));
        chip.setRippleColor(ColorStateList.valueOf(ColorUtils.setAlphaComponent(onColor, 40)));
    }

    private void openAddCategory() {
        if (getChildFragmentManager().findFragmentByTag(TAG_CATEGORIES) != null) {
            return;
        }
        new AddCategoryDialogFragment().show(getChildFragmentManager(), TAG_CATEGORIES);
    }

    private void showDatePicker() {
        if (getChildFragmentManager().findFragmentByTag(TAG_DATE_PICKER) != null) {
            return;
        }
        long utcMillis = DateUtils.fromIso(selectedDateIso)
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.pick_date)
                .setSelection(utcMillis)
                .build();
        picker.addOnPositiveButtonClickListener(this::onDatePicked);
        picker.show(getChildFragmentManager(), TAG_DATE_PICKER);
    }

    /** После поворота экрана слушатель пикера нужно подключить заново. */
    @SuppressWarnings("unchecked")
    private void reattachDatePickerListener() {
        Fragment existing = getChildFragmentManager().findFragmentByTag(TAG_DATE_PICKER);
        if (existing instanceof MaterialDatePicker) {
            ((MaterialDatePicker<Long>) existing).addOnPositiveButtonClickListener(this::onDatePicked);
        }
    }

    private void onDatePicked(Long utcMillis) {
        selectedDateIso = DateUtils.toIso(
                Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate());
        updateDateButton();
    }

    private void updateDateButton() {
        btnDate.setText(DateUtils.displayDate(selectedDateIso));
    }

    private void save() {
        if (saving) {
            return;
        }
        amountLayout.setError(null);
        categoryError.setVisibility(View.GONE);
        sheetError.setVisibility(View.GONE);

        final long amountKopecks;
        try {
            amountKopecks = CurrencyUtils.parseToKopecks(
                    String.valueOf(inputAmount.getText()), false);
        } catch (IllegalArgumentException e) {
            amountLayout.setError(e.getMessage());
            return;
        }
        if (selectedCategoryId <= 0) {
            categoryError.setText(R.string.error_select_category);
            categoryError.setVisibility(View.VISIBLE);
            return;
        }

        String comment = String.valueOf(inputComment.getText()).trim();
        final Expense expense = new Expense(
                expenseId > 0 ? expenseId : 0L,
                selectedCategoryId,
                amountKopecks,
                comment.isEmpty() ? null : comment,
                selectedDateIso);

        saving = true;
        btnSave.setEnabled(false);
        app.executors().query(() -> {
            if (expense.getId() > 0) {
                int rows = expenseRepository.update(expense);
                if (rows == 0) {
                    throw new IllegalStateException("Расход не найден");
                }
                return (long) rows;
            }
            return expenseRepository.insert(expense);
        }, new AppExecutors.ResultCallback<Long>() {
            @Override
            public void onSuccess(Long result) {
                if (!isAdded()) {
                    return;
                }
                Bundle bundle = new Bundle();
                bundle.putString(MainActivity.KEY_MONTH, DateUtils.monthKey(
                        YearMonth.from(DateUtils.fromIso(expense.getSpentAt()))));
                bundle.putLong(MainActivity.KEY_CATEGORY_ID, expense.getCategoryId());
                getParentFragmentManager().setFragmentResult(
                        MainActivity.RESULT_EXPENSE_SAVED, bundle);
                dismissAllowingStateLoss();
            }

            @Override
            public void onError(Exception error) {
                if (!isAdded()) {
                    return;
                }
                saving = false;
                btnSave.setEnabled(true);
                showError(sheetError, error);
            }
        });
    }

    private void showError(TextView target, Exception error) {
        String message = AppExecutors.userMessage(error);
        target.setText(message != null ? message : getString(R.string.generic_error));
        target.setVisibility(View.VISIBLE);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_CATEGORY_ID, selectedCategoryId);
        outState.putString(STATE_DATE, selectedDateIso);
    }
}