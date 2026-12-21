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
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint val = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lbl = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    public AttendanceRingView(Context ctx) {
        super(ctx);
        float sw = UiKit.dp(ctx, 10);
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(sw);
        track.setColor(Color.parseColor("#252536"));

        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(sw);
        arc.setStrokeCap(Paint.Cap.ROUND);
        arc.setColor(UiKit.okFg(ctx));

        val.setTextAlign(Paint.Align.CENTER);
        val.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        val.setColor(UiKit.ink(ctx));
        val.setTextSize(UiKit.dp(ctx, 21));

        lbl.setTextAlign(Paint.Align.CENTER);
        lbl.setColor(UiKit.muted(ctx));
        lbl.setTextSize(UiKit.dp(ctx, 10));
    }

    public void setPercent(float p) {
        percent = Math.max(0f, Math.min(100f, p));
        if (percent >= 80f) arc.setColor(UiKit.okFg(getContext()));
        else if (percent >= 65f) arc.setColor(UiKit.brand(getContext()));
        else arc.setColor(UiKit.warnFg(getContext()));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float pad = UiKit.dp(getContext(), 9);
        float size = Math.min(getWidth(), getHeight()) - pad * 2f;
        float left = (getWidth() - size) / 2f;
        float top = (getHeight() - size) / 2f;
        oval.set(left, top, left + size, top + size);
        c.drawArc(oval, 0f, 360f, false, track);
        c.drawArc(oval, -90f, 360f * (percent / 100f), false, arc);
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        c.drawText(Math.round(percent) + "%", cx, cy + UiKit.dp(getContext(), 4), val);
        c.drawText("davomat", cx, cy + UiKit.dp(getContext(), 19), lbl);
    }
}