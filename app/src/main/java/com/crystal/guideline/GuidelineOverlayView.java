package com.crystal.guideline;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

public class GuidelineOverlayView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private java.util.List<BallDetector.Ball> detected = new java.util.ArrayList<>();
    private float startX = 300;
    private float startY = 500;
    private float endX = 700;
    private float endY = 500;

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
        paint.setColor(Color.RED);
        paint.setStrokeWidth(5);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawLine(startX, startY, endX, endY, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(startX, startY, 12, paint);
        canvas.drawCircle(endX, endY, 12, paint);

        BallDetector.Ball cue = null;
        BallDetector.Ball target = null;
        for (BallDetector.Ball ball : detected) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4);
            paint.setColor(ball.cue ? Color.WHITE : Color.YELLOW);
            canvas.drawCircle(ball.x, ball.y, Math.max(12, ball.radius), paint);
            if (ball.cue) cue = ball;
        }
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
                paint.setColor(Color.CYAN);
                paint.setStrokeWidth(5);
                canvas.drawLine(cue.x, cue.y, target.x, target.y, paint);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_MOVE ||
                event.getAction() == MotionEvent.ACTION_DOWN) {
            endX = event.getX();
            endY = event.getY();
            invalidate();
            return true;
        }
        return true;
    }
}
