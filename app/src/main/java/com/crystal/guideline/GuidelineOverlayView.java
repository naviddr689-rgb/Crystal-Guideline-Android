package com.crystal.guideline;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

public class GuidelineOverlayView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float startX = 300;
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
        canvas.drawCircle(endX, endY, 12, paint);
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
