package com.crystal.guideline;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.WindowManager;

public class ScreenCaptureService extends Service {
    public static final String EXTRA_RESULT_CODE = "capture_result_code";
    public static final String EXTRA_RESULT_DATA = "capture_result_data";
    private static final String CHANNEL_ID = "crystal_screen_capture";
    private static final int NOTIFICATION_ID = 41;

    private MediaProjection projection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;
    private HandlerThread analysisThread;
    private Handler analysisHandler;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile int framesReceived = 0;
    private volatile boolean stopped = false;

    @Override public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            fail("ERROR: capture service received no intent");
            return START_NOT_STICKY;
        }

        startForeground(NOTIFICATION_ID, buildNotification("Starting screen capture…"));
        try {
            int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
            Intent resultData = getResultData(intent);
            if (resultCode != Activity.RESULT_OK || resultData == null) {
                fail("ERROR: screen-capture permission missing; grant it again");
                return START_NOT_STICKY;
            }

            MediaProjectionManager manager =
                    (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            projection = manager.getMediaProjection(resultCode, resultData);
            if (projection == null) {
                fail("ERROR: Android did not provide MediaProjection");
                return START_NOT_STICKY;
            }

            startCapture();
        } catch (SecurityException error) {
            fail("CAPTURE PERMISSION ERROR: " + error.getMessage());
        } catch (Throwable error) {
            fail("CAPTURE START ERROR: " + error.getClass().getSimpleName()
                    + " - " + error.getMessage());
        }
        return START_NOT_STICKY;
    }

    @SuppressWarnings("deprecation")
    private Intent getResultData(Intent intent) {
        if (Build.VERSION.SDK_INT >= 33) {
            return intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent.class);
        }
        return intent.getParcelableExtra(EXTRA_RESULT_DATA);
    }

    @SuppressWarnings("deprecation")
    private void startCapture() {
        WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        DisplayMetrics metrics = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(metrics);
        if (metrics.widthPixels <= 0 || metrics.heightPixels <= 0 || metrics.densityDpi <= 0) {
            fail("ERROR: invalid display size " + metrics.widthPixels + "x" + metrics.heightPixels);
            return;
        }

        analysisThread = new HandlerThread("CrystalFrameAnalysis");
        analysisThread.start();
        analysisHandler = new Handler(analysisThread.getLooper());

        imageReader = ImageReader.newInstance(
                metrics.widthPixels, metrics.heightPixels, PixelFormat.RGBA_8888, 3);

        imageReader.setOnImageAvailableListener(reader -> {
            Image image = null;
            try {
                image = reader.acquireLatestImage();
                if (image == null) return;

                int count = ++framesReceived;
                if (count == 1) {
                    NotificationManager nm =
                            (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                    nm.notify(NOTIFICATION_ID, buildNotification("Screen capture connected"));
                }

                // Report frame arrival before running image analysis, so a detector problem
                // cannot leave the overlay stuck on "Waiting for screen frames".
                OverlayService.updateDebugStatus("Frame received: " + count
                        + " (" + image.getWidth() + "x" + image.getHeight() + ")");

                java.util.List<BallDetector.Ball> balls = BallDetector.detect(image);
                OverlayService.updateDetectedBalls(balls);
                OverlayService.updateDebugStatus("Frames: " + count + " | "
                        + BallDetector.getDebugStatus());
            } catch (Throwable error) {
                OverlayService.updateDebugStatus("FRAME ERROR: "
                        + error.getClass().getSimpleName() + " - " + error.getMessage());
            } finally {
                if (image != null) image.close();
            }
        }, analysisHandler);

        // Register the projection callback before creating the virtual display.
        projection.registerCallback(new MediaProjection.Callback() {
            @Override public void onStop() {
                stopped = true;
                OverlayService.updateDebugStatus("Screen capture stopped by Android");
                stopSelf();
            }
        }, mainHandler);

        OverlayService.updateDebugStatus("Creating screen stream: "
                + metrics.widthPixels + "x" + metrics.heightPixels);

        virtualDisplay = projection.createVirtualDisplay(
                "CrystalGuidelineCapture",
                metrics.widthPixels,
                metrics.heightPixels,
                metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.getSurface(),
                null,
                analysisHandler);

        if (virtualDisplay == null) {
            fail("ERROR: Android could not create the virtual display");
            return;
        }

        OverlayService.updateDebugStatus("Screen stream created; waiting for first frame");
        mainHandler.postDelayed(() -> {
            if (!stopped && framesReceived == 0) {
                OverlayService.updateDebugStatus(
                        "NO FRAMES: Android created the screen stream but sent no images. "
                        + "Stop and grant screen capture again.");
            }
        }, 5000);
    }

    private void fail(String message) {
        OverlayService.updateDebugStatus(message);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NOTIFICATION_ID, buildNotification(message));
        stopSelf();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Crystal screen analysis", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(String message) {
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        return builder.setContentTitle("Crystal Guideline")
                .setContentText(message)
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setOngoing(true)
                .build();
    }

    @Override public void onDestroy() {
        stopped = true;
        mainHandler.removeCallbacksAndMessages(null);
        if (virtualDisplay != null) virtualDisplay.release();
        if (imageReader != null) {
            imageReader.setOnImageAvailableListener(null, null);
            imageReader.close();
        }
        if (projection != null) {
            try { projection.stop(); } catch (Throwable ignored) { }
        }
        if (analysisThread != null) analysisThread.quitSafely();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}