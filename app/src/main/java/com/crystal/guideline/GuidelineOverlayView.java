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

    private float mapX(float x, float scale, float offsetX) { return x * scale + offsetX; }
    private float mapY(float y, float scale, float offsetY) { return y * scale + offsetY; }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int frameW = BallDetector.getFrameWidth();
        int frameH = BallDetector.getFrameHeight();
        int left = BallDetector.getTableLeft();
        int top = BallDetector.getTableTop();
        int right = BallDetector.getTableRight();
        int bottom = BallDetector.getTableBottom();

        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(24);
        paint.setColor(Color.WHITE);
        canvas.drawText(debugStatus + " | table=" + (right-left) + "x" + (bottom-top)
                + " | overlay=" + getWidth() + "x" + getHeight(), 18, 42, paint);

        if (right <= left || bottom <= top || getWidth() <= 0 || getHeight() <= 0) return;

        // Fit the detected table rectangle into the central play area with one
        // uniform scale. This preserves circular balls even when MediaProjection
        // reports a portrait buffer for a landscape game.
        float scale = Math.min((getWidth() * 0.84f) / (right - left),
                (getHeight() * 0.84f) / (bottom - top));
        float offsetX = (getWidth() - (right - left) * scale) * 0.5f - left * scale;
        float offsetY = (getHeight() - (bottom - top) * scale) * 0.5f - top * scale;
        float radiusScale = scale;

        BallDetector.Ball cue = null;
        BallDetector.Ball target = null;
        for (BallDetector.Ball ball : detected) {
            if (ball.cue) cue = ball;
        }

        // Draw a clean circular marker on each detected ball.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3.2f);
        for (BallDetector.Ball ball : detected) {
            float x = mapX(ball.x, scale, offsetX);
            float y = mapY(ball.y, scale, offsetY);
            paint.setColor(ball.cue ? Color.WHITE : Color.YELLOW);
            canvas.drawCircle(x, y, Math.max(9f, ball.radius * radiusScale + 3f), paint);
        }

        if (cue != null) {
            float cueX = mapX(cue.x, scale, offsetX);
            float cueY = mapY(cue.y, scale, offsetY);
            float best = Float.MAX_VALUE;
            for (BallDetector.Ball ball : detected) {
                if (ball.cue) continue;
                float dx = ball.x - cue.x;
                float dy = ball.y - cue.y;
                float d2 = dx * dx + dy * dy;
                if (d2 < best) { best = d2; target = ball; }
            }

            if (target != null) {
                float tx = mapX(target.x, scale, offsetX);
                float ty = mapY(target.y, scale, offsetY);
                float dx = tx - cueX, dy = ty - cueY;
                float len = (float)Math.sqrt(dx * dx + dy * dy);
                if (len > 1f) {
                    float ux = dx / len, uy = dy / len;
                    float targetR = Math.max(9f, target.radius * radiusScale);
                    float cueR = Math.max(9f, cue.radius * radiusScale);

                    // Cue-ball path to the contact point on the object ball.
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(5f);
                    paint.setColor(Color.CYAN);
                    canvas.drawLine(cueX, cueY, tx - ux * targetR, ty - uy * targetR, paint);

                    // Approximate object-ball continuation in the same shot direction,
                    // ending at the first pocket that lies ahead and closest to the ray.
                    float[][] pockets = new float[][] {
                        {mapX(left,scale,offsetX), mapY(top,scale,offsetY)},
                        {mapX((left+right)*0.5f,scale,offsetX), mapY(top,scale,offsetY)},
                        {mapX(right,scale,offsetX), mapY(top,scale,offsetY)},
                        {mapX(left,scale,offsetX), mapY(bottom,scale,offsetY)},
                        {mapX((left+right)*0.5f,scale,offsetX), mapY(bottom,scale,offsetY)},
                        {mapX(right,scale,offsetX), mapY(bottom,scale,offsetY)}
                    };
                    float pocketX = Float.NaN, pocketY = Float.NaN;
                    float bestRay = Float.MAX_VALUE;
                    for (float[] pocket : pockets) {
                        float px = pocket[0] - tx, py = pocket[1] - ty;
                        float along = px * ux + py * uy;
                        if (along <= targetR) continue;
                        float perpendicular = Math.abs(px * uy - py * ux);
                        if (perpendicular < bestRay) {
                            bestRay = perpendicular;
                            pocketX = pocket[0]; pocketY = pocket[1];
                        }
                    }
                    if (!Float.isNaN(pocketX) && bestRay < Math.max(34f, targetR * 2.8f)) {
                        paint.setColor(Color.GREEN);
                        paint.setStrokeWidth(4f);
                        paint.setPathEffect(new android.graphics.DashPathEffect(new float[]{14f,10f},0));
                        canvas.drawLine(tx, ty, pocketX, pocketY, paint);
                        paint.setPathEffect(null);
                        paint.setStyle(Paint.Style.FILL);
                        canvas.drawCircle(pocketX, pocketY, 8f, paint);
                    }

                    paint.setStyle(Paint.Style.STROKE);
                    paint.setColor(Color.YELLOW);
                    paint.setStrokeWidth(4f);
                    canvas.drawCircle(tx, ty, targetR + 7f, paint);
                    paint.setColor(Color.WHITE);
                    canvas.drawCircle(cueX, cueY, cueR + 6f, paint);
                }
            }
        }
    }
}
