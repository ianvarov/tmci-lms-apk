package uz.tmci.lms;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

public class AttendanceRingView extends View {
    private int percent = 0;
    private boolean dark = false;
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    public AttendanceRingView(Context context) {
        super(context);
        trackPaint.setStyle(Paint.Style.STROKE);
        progPaint.setStyle(Paint.Style.STROKE);
        progPaint.setStrokeCap(Paint.Cap.ROUND);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        subPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setData(int percent, boolean dark) {
        this.percent = Math.max(0, Math.min(100, percent));
        this.dark = dark;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float size = Math.min(w, h);
        float stroke = size * 0.085f;
        float pad = stroke / 2f + 2f;
        oval.set(pad, pad, size - pad, size - pad);

        trackPaint.setStrokeWidth(stroke);
        trackPaint.setColor(dark ? Color.parseColor("#262A3E") : Color.parseColor("#E2E8F0"));
        canvas.drawArc(oval, 0, 360, false, trackPaint);

        progPaint.setStrokeWidth(stroke);
        int progColor = percent >= 80
                ? Color.parseColor("#16A34A")
                : (percent >= 60 ? Color.parseColor("#D97706") : Color.parseColor("#DC2626"));
        progPaint.setColor(progColor);
        canvas.drawArc(oval, -90, 360f * (percent / 100f), false, progPaint);

        float cx = size / 2f;
        float cy = size / 2f;
        textPaint.setTextSize(size * 0.22f);
        textPaint.setColor(dark ? Color.WHITE : Color.parseColor("#0F172A"));
        canvas.drawText(percent + "%", cx, cy + size * 0.03f, textPaint);

        subPaint.setTextSize(size * 0.11f);
        subPaint.setColor(dark ? Color.parseColor("#94A3B8") : Color.parseColor("#64748B"));
        canvas.drawText("umumiy", cx, cy + size * 0.16f, subPaint);
    }
}