package com.crystal.guideline;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

public class GuidelineOverlayView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private java.util.List<BallDetector.Ball> detected = new java.util.ArrayList<>();
    private String debugStatus = "Waiting for screen frames";

    public void setDebugStatus(String status) {
        debugStatus = status == null ? "No diagnostics" : status;
        invalidate();
    }

    public GuidelineOverlayView(Context context) {
        super(context);
        setBackgroundColor(Color.TRANSPARENT);
    }

    public void setDetectedBalls(java.util.List<BallDetector.Ball> balls) {
        detected = balls == null ? new java.util.ArrayList<>() : new java.util.ArrayList<>(balls);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(28);
        paint.setColor(Color.WHITE);
        canvas.drawText(debugStatus, 24, 48, paint);
        BallDetector.Ball cue = null;
        BallDetector.Ball target = null;

        for (BallDetector.Ball ball : detected) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4);
            paint.setColor(ball.cue ? Color.WHITE : Color.YELLOW);
            canvas.drawCircle(ball.x, ball.y, Math.max(10, ball.radius), paint);
            if (ball.cue) cue = ball;
        }

        // Draw a guide only when both the cue ball and a target are detected.
        if (cue != null) {
            float best = Float.MAX_VALUE;
            for (BallDetector.Ball ball : detected) {
                if (ball.cue) continue;
                float dx = ball.x - cue.x;
                float dy = ball.y - cue.y;
                float distanceSquared = dx * dx + dy * dy;
                if (distanceSquared < best) {
                    best = distanceSquared;
                    target = ball;
                }
            }
            if (target != null) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(Color.CYAN);
                paint.setStrokeWidth(5);
                canvas.drawLine(cue.x, cue.y, target.x, target.y, paint);
            }
        }
    }
}
