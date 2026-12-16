package com.example.piggybank.ui.main;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.piggybank.PiggyBankApp;
import com.example.piggybank.R;
import com.example.piggybank.data.repository.AppExecutors;
import com.example.piggybank.data.repository.BudgetRepository;
import com.example.piggybank.data.repository.ExpenseRepository;
import com.example.piggybank.model.BudgetState;
import com.example.piggybank.model.CategoryStat;
import com.example.piggybank.model.Expense;
import com.example.piggybank.model.ExpenseItem;
import com.example.piggybank.ui.custom.DonutChartView;
import com.example.piggybank.ui.dialogs.AddCategoryDialogFragment;
import com.example.piggybank.ui.dialogs.AddEditExpenseBottomSheet;
import com.example.piggybank.ui.dialogs.SetBudgetDialogFragment;
import com.example.piggybank.util.CurrencyUtils;
import com.example.piggybank.util.DateUtils;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Главный экран: месяц, бюджет, диаграмма, легенда, список операций, FAB.
 * Бизнес-логика и SQL находятся в репозиториях и моделях; здесь — только
 * оркестрация загрузки и отображение. Все загрузки идут через AppExecutors,
 * устаревшие результаты отбрасываются счётчиком запросов.
 */
public class MainActivity extends AppCompatActivity {

    public static final String RESULT_EXPENSE_SAVED = "result_expense_saved";
    public static final String RESULT_BUDGET_CHANGED = "result_budget_changed";
    public static final String RESULT_CATEGORIES_CHANGED = "result_categories_changed";
    public static final String KEY_MONTH = "key_month";
    public static final String KEY_CATEGORY_ID = "key_category_id";
    public static final String KEY_NEW_CATEGORY_ID = "key_new_category_id";
    public static final String KEY_DELETED_CATEGORY_ID = "key_deleted_category_id";

    private static final String STATE_MONTH = "state_month";
    private static final String STATE_FILTER_ID = "state_filter_id";
    private static final String STATE_FILTER_NAME = "state_filter_name";
    private static final String STATE_FILTER_COLOR = "state_filter_color";
    private static final String TAG_EXPENSE_SHEET = "expense_sheet";
    private static final String TAG_BUDGET_DIALOG = "budget_dialog";
    private static final String TAG_CATEGORIES_DIALOG = "categories_dialog";

    /** Атомарный снимок месяца: один фоновый запрос — один согласованный рендер. */
    private static final class MonthSnapshot {
        final List<ExpenseItem> expenses;
        final long totalKopecks;
        final List<CategoryStat> stats;
        final BudgetState budget;

        MonthSnapshot(List<ExpenseItem> expenses, long totalKopecks,
                      List<CategoryStat> stats, BudgetState budget) {
            this.expenses = expenses;
            this.totalKopecks = totalKopecks;
            this.stats = stats;
            this.budget = budget;
        }
    }

    private PiggyBankApp app;
    private ExpenseRepository expenseRepository;
    private BudgetRepository budgetRepository;

    private YearMonth currentMonth;
    private Long selectedCategoryId;
    private String selectedCategoryName;
    private int selectedCategoryColor;
    private long currentLimitKopecks;
    private int loadCounter;

    private View root;
    private NestedScrollView mainScroll;
    private TextView monthTitle;
    private LinearLayout budgetNotSetGroup;
    private LinearLayout budgetActiveGroup;
    private TextView budgetValueLabel;
    private TextView budgetValue;
    private TextView budgetMeta;
    private LinearProgressIndicator budgetProgress;
    private TextView budgetPercent;
    private DonutChartView donutChart;
    private TextView legendHint;
    private RecyclerView legendList;
    private CategoryLegendAdapter legendAdapter;
    private TextView expenseCount;
    private Chip filterChip;
    private RecyclerView expenseList;
    private ExpenseAdapter expenseAdapter;
    private TextView emptyExpenses;
    private FloatingActionButton fabAdd;

    private final Paint swipeBackgroundPaint = new Paint();
    private Drawable swipeDeleteIcon;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        app = (PiggyBankApp) getApplication();
        expenseRepository = app.expenseRepository();
        budgetRepository = app.budgetRepository();

        currentMonth = YearMonth.now();
        selectedCategoryId = null;
        selectedCategoryName = null;
        selectedCategoryColor = 0;
        if (savedInstanceState != null) {
            try {
                currentMonth = YearMonth.parse(savedInstanceState.getString(STATE_MONTH));
            } catch (DateTimeParseException | NullPointerException e) {
                currentMonth = YearMonth.now();
            }
            long filterId = savedInstanceState.getLong(STATE_FILTER_ID, -1L);
            if (filterId > 0) {
                selectedCategoryId = filterId;
                selectedCategoryName = savedInstanceState.getString(STATE_FILTER_NAME);
                selectedCategoryColor = savedInstanceState.getInt(STATE_FILTER_COLOR, 0);
            }
        }

        bindViews();
        setupToolbar();
        setupLists();
        setupSwipeToDelete();
        setupListeners();
        setupFragmentResults();
        applyWindowInsets();

        monthTitle.setText(DateUtils.monthTitle(currentMonth));
        refresh();
    }

    private void bindViews() {
        root = findViewById(R.id.coordinator);
        mainScroll = findViewById(R.id.mainScroll);
        monthTitle = findViewById(R.id.monthTitle);
        budgetNotSetGroup = findViewById(R.id.budgetNotSetGroup);
        budgetActiveGroup = findViewById(R.id.budgetActiveGroup);
        budgetValueLabel = findViewById(R.id.budgetValueLabel);
        budgetValue = findViewById(R.id.budgetValue);
        budgetMeta = findViewById(R.id.budgetMeta);
        budgetProgress = findViewById(R.id.budgetProgress);
        budgetPercent = findViewById(R.id.budgetPercent);
        donutChart = findViewById(R.id.donutChart);
        legendHint = findViewById(R.id.legendHint);
        legendList = findViewById(R.id.legendList);
        expenseCount = findViewById(R.id.expenseCount);
        filterChip = findViewById(R.id.filterChip);
        expenseList = findViewById(R.id.expenseList);
        emptyExpenses = findViewById(R.id.emptyExpenses);
        fabAdd = findViewById(R.id.fabAdd);
    }

    private void setupToolbar() {
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.inflateMenu(R.menu.menu_main);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.actionCategories) {
                openCategoriesDialog();
                return true;
            }
            return false;
        });

        TextView toolbarTitle = findViewById(R.id.toolbarTitle);
        String name = getString(R.string.app_name);
        SpannableString title = new SpannableString(name);
        title.setSpan(new ForegroundColorSpan(
                        ContextCompat.getColor(this, R.color.text_primary)),
                0, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        title.setSpan(new ForegroundColorSpan(
                        ContextCompat.getColor(this, R.color.accent)),
                5, name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        toolbarTitle.setText(title);
    }

    private void setupLists() {
        expenseAdapter = new ExpenseAdapter(this::openExpenseSheet);
        expenseList.setLayoutManager(new LinearLayoutManager(this));
        expenseList.setAdapter(expenseAdapter);
        DividerItemDecoration divider =
                new DividerItemDecoration(this, DividerItemDecoration.VERTICAL);
        Drawable dividerDrawable = ContextCompat.getDrawable(this, R.drawable.list_divider);
        if (dividerDrawable != null) {
            divider.setDrawable(dividerDrawable);
        }
        expenseList.addItemDecoration(divider);

        legendAdapter = new CategoryLegendAdapter(this::onLegendCategoryClick);
        legendList.setLayoutManager(new LinearLayoutManager(this));
        legendList.setAdapter(legendAdapter);
    }

    private void setupSwipeToDelete() {
        swipeDeleteIcon = ContextCompat.getDrawable(this, R.drawable.ic_delete);
        if (swipeDeleteIcon != null) {
            swipeDeleteIcon = swipeDeleteIcon.mutate();
            swipeDeleteIcon.setTint(Color.WHITE);
        }
        float density = getResources().getDisplayMetrics().density;

        ItemTouchHelper.SimpleCallback callback =
                new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
                    @Override
                    public boolean onMove(@NonNull RecyclerView recyclerView,
                                          @NonNull RecyclerView.ViewHolder viewHolder,
                                          @NonNull RecyclerView.ViewHolder target) {
                        return false;
                    }

                    @Override
                    public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder,
                                         int direction) {
                        int position = viewHolder.getBindingAdapterPosition();
                        if (position == RecyclerView.NO_POSITION) {
                            return;
                        }
                        ExpenseItem item = expenseAdapter.getCurrentList().get(position);
                        deleteWithUndo(item);
                    }

                    @Override
                    public void onChildDraw(@NonNull Canvas canvas,
                                            @NonNull RecyclerView recyclerView,
                                            @NonNull RecyclerView.ViewHolder viewHolder,
                                            float dX, float dY, int actionState,
                                            boolean isCurrentlyActive) {
                        View itemView = viewHolder.itemView;
                        if (dX < 0 && actionState == ItemTouchHelper.ACTION_STATE_SWIPE) {
                            float fraction = Math.min(1f, -dX / Math.max(1, itemView.getWidth()));
                            swipeBackgroundPaint.setColor(
                                    ContextCompat.getColor(MainActivity.this, R.color.red));
                            swipeBackgroundPaint.setAlpha(
                                    (int) (255 * Math.min(1f, fraction * 1.6f)));
                            canvas.drawRect(itemView.getLeft(), itemView.getTop(),
                                    itemView.getRight(), itemView.getBottom(),
                                    swipeBackgroundPaint);
                            if (swipeDeleteIcon != null) {
                                int size = (int) (24 * density);
                                int margin = (int) (20 * density);
                                int centerY = (itemView.getTop() + itemView.getBottom()) / 2;
                                swipeDeleteIcon.setAlpha((int) (255 * fraction));
                                swipeDeleteIcon.setBounds(
                                        itemView.getRight() - margin - size, centerY - size / 2,
                                        itemView.getRight() - margin, centerY + size / 2);
                                swipeDeleteIcon.draw(canvas);
                            }
                        }
                        super.onChildDraw(canvas, recyclerView, viewHolder, dX, dY,
                                actionState, isCurrentlyActive);
                    }
                };
        new ItemTouchHelper(callback).attachToRecyclerView(expenseList);
    }

    private void setupListeners() {
        ImageButton prev = findViewById(R.id.btnPrevMonth);
        ImageButton next = findViewById(R.id.btnNextMonth);
        prev.setOnClickListener(v -> switchMonth(-1));
        next.setOnClickListener(v -> switchMonth(1));

        findViewById(R.id.budgetCard).setOnClickListener(v -> openBudgetDialog());
        findViewById(R.id.btnSetBudget).setOnClickListener(v -> openBudgetDialog());
        fabAdd.setOnClickListener(v -> openExpenseSheet(null));
        filterChip.setOnCloseIconClickListener(v -> clearFilter());
        filterChip.setCloseIconContentDescription(getString(R.string.clear_filter));
    }

    private void setupFragmentResults() {
        getSupportFragmentManager().setFragmentResultListener(
                RESULT_EXPENSE_SAVED, this, (requestKey, result) -> {
                    String monthKey = result.getString(KEY_MONTH);
                    long categoryId = result.getLong(KEY_CATEGORY_ID, -1L);
                    if (monthKey != null && !monthKey.equals(DateUtils.monthKey(currentMonth))) {
                        try {
                            currentMonth = YearMonth.parse(monthKey);
                        } catch (DateTimeParseException e) {
                            currentMonth = YearMonth.now();
                        }
                    }
                    // Если сохранённый расход не попадает в активный фильтр — снимаем фильтр,
                    // чтобы пользователь сразу увидел результат.
                    if (selectedCategoryId != null && categoryId != selectedCategoryId) {
                        selectedCategoryId = null;
                        selectedCategoryName = null;
                        selectedCategoryColor = 0;
                    }
                    refresh();
                });

        getSupportFragmentManager().setFragmentResultListener(
                RESULT_BUDGET_CHANGED, this, (requestKey, result) -> refresh());

        getSupportFragmentManager().setFragmentResultListener(
                RESULT_CATEGORIES_CHANGED, this, (requestKey, result) -> {
                    long deletedId = result.getLong(KEY_DELETED_CATEGORY_ID, -1L);
                    if (selectedCategoryId != null && selectedCategoryId == deletedId) {
                        selectedCategoryId = null;
                        selectedCategoryName = null;
                        selectedCategoryColor = 0;
                    }
                    refresh();
                });
    }

    private void applyWindowInsets() {
        // Edge-to-edge на Android 15 (targetSdk 35); на старых версиях insets будут нулевыми.
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    private boolean isAlive() {
        return !isFinishing() && !isDestroyed();
    }

    private void switchMonth(int delta) {
        currentMonth = currentMonth.plusMonths(delta);
        monthTitle.setText(DateUtils.monthTitle(currentMonth));
        refresh();
    }

    /** Полная загрузка месяца одним фоновым заданием. */
    private void refresh() {
        final int requestId = ++loadCounter;
        final YearMonth month = currentMonth;
        final Long filterId = selectedCategoryId;
        app.executors().query(() -> {
            List<ExpenseItem> items = expenseRepository.getExpensesForMonth(month, filterId);
            long total = expenseRepository.getMonthTotalKopecks(month);
            List<CategoryStat> stats = expenseRepository.getCategoryStats(month);
            long limit = budgetRepository.getLimitKopecks(month);
            return new MonthSnapshot(items, total, stats, BudgetState.compute(limit, total));
        }, new AppExecutors.ResultCallback<MonthSnapshot>() {
            @Override
            public void onSuccess(MonthSnapshot snapshot) {
                if (!isAlive() || requestId != loadCounter) {
                    return;
                }
                render(snapshot);
            }

            @Override
            public void onError(Exception error) {
                if (!isAlive() || requestId != loadCounter) {
                    return;
                }
                showSnackbar(resolveMessage(error));
            }
        });
    }

    /** Лёгкое обновление только списка (переключение фильтра). */
    private void refreshExpensesOnly() {
        final int requestId = ++loadCounter;
        final YearMonth month = currentMonth;
        final Long filterId = selectedCategoryId;
        app.executors().query(() -> expenseRepository.getExpensesForMonth(month, filterId),
                new AppExecutors.ResultCallback<List<ExpenseItem>>() {
                    @Override
                    public void onSuccess(List<ExpenseItem> items) {
                        if (!isAlive() || requestId != loadCounter) {
                            return;
                        }
                        renderExpenses(items);
                    }

                    @Override
                    public void onError(Exception error) {
                        if (!isAlive() || requestId != loadCounter) {
                            return;
                        }
                        showSnackbar(resolveMessage(error));
                    }
                });
    }

    private void render(MonthSnapshot snapshot) {
        monthTitle.setText(DateUtils.monthTitle(currentMonth));
        renderBudget(snapshot.budget);

        // Диаграмма и легенда всегда показывают ПОЛНУЮ статистику месяца,
        // фильтр влияет только на список операций.
        donutChart.setData(snapshot.stats, snapshot.totalKopecks);
        donutChart.setSelectedCategory(selectedCategoryId);
        legendAdapter.submit(snapshot.stats, selectedCategoryId);
        boolean hasStats = !snapshot.stats.isEmpty();
        legendList.setVisibility(hasStats ? View.VISIBLE : View.GONE);
        legendHint.setVisibility(hasStats ? View.VISIBLE : View.GONE);

        renderExpenses(snapshot.expenses);
        updateFilterChip();
    }

    private void renderExpenses(List<ExpenseItem> items) {
        expenseAdapter.submitList(items);
        expenseCount.setText(String.valueOf(items.size()));
        if (items.isEmpty()) {
            emptyExpenses.setText(selectedCategoryId != null && selectedCategoryName != null
                    ? getString(R.string.operations_empty_filtered, selectedCategoryName)
                    : getString(R.string.operations_empty));
            emptyExpenses.setVisibility(View.VISIBLE);
        } else {
            emptyExpenses.setVisibility(View.GONE);
        }
    }

    private void renderBudget(BudgetState state) {
        currentLimitKopecks = state.getLimitAmountKopecks();
        if (state.getStatus() == BudgetState.Status.NOT_SET) {
            budgetNotSetGroup.setVisibility(View.VISIBLE);
            budgetActiveGroup.setVisibility(View.GONE);
            return;
        }
        budgetNotSetGroup.setVisibility(View.GONE);
        budgetActiveGroup.setVisibility(View.VISIBLE);

        boolean exceeded = state.getStatus() == BudgetState.Status.EXCEEDED;
        int roundedPercent = Math.round(state.getActualPercentage());
        int color = ContextCompat.getColor(this, exceeded ? R.color.red
                : roundedPercent <= 75 ? R.color.green : R.color.amber);

        budgetValueLabel.setText(exceeded
                ? R.string.budget_exceeded : R.string.budget_remaining);
        long value = exceeded
                ? state.getSpentAmountKopecks() - state.getLimitAmountKopecks()
                : state.getRemainingAmountKopecks();
        budgetValue.setText(CurrencyUtils.format(value));
        budgetValue.setTextColor(ContextCompat.getColor(this,
                exceeded ? R.color.red : R.color.text_primary));
        budgetMeta.setText(getString(R.string.budget_spent_of,
                CurrencyUtils.format(state.getSpentAmountKopecks()),
                CurrencyUtils.format(state.getLimitAmountKopecks())));
        budgetProgress.setIndicatorColor(color);
        budgetProgress.setProgressCompat(state.getProgressBarValue(), true);
        budgetPercent.setText(getString(R.string.budget_used,
                CurrencyUtils.formatPercent(state.getActualPercentage())));
        budgetPercent.setTextColor(color);
    }

    private void updateFilterChip() {
        if (selectedCategoryId == null || selectedCategoryName == null) {
            filterChip.setVisibility(View.GONE);
            return;
        }
        int color = selectedCategoryColor != 0
                ? selectedCategoryColor : ContextCompat.getColor(this, R.color.accent);
        filterChip.setText(selectedCategoryName);
        filterChip.setChipIconTint(ColorStateList.valueOf(color));
        filterChip.setChipBackgroundColor(ColorStateList.valueOf(
                ColorUtils.setAlphaComponent(color, 28)));
        filterChip.setCloseIconTint(ColorStateList.valueOf(color));
        filterChip.setVisibility(View.VISIBLE);
    }

    private void onLegendCategoryClick(CategoryStat stat) {
        if (selectedCategoryId != null && selectedCategoryId == stat.getCategoryId()) {
            clearFilter();
            return;
        }
        selectedCategoryId = stat.getCategoryId();
        selectedCategoryName = stat.getCategoryName();
        selectedCategoryColor = DonutChartView.parseColorSafe(stat.getCategoryColor());
        donutChart.setSelectedCategory(selectedCategoryId);
        legendAdapter.setSelected(selectedCategoryId);
        updateFilterChip();
        refreshExpensesOnly();
    }

    private void clearFilter() {
        selectedCategoryId = null;
        selectedCategoryName = null;
        selectedCategoryColor = 0;
        donutChart.setSelectedCategory(null);
        legendAdapter.setSelected(null);
        updateFilterChip();
        refreshExpensesOnly();
    }

    private void openExpenseSheet(@Nullable ExpenseItem item) {
        if (getSupportFragmentManager().findFragmentByTag(TAG_EXPENSE_SHEET) != null) {
            return;
        }
        AddEditExpenseBottomSheet.newInstance(item, currentMonth)
                .show(getSupportFragmentManager(), TAG_EXPENSE_SHEET);
    }

    private void openBudgetDialog() {
        if (getSupportFragmentManager().findFragmentByTag(TAG_BUDGET_DIALOG) != null) {
            return;
        }
        SetBudgetDialogFragment.newInstance(currentMonth, currentLimitKopecks)
                .show(getSupportFragmentManager(), TAG_BUDGET_DIALOG);
    }

    private void openCategoriesDialog() {
        if (getSupportFragmentManager().findFragmentByTag(TAG_CATEGORIES_DIALOG) != null) {
            return;
        }
        new AddCategoryDialogFragment()
                .show(getSupportFragmentManager(), TAG_CATEGORIES_DIALOG);
    }

    /** Оптимистичное удаление + Snackbar с отменой (восстановление записи). */
    private void deleteWithUndo(ExpenseItem item) {
        List<ExpenseItem> optimistic = new ArrayList<>(expenseAdapter.getCurrentList());
        for (int i = 0; i < optimistic.size(); i++) {
            if (optimistic.get(i).getId() == item.getId()) {
                optimistic.remove(i);
                break;
            }
        }
        expenseAdapter.submitList(optimistic);

        app.executors().query(() -> expenseRepository.delete(item.getId()),
                new AppExecutors.ResultCallback<Integer>() {
                    @Override
                    public void onSuccess(Integer result) {
                        if (!isAlive()) {
                            return;
                        }
                        refresh();
                        Snackbar.make(root, R.string.expense_deleted, Snackbar.LENGTH_LONG)
                                .setAnchorView(fabAdd)
                                .setAction(R.string.action_undo, v -> undoDelete(item))
                                .show();
                    }

                    @Override
                    public void onError(Exception error) {
                        if (!isAlive()) {
                            return;
                        }
                        refresh();
                        showSnackbar(resolveMessage(error));
                    }
                });
    }

    private void undoDelete(ExpenseItem item) {
        app.executors().query(() -> {
            try {
                return expenseRepository.insert(new Expense(
                        0L, item.getCategoryId(), item.getAmountKopecks(),
                        item.getComment(), item.getSpentAt()));
            } catch (android.database.sqlite.SQLiteConstraintException e) {
                throw new IllegalArgumentException(
                        "Не удалось восстановить расход: категория была удалена");
            }
        }, new AppExecutors.ResultCallback<Long>() {
            @Override
            public void onSuccess(Long result) {
                if (!isAlive()) {
                    return;
                }
                refresh();
                Snackbar.make(root, R.string.expense_restored, Snackbar.LENGTH_SHORT)
                        .setAnchorView(fabAdd)
                        .show();
            }

            @Override
            public void onError(Exception error) {
                if (!isAlive()) {
                    return;
                }
                refresh();
                showSnackbar(resolveMessage(error));
            }
        });
    }

    private String resolveMessage(Exception error) {
        String message = AppExecutors.userMessage(error);
        return message != null ? message : getString(R.string.generic_error);
    }

    private void showSnackbar(String message) {
        Snackbar.make(root, message, Snackbar.LENGTH_LONG)
                .setAnchorView(fabAdd)
                .show();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_MONTH, DateUtils.monthKey(currentMonth));
        outState.putLong(STATE_FILTER_ID, selectedCategoryId != null ? selectedCategoryId : -1L);
        outState.putString(STATE_FILTER_NAME, selectedCategoryName);
        outState.putInt(STATE_FILTER_COLOR, selectedCategoryColor);
    }
}