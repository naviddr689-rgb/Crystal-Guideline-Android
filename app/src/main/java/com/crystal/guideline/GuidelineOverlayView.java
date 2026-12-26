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
        paint.setTextSize(24);
        paint.setColor(Color.WHITE);
        int frameW = BallDetector.getFrameWidth();
        int frameH = BallDetector.getFrameHeight();
        String mapping = " | overlay=" + getWidth() + "x" + getHeight()
                + " map=" + frameW + "x" + frameH;
        canvas.drawText(debugStatus + mapping, 18, 42, paint);

        // Detector coordinates are in captured-image pixels. Map them to the
        // actual overlay view size instead of assuming both coordinate spaces match.
        int save = canvas.save();
        if (frameW > 0 && frameH > 0 && getWidth() > 0 && getHeight() > 0) {
            canvas.scale(getWidth() / (float) frameW, getHeight() / (float) frameH);
        }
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
                paint.setColor(Color.YELLOW);
                paint.setStrokeWidth(4);
                canvas.drawCircle(target.x, target.y, Math.max(16, target.radius + 9), paint);
            }
        }
        canvas.restoreToCount(save);
    }
}
