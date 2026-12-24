package com.crystal.guideline;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

public class GuidelineOverlayView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private java.util.List<BallDetector.Ball> detected = new java.util.ArrayList<>();\n    private float startX = 300;
    private float startY = 500;
    private float endX = 700;
    private float endY = 500;

    public GuidelineOverlayView(Context context) {
        super(context);
        setBackgroundColor(Color.TRANSPARENT);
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
        canvas.drawCircle(endX, endY, 12, paint);\n\n        BallDetector.Ball cue = null, target = null;\n        for (BallDetector.Ball ball : detected) {\n            paint.setStyle(Paint.Style.STROKE);\n            paint.setStrokeWidth(4);\n            paint.setColor(ball.cue ? Color.WHITE : Color.YELLOW);\n            canvas.drawCircle(ball.x, ball.y, Math.max(12, ball.radius), paint);\n            if (ball.cue) cue = ball;\n        }\n        if (cue != null) {\n            float best = Float.MAX_VALUE;\n            for (BallDetector.Ball ball : detected) if (!ball.cue) {\n                float dx=ball.x-cue.x, dy=ball.y-cue.y;\n                float d=dx*dx+dy*dy;\n                if (d<best) { best=d; target=ball; }\n            }\n            if (target != null) {\n                paint.setColor(Color.CYAN); paint.setStrokeWidth(5);\n                canvas.drawLine(cue.x,cue.y,target.x,target.y,paint);\n            }\n        }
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
