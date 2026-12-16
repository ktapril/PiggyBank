package com.example.piggybank.ui.main;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;

import com.example.piggybank.R;
import com.example.piggybank.model.CategoryStat;
import com.example.piggybank.ui.custom.DonutChartView;
import com.example.piggybank.util.CurrencyUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Легенда диаграммы: маркер, название, сумма, процент.
 * Нажатие включает фильтр списка, повторное — снимает.
 * Выбранный элемент подсвечивается цветом категории, остальные приглушаются.
 */
public class CategoryLegendAdapter extends RecyclerView.Adapter<CategoryLegendAdapter.LegendViewHolder> {

    public interface OnCategoryClick {
        void onCategoryClick(CategoryStat stat);
    }

    private final List<CategoryStat> items = new ArrayList<>();
    private final OnCategoryClick listener;
    private Long selectedCategoryId = null;

    public CategoryLegendAdapter(OnCategoryClick listener) {
        this.listener = listener;
    }

    public void submit(List<CategoryStat> newItems, Long selectedId) {
        items.clear();
        items.addAll(newItems);
        selectedCategoryId = selectedId;
        notifyDataSetChanged();
    }

    public void setSelected(Long selectedId) {
        selectedCategoryId = selectedId;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public LegendViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_legend, parent, false);
        return new LegendViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull LegendViewHolder holder, int position) {
        CategoryStat stat = items.get(position);
        int color = DonutChartView.parseColorSafe(stat.getCategoryColor());
        float density = holder.itemView.getResources().getDisplayMetrics().density;

        boolean isSelected = selectedCategoryId != null
                && stat.getCategoryId() == selectedCategoryId;
        boolean isDimmed = selectedCategoryId != null && !isSelected;

        holder.dot.setBackgroundTintList(ColorStateList.valueOf(color));
        holder.name.setText(stat.getCategoryName());
        holder.name.setTypeface(isSelected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        holder.amount.setText(CurrencyUtils.format(stat.getTotalAmountKopecks()));
        holder.percent.setText(CurrencyUtils.formatPercent(stat.getPercentage()));

        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(10f * density);
        if (isSelected) {
            background.setColor(ColorUtils.setAlphaComponent(color, 26));
            background.setStroke((int) (1.5f * density + 0.5f), color);
        } else {
            background.setColor(Color.TRANSPARENT);
        }
        holder.itemView.setBackground(background);
        holder.itemView.setAlpha(isDimmed ? 0.55f : 1f);
        holder.itemView.setOnClickListener(v -> listener.onCategoryClick(stat));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class LegendViewHolder extends RecyclerView.ViewHolder {
        final View dot;
        final TextView name;
        final TextView amount;
        final TextView percent;

        LegendViewHolder(@NonNull View itemView) {
            super(itemView);
            dot = itemView.findViewById(R.id.legendDot);
            name = itemView.findViewById(R.id.legendName);
            amount = itemView.findViewById(R.id.legendAmount);
            percent = itemView.findViewById(R.id.legendPercent);
        }
    }
}