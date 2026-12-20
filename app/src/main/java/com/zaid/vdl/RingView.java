package com.zaid.vdl;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/** حلقة تقدم دائرية مع النسبة في المنتصف. */
public class RingView extends View {

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private int percent;
    private int state = DownloadItem.RUNNING;

    public RingView(Context c) { super(c); init(); }
    public RingView(Context c, AttributeSet a) { super(c, a); init(); }
    public RingView(Context c, AttributeSet a, int s) { super(c, a, s); init(); }

    private void init() {
        float d = getResources().getDisplayMetrics().density;
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(4.5f * d);
        track.setStrokeCap(Paint.Cap.ROUND);
        track.setColor(getContext().getColor(R.color.ring_track));
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(4.5f * d);
        arc.setStrokeCap(Paint.Cap.ROUND);
        arc.setColor(getContext().getColor(R.color.accent));
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(12.5f * d);
        text.setFakeBoldText(true);
        text.setColor(getContext().getColor(R.color.text));
    }

    public void setPercent(int p) {
        percent = Math.max(0, Math.min(100, p));
        invalidate();
    }

    public void setState(int s) {
        state = s;
        if (s == DownloadItem.DONE) arc.setColor(getContext().getColor(R.color.success));
        else if (s == DownloadItem.FAILED) arc.setColor(getContext().getColor(R.color.error));
        else if (s == DownloadItem.PAUSED || s == DownloadItem.WAITING_WIFI) arc.setColor(getContext().getColor(R.color.warn));
        else arc.setColor(getContext().getColor(R.color.accent));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float d = getResources().getDisplayMetrics().density;
        float pad = 5f * d;
        float size = Math.min(getWidth(), getHeight()) - pad * 2;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        box.set(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2);
        c.drawArc(box, 0, 360, false, track);
        if (percent > 0) {
            c.drawArc(box, -90, 360f * percent / 100f, false, arc);
        }
        String label = state == DownloadItem.DONE ? "✓" : (percent + "%");
        float ty = cy - (text.descent() + text.ascent()) / 2f;
        c.drawText(label, cx, ty, text);
    }
}
