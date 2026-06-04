package com.chino.cnmeowscanner;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class DetectionOverlayView extends View {
    private final Paint boxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textBackgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect textBounds = new Rect();
    private final List<Detection> detections = new ArrayList<>();

    public DetectionOverlayView(Context context) {
        super(context);
        init();
    }

    public DetectionOverlayView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DetectionOverlayView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        boxPaint.setStyle(Paint.Style.STROKE);
        boxPaint.setStrokeWidth(5f);
        boxPaint.setColor(Color.rgb(0, 230, 118));

        textPaint.setStyle(Paint.Style.FILL);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(36f);
        textPaint.setFakeBoldText(true);

        textBackgroundPaint.setStyle(Paint.Style.FILL);
        textBackgroundPaint.setColor(Color.argb(204, 0, 0, 0));
    }

    public void setDetections(List<Detection> newDetections) {
        synchronized (detections) {
            detections.clear();
            detections.addAll(newDetections);
        }
        postInvalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        List<Detection> snapshot;
        synchronized (detections) {
            snapshot = new ArrayList<>(detections);
        }

        for (Detection detection : snapshot) {
            RectF box = detection.getBox();
            canvas.drawRect(box, boxPaint);

            String text = String.format(Locale.CHINA, "%s %.0f%%", detection.getLabel(),
                    detection.getConfidence() * 100f);
            textPaint.getTextBounds(text, 0, text.length(), textBounds);

            float textX = box.left;
            float textY = Math.max(42f, box.top - 10f);
            RectF background = new RectF(
                    textX,
                    textY - textBounds.height() - 14f,
                    textX + textBounds.width() + 18f,
                    textY + 10f);
            canvas.drawRoundRect(background, 8f, 8f, textBackgroundPaint);
            canvas.drawText(text, textX + 9f, textY - 4f, textPaint);
        }
    }
}
