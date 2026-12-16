package com.example.piggybank.ui.dialogs;

import android.app.Dialog;
import android.content.res.TypedArray;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.fragment.app.DialogFragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.piggybank.PiggyBankApp;
import com.example.piggybank.R;
import com.example.piggybank.data.repository.AppExecutors;
import com.example.piggybank.data.repository.CategoryRepository;
import com.example.piggybank.model.Category;
import com.example.piggybank.ui.custom.DonutChartView;
import com.example.piggybank.ui.main.MainActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Управление категориями: просмотр, добавление с выбором цвета из палитры,
 * удаление (запрещено, если есть связанные расходы).
 */
public class AddCategoryDialogFragment extends DialogFragment {

    private static final String STATE_COLOR_INDEX = "state_color_index";

    private PiggyBankApp app;
    private CategoryRepository categoryRepository;
    private int[] palette;
    private int selectedColorIndex;
    private boolean busy;

    private ManageAdapter manageAdapter;
    private SwatchAdapter swatchAdapter;
    private TextInputLayout nameLayout;
    private TextInputEditText nameInput;
    private TextView message;
    private MaterialButton btnAdd;

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        app = (PiggyBankApp) requireActivity().getApplication();
        categoryRepository = app.categoryRepository();
        if (savedInstanceState != null) {
            selectedColorIndex = savedInstanceState.getInt(STATE_COLOR_INDEX, 0);
        }

        TypedArray colors = getResources().obtainTypedArray(R.array.category_palette);
        palette = new int[colors.length()];
        for (int i = 0; i < colors.length(); i++) {
            palette[i] = colors.getColor(i, 0xFF607D8B);
        }
        colors.recycle();
        if (selectedColorIndex < 0 || selectedColorIndex >= palette.length) {
            selectedColorIndex = 0;
        }

