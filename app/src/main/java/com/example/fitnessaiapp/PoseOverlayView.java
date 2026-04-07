package com.example.fitnessaiapp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import com.google.mlkit.vision.pose.PoseLandmark;

import java.util.ArrayList;
import java.util.List;

public class PoseOverlayView extends View {

    private final Paint pointPaint = new Paint();
    private final List<PoseLandmark> landmarks = new ArrayList<>();

    public PoseOverlayView(Context context) {
        super(context);
        init();
    }

    public PoseOverlayView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public PoseOverlayView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        pointPaint.setColor(Color.GREEN);
        pointPaint.setStyle(Paint.Style.FILL);
        pointPaint.setStrokeWidth(8f);
    }

    public void setLandmarks(List<PoseLandmark> newLandmarks) {
        landmarks.clear();
        if (newLandmarks != null) {
            landmarks.addAll(newLandmarks);
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        for (PoseLandmark landmark : landmarks) {
            float x = landmark.getPosition().x;
            float y = landmark.getPosition().y;
            canvas.drawCircle(x, y, 8f, pointPaint);
        }
    }
}
