package uz.tmci.lms;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

public class AttendanceRingView extends View {
    private float percent = 0f;
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    public AttendanceRingView(Context ctx) {
        super(ctx);
        float stroke = UiKit.dp(ctx, 10);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(stroke);
        trackPaint.setColor(UiKit.isDark(ctx) ? Color.parseColor("#2A2A38") : Color.parseColor("#ECEEF3"));

        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeWidth(stroke);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);
        arcPaint.setColor(UiKit.brand(ctx));

        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        valuePaint.setColor(UiKit.ink(ctx));
        valuePaint.setTextSize(UiKit.dp(ctx, 20));

        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setColor(UiKit.muted(ctx));
        labelPaint.setTextSize(UiKit.dp(ctx, 10));
    }

    public void setPercent(float value) {
        percent = Math.max(0f, Math.min(100f, value));
        if (percent >= 80f) arcPaint.setColor(UiKit.okFg(getContext()));
        else if (percent >= 65f) arcPaint.setColor(UiKit.brand(getContext()));
        else arcPaint.setColor(UiKit.errFg(getContext()));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float pad = UiKit.dp(getContext(), 9);
        float size = Math.min(getWidth(), getHeight()) - pad * 2f;
        float left = (getWidth() - size) / 2f;
        float top = (getHeight() - size) / 2f;
        oval.set(left, top, left + size, top + size);

        canvas.drawArc(oval, 0f, 360f, false, trackPaint);
        canvas.drawArc(oval, -90f, 360f * (percent / 100f), false, arcPaint);

        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        canvas.drawText(Math.round(percent) + "%", cx, cy + UiKit.dp(getContext(), 4), valuePaint);
        canvas.drawText("umumiy", cx, cy + UiKit.dp(getContext(), 19), labelPaint);
    }
}