        View view = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_add_category, null);
        nameLayout = view.findViewById(R.id.categoryNameLayout);
        nameInput = view.findViewById(R.id.inputCategoryName);
        message = view.findViewById(R.id.categoryMessage);
        btnAdd = view.findViewById(R.id.btnAddCategory);

        RecyclerView manageList = view.findViewById(R.id.manageList);
        manageList.setLayoutManager(new LinearLayoutManager(requireContext()));
        manageAdapter = new ManageAdapter();
        manageList.setAdapter(manageAdapter);

        RecyclerView colorGrid = view.findViewById(R.id.colorGrid);
        colorGrid.setLayoutManager(new GridLayoutManager(requireContext(), 6));
        swatchAdapter = new SwatchAdapter();
        colorGrid.setAdapter(swatchAdapter);

        btnAdd.setOnClickListener(v -> addCategory());
        loadCategories();

        return new MaterialAlertDialogBuilder(requireContext())
                .setView(view)
                .setPositiveButton(R.string.action_done, null)
                .create();
    }

    private void loadCategories() {
        app.executors().query(categoryRepository::getAllCategories,
                new AppExecutors.ResultCallback<List<Category>>() {
                    @Override
                    public void onSuccess(List<Category> result) {
                        if (!isAdded()) {
                            return;
                        }
                        manageAdapter.submit(result);
                    }

                    @Override
                    public void onError(Exception error) {
                        if (!isAdded()) {
                            return;
                        }
                        showMessage(false, resolveMessage(error));
                    }
                });
    }

    private void addCategory() {
        if (busy) {
            return;
        }
        nameLayout.setError(null);
        message.setVisibility(View.GONE);
        final String name = String.valueOf(nameInput.getText());
        final String colorHex = String.format(Locale.US, "#%06X",
                0xFFFFFF & palette[selectedColorIndex]);

        busy = true;
        btnAdd.setEnabled(false);
        app.executors().query(() -> categoryRepository.addCategory(name, colorHex),
                new AppExecutors.ResultCallback<Long>() {
                    @Override
                    public void onSuccess(Long newId) {
                        if (!isAdded()) {
                            return;
                        }
                        busy = false;
                        btnAdd.setEnabled(true);
                        nameInput.setText("");
                        showMessage(true, getString(R.string.category_added));
                        loadCategories();
                        Bundle result = new Bundle();
                        result.putLong(MainActivity.KEY_NEW_CATEGORY_ID, newId);
                        getParentFragmentManager().setFragmentResult(
                                MainActivity.RESULT_CATEGORIES_CHANGED, result);
                    }

                    @Override
                    public void onError(Exception error) {
                        if (!isAdded()) {
                            return;
                        }
                        busy = false;
                        btnAdd.setEnabled(true);
                        String userMessage = AppExecutors.userMessage(error);
                        if (userMessage != null) {
                            nameLayout.setError(userMessage);
                        } else {
                            showMessage(false, getString(R.string.generic_error));
                        }
                    }
                });
    }

    private void deleteCategory(Category category) {
        app.executors().query(() -> categoryRepository.deleteCategory(category.getId()),
                new AppExecutors.ResultCallback<Integer>() {
                    @Override
                    public void onSuccess(Integer result) {
                        if (!isAdded()) {
                            return;
                        }
                        loadCategories();
                        showMessage(true, getString(
                                R.string.category_deleted, category.getName()));
                        Bundle bundle = new Bundle();
                        bundle.putLong(MainActivity.KEY_DELETED_CATEGORY_ID, category.getId());
                        getParentFragmentManager().setFragmentResult(
                                MainActivity.RESULT_CATEGORIES_CHANGED, bundle);
                    }

                    @Override
                    public void onError(Exception error) {
                        if (!isAdded()) {
                            return;
                        }
                        showMessage(false, resolveMessage(error));
                    }
                });
    }

    private String resolveMessage(Exception error) {
        String userMessage = AppExecutors.userMessage(error);
        return userMessage != null ? userMessage : getString(R.string.generic_error);
    }

    private void showMessage(boolean success, String text) {
        message.setText(text);
        message.setTextColor(ContextCompat.getColor(requireContext(),
                success ? R.color.green : R.color.red));
        message.setVisibility(View.VISIBLE);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_COLOR_INDEX, selectedColorIndex);
    }

    /** Список существующих категорий с кнопкой удаления. */
    private class ManageAdapter extends RecyclerView.Adapter<ManageAdapter.ManageViewHolder> {

        private final List<Category> items = new ArrayList<>();

        void submit(List<Category> newItems) {
            items.clear();
            items.addAll(newItems);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ManageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ManageViewHolder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_category_manage, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ManageViewHolder holder, int position) {
            Category category = items.get(position);
            int color = DonutChartView.parseColorSafe(category.getColorHex());
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(color);
            holder.dot.setBackground(dot);
            holder.name.setText(category.getName());
            holder.delete.setOnClickListener(v -> deleteCategory(category));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class ManageViewHolder extends RecyclerView.ViewHolder {
            final View dot;
            final TextView name;
            final ImageButton delete;

            ManageViewHolder(@NonNull View itemView) {
                super(itemView);
                dot = itemView.findViewById(R.id.manageDot);
                name = itemView.findViewById(R.id.manageName);
                delete = itemView.findViewById(R.id.btnManageDelete);
            }
        }
    }

    /** Палитра цветов новой категории. */
    private class SwatchAdapter extends RecyclerView.Adapter<SwatchAdapter.SwatchViewHolder> {

        @NonNull
        @Override
        public SwatchViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new SwatchViewHolder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_color_swatch, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull SwatchViewHolder holder, int position) {
            int color = palette[position];
            boolean selected = position == selectedColorIndex;
            float density = holder.itemView.getResources().getDisplayMetrics().density;

            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(color);
            if (selected) {
                circle.setStroke((int) (2.5f * density + 0.5f), 0xFF111827);
            }
            holder.circle.setBackground(circle);
            holder.check.setVisibility(selected ? View.VISIBLE : View.GONE);
            // Галочка контрастна и на светлых, и на тёмных оттенках.
            holder.check.setColorFilter(ColorUtils.calculateLuminance(color) > 0.45
                    ? 0xFF111827 : 0xFFFFFFFF);
            holder.itemView.setContentDescription(
                    getString(R.string.color_swatch, position + 1));
            holder.itemView.setOnClickListener(v -> {
                selectedColorIndex = holder.getBindingAdapterPosition();
                notifyDataSetChanged();
            });
        }

        @Override
        public int getItemCount() {
            return palette.length;
        }

        class SwatchViewHolder extends RecyclerView.ViewHolder {
            final View circle;
            final ImageView check;

            SwatchViewHolder(@NonNull View itemView) {
                super(itemView);
                circle = itemView.findViewById(R.id.swatchCircle);
                check = itemView.findViewById(R.id.swatchCheck);
            }
        }
    }
}