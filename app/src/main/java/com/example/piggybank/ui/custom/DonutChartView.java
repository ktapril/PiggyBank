package com.example.piggybank.ui.custom;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.piggybank.R;
import com.example.piggybank.model.CategoryStat;
import com.example.piggybank.util.CurrencyUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Кольцевая диаграмма на Canvas без сторонних библиотек.
 * Углы строго пропорциональны суммам (без искусственных минимумов);
 * разделители рисуются поверх дуг и не искажают пропорции.
 * Выбранная категория выделяется, остальные приглушаются.
 */
public class DonutChartView extends View {

    private static final int FALLBACK_COLOR = 0xFF607D8B;

    private final Paint segmentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint separatorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyTitlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyHintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcRect = new RectF();

    private final float density;
    private final float scaledDensity;

    private List<CategoryStat> stats = Collections.emptyList();
    private long totalKopecks = 0L;
    private Long selectedCategoryId = null;
    private float animationProgress = 1f;
    private ValueAnimator animator;

    public DonutChartView(Context context) {
        this(context, null);
    }

    public DonutChartView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public DonutChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        density = getResources().getDisplayMetrics().density;
        scaledDensity = getResources().getDisplayMetrics().scaledDensity;

        segmentPaint.setStyle(Paint.Style.STROKE);
        segmentPaint.setStrokeCap(Paint.Cap.BUTT);

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setColor(ContextCompat.getColor(context, R.color.border));

        separatorPaint.setStyle(Paint.Style.STROKE);
        separatorPaint.setColor(ContextCompat.getColor(context, R.color.card));
        separatorPaint.setStrokeWidth(2f * density);

        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setColor(ContextCompat.getColor(context, R.color.text_secondary));
        labelPaint.setTextSize(12f * scaledDensity);

        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setColor(ContextCompat.getColor(context, R.color.text_primary));
        valuePaint.setTypeface(Typeface.DEFAULT_BOLD);
        valuePaint.setFontFeatureSettings("tnum");

        emptyTitlePaint.setTextAlign(Paint.Align.CENTER);
        emptyTitlePaint.setColor(ContextCompat.getColor(context, R.color.text_secondary));
        emptyTitlePaint.setTextSize(15f * scaledDensity);
        emptyTitlePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));

        emptyHintPaint.setTextAlign(Paint.Align.CENTER);
        emptyHintPaint.setColor(ContextCompat.getColor(context, R.color.text_tertiary));
        emptyHintPaint.setTextSize(12f * scaledDensity);

        setContentDescription(context.getString(R.string.chart_desc_empty));
    }

    /** Новые данные месяца: перезапускает анимацию развёртывания кольца. */
    public void setData(List<CategoryStat> newStats, long total) {
        cancelAnimator();
        stats = new ArrayList<>(newStats);
        totalKopecks = total;
        if (stats.isEmpty() || total <= 0) {
            animationProgress = 1f;
            setContentDescription(getContext().getString(R.string.chart_desc_empty));
            invalidate();
            return;
        }
        setContentDescription(getContext().getString(
                R.string.chart_desc, CurrencyUtils.format(total)));
        animationProgress = 0f;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(550);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(animation -> {
            animationProgress = (float) animation.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    /** Подсветка выбранной категории без перезапуска анимации. */
    public void setSelectedCategory(@Nullable Long categoryId) {
        selectedCategoryId = categoryId;
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelAnimator();
        super.onDetachedFromWindow();
    }

    private void cancelAnimator() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int defaultSize = (int) (230 * density);
        int width = resolveSize(defaultSize, widthMeasureSpec);
        int height = resolveSize(defaultSize, heightMeasureSpec);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float availableWidth = getWidth() - getPaddingLeft() - getPaddingRight();
        float availableHeight = getHeight() - getPaddingTop() - getPaddingBottom();
        float size = Math.min(availableWidth, availableHeight);
        if (size <= 0) {
            return;
        }
        float cx = getPaddingLeft() + availableWidth / 2f;
        float cy = getPaddingTop() + availableHeight / 2f;

        float baseStroke = size * 0.135f;
        float extraStroke = baseStroke * 0.25f;
        float maxStroke = baseStroke + extraStroke;
        float radius = size / 2f - maxStroke / 2f - 2f * density;
        arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius);
        trackPaint.setStrokeWidth(baseStroke);

        if (stats.isEmpty() || totalKopecks <= 0) {
            canvas.drawArc(arcRect, 0f, 360f, false, trackPaint);
            canvas.drawText(getContext().getString(R.string.chart_no_data),
                    cx, cy + 2f * scaledDensity, emptyTitlePaint);
            canvas.drawText(getContext().getString(R.string.chart_empty_hint),
                    cx, cy + 20f * scaledDensity, emptyHintPaint);
            return;
        }

        // Серое кольцо под сегментами: во время анимации остаток выглядит аккуратно.
        canvas.drawArc(arcRect, 0f, 360f, false, trackPaint);

        int count = stats.size();
        float[] sweeps = new float[count];
        float startAngle = -90f;
        for (int i = 0; i < count; i++) {
            CategoryStat stat = stats.get(i);
            // float допустим: это графика, а не денежная арифметика.
            float fullSweep = (stat.getTotalAmountKopecks() / (float) totalKopecks) * 360f;
            sweeps[i] = fullSweep * animationProgress;

            boolean isSelected = selectedCategoryId != null
                    && stat.getCategoryId() == selectedCategoryId;
            boolean isDimmed = selectedCategoryId != null && !isSelected;

            segmentPaint.setColor(parseColorSafe(stat.getCategoryColor()));
            segmentPaint.setAlpha(isDimmed ? 64 : 255);
            segmentPaint.setStrokeWidth(isSelected ? maxStroke : baseStroke);
            canvas.drawArc(arcRect, startAngle, sweeps[i], false, segmentPaint);
            startAngle += sweeps[i];
        }

        // Тонкие разделители поверх границ — только когда анимация завершена
        // и соседние сегменты достаточно велики, чтобы не «съесть» мелкие доли.
        if (animationProgress >= 0.999f && count > 1) {
            float angle = -90f;
            float inner = radius - maxStroke / 2f - density;
            float outer = radius + maxStroke / 2f + density;
            for (int i = 0; i < count; i++) {
                float previous = sweeps[(i - 1 + count) % count];
                if (sweeps[i] > 2f && previous > 2f) {
                    double radians = Math.toRadians(angle);
                    float cos = (float) Math.cos(radians);
                    float sin = (float) Math.sin(radians);
                    canvas.drawLine(cx + inner * cos, cy + inner * sin,
                            cx + outer * cos, cy + outer * sin, separatorPaint);
                }
                angle += sweeps[i];
            }
        }

        float innerRadius = radius - maxStroke / 2f;
        canvas.drawText(getContext().getString(R.string.chart_total),
                cx, cy - 6f * scaledDensity, labelPaint);

        String totalText = CurrencyUtils.format(totalKopecks);
        float maxWidth = innerRadius * 2f * 0.86f;
        float textSize = 20f * scaledDensity;
        valuePaint.setTextSize(textSize);
        while (valuePaint.measureText(totalText) > maxWidth && textSize > 11f * scaledDensity) {
            textSize -= scaledDensity;
            valuePaint.setTextSize(textSize);
        }
        canvas.drawText(totalText, cx, cy + 16f * scaledDensity, valuePaint);
    }

    /** Единая безопасная проверка цвета категории для всего UI. */
    public static int parseColorSafe(String hex) {
        try {
            return Color.parseColor(hex);
        } catch (Exception e) {
            return FALLBACK_COLOR;
        }
    }
}