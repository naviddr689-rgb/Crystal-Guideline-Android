package com.crystal.guideline;

import android.app.Activity;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private static final int REQUEST_OVERLAY = 1001;
    private static final int REQUEST_CAPTURE = 1002;
    private MediaProjectionManager projectionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        projectionManager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        showScreen();
    }

    private void showScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(28, 28, 28, 28);

        TextView title = new TextView(this);
        title.setText("Crystal Guideline");
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView info = new TextView(this);
        info.setText("Next step: allow screen capture so the guide can analyze the visible table locally. Nothing is uploaded.");
        info.setTextSize(16);
        info.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        infoParams.setMargins(0, 20, 0, 24);
        root.addView(info, infoParams);

        Button start = new Button(this);
        start.setText("Enable screen analysis");
        start.setOnClickListener(v -> beginSetup());
        root.addView(start);

        Button stop = new Button(this);
        stop.setText("Stop screen analysis");
        stop.setOnClickListener(v -> {
            stopService(new Intent(this, ScreenCaptureService.class));
            stopService(new Intent(this, OverlayService.class));
        });
        root.addView(stop);
        setContentView(root);
    }

    private void beginSetup() {
        if (!Settings.canDrawOverlays(this)) {
            Intent permission = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(permission, REQUEST_OVERLAY);
            return;
        }
        requestScreenCapture();
    }

    private void requestScreenCapture() {
        startActivityForResult(projectionManager.createScreenCaptureIntent(), REQUEST_CAPTURE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_OVERLAY) {
            if (Settings.canDrawOverlays(this)) requestScreenCapture();
            return;
        }
        if (requestCode == REQUEST_CAPTURE) {
            if (resultCode == RESULT_OK && data != null) {
                Intent capture = new Intent(this, ScreenCaptureService.class);
                capture.putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode);
                capture.putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data);
                startForegroundService(capture);
                startService(new Intent(this, OverlayService.class));
                finish();
            }
        }
    }
}