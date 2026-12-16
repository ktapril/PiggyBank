package com.example.piggybank.ui.main;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.piggybank.R;
import com.example.piggybank.model.ExpenseItem;
import com.example.piggybank.ui.custom.DonutChartView;
import com.example.piggybank.util.CurrencyUtils;
import com.example.piggybank.util.DateUtils;

import java.util.Objects;

public class ExpenseAdapter extends ListAdapter<ExpenseItem, ExpenseAdapter.ExpenseViewHolder> {

    public interface OnExpenseClick {
        void onExpenseClick(ExpenseItem item);
    }

    private static final DiffUtil.ItemCallback<ExpenseItem> DIFF =
            new DiffUtil.ItemCallback<ExpenseItem>() {
                @Override
                public boolean areItemsTheSame(@NonNull ExpenseItem oldItem,
                                               @NonNull ExpenseItem newItem) {
                    return oldItem.getId() == newItem.getId();
                }

                @Override
                public boolean areContentsTheSame(@NonNull ExpenseItem oldItem,
                                                  @NonNull ExpenseItem newItem) {
                    return oldItem.getAmountKopecks() == newItem.getAmountKopecks()
                            && oldItem.getCategoryId() == newItem.getCategoryId()
                            && Objects.equals(oldItem.getSpentAt(), newItem.getSpentAt())
                            && Objects.equals(oldItem.getComment(), newItem.getComment())
                            && Objects.equals(oldItem.getCategoryName(), newItem.getCategoryName())
                            && Objects.equals(oldItem.getCategoryColor(), newItem.getCategoryColor());
                }
            };

    private final OnExpenseClick listener;

    public ExpenseAdapter(OnExpenseClick listener) {
        super(DIFF);
        this.listener = listener;
    }

    @NonNull
    @Override
    public ExpenseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_expense, parent, false);
        return new ExpenseViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ExpenseViewHolder holder, int position) {
        ExpenseItem item = getItem(position);
        holder.dot.setBackgroundTintList(ColorStateList.valueOf(
                DonutChartView.parseColorSafe(item.getCategoryColor())));
        holder.category.setText(item.getCategoryName());

        String meta = DateUtils.displayDate(item.getSpentAt());
        String comment = item.getComment();
        if (comment != null && !comment.trim().isEmpty()) {
            meta = meta + " · " + comment;
        }
        holder.meta.setText(meta);
        holder.amount.setText(CurrencyUtils.format(item.getAmountKopecks()));
        holder.itemView.setOnClickListener(v -> listener.onExpenseClick(item));
    }

    static class ExpenseViewHolder extends RecyclerView.ViewHolder {
        final View dot;
        final TextView category;
        final TextView meta;
        final TextView amount;

        ExpenseViewHolder(@NonNull View itemView) {
            super(itemView);
            dot = itemView.findViewById(R.id.expenseDot);
            category = itemView.findViewById(R.id.expenseCategory);
            meta = itemView.findViewById(R.id.expenseMeta);
            amount = itemView.findViewById(R.id.expenseAmount);
        }
    }
}