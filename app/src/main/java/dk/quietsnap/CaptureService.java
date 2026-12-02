package dk.quietsnap;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

@SuppressWarnings("deprecation")
public class CaptureService extends Service {
    private static final String CHANNEL = "quietsnap_capture";
    private static final String TAG = "QuietSnap";
    private static final int MAX_ATTEMPTS = 3;
    private HandlerThread thread;
    private Handler handler;
    private Camera camera;
    private SurfaceTexture dummyTexture;
    private PowerManager.WakeLock wakeLock;
    private volatile boolean finished = false;
    private int attempt = 0;
    private int previewFrameCount = 0;
    private boolean captureStarted = false;
    private boolean manualTest = false;
    private long lastPreviewLuma = -1;
    private Runnable timeoutTask;

    @Override public void onCreate() {
        super.onCreate();
        createChannel();
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        Notification n = builder.setContentTitle("QuietSnap aktiv")
                .setContentText("Tager planlagt billede")
                .setSmallIcon(android.R.drawable.ic_menu_camera).setOngoing(true).build();
        startForeground(7, n);
        thread = new HandlerThread("QuietSnapCamera");
        thread.start();
        handler = new Handler(thread.getLooper());
        PowerManager pm = (PowerManager)getSystemService(Context.POWER_SERVICE);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "QuietSnap:Capture");
        wakeLock.acquire(90000L);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) manualTest = intent.getBooleanExtra("manual_test", false);
        handler.post(() -> { if (!finished && attempt == 0) openAndCapture(); });
        return START_NOT_STICKY;
    }

    private void openAndCapture() {
        if (finished) return;
        attempt++;
        previewFrameCount = 0;
        captureStarted = false;
        lastPreviewLuma = -1;
        Log.i(TAG, "Capture attempt " + attempt + "/" + MAX_ATTEMPTS);
        try {
            int wantedFacing = Camera.CameraInfo.CAMERA_FACING_BACK;
            if (BuildConfig.CAMERA_SELECTABLE && getSharedPreferences("settings", MODE_PRIVATE).getInt("camera_facing", 0) == 1)
                wantedFacing = Camera.CameraInfo.CAMERA_FACING_FRONT;
            int chosen = -1;
            Camera.CameraInfo info = new Camera.CameraInfo();
            for (int i = 0; i < Camera.getNumberOfCameras(); i++) {
                Camera.getCameraInfo(i, info);
                if (info.facing == wantedFacing) { chosen = i; break; }
            }
            if (chosen < 0) throw new Exception("No matching camera found");
            camera = Camera.open(chosen);
            Camera.Parameters params = camera.getParameters();
            List<Camera.Size> sizes = params.getSupportedPictureSizes();
            if (sizes != null && !sizes.isEmpty()) {
                Camera.Size best = sizes.get(0); long bestPixels = 0;
                for (Camera.Size s : sizes) {
                    long px = (long)s.width * s.height;
                    if (px <= 12000000L && px > bestPixels) { best = s; bestPixels = px; }
                }
                params.setPictureSize(best.width, best.height);
            }
            if (contains(params.getSupportedWhiteBalance(), Camera.Parameters.WHITE_BALANCE_AUTO)) params.setWhiteBalance(Camera.Parameters.WHITE_BALANCE_AUTO);
            if (contains(params.getSupportedSceneModes(), Camera.Parameters.SCENE_MODE_AUTO)) params.setSceneMode(Camera.Parameters.SCENE_MODE_AUTO);
            if (contains(params.getSupportedFlashModes(), Camera.Parameters.FLASH_MODE_OFF)) params.setFlashMode(Camera.Parameters.FLASH_MODE_OFF);
            List<String> focus = params.getSupportedFocusModes();
            if (focus != null) {
                if (focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) params.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
                else if (focus.contains(Camera.Parameters.FOCUS_MODE_AUTO)) params.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);
            }
            camera.setParameters(params);
            dummyTexture = new SurfaceTexture(10);
            camera.setPreviewTexture(dummyTexture);
            camera.setPreviewCallback((data, cam) -> {
                if (data == null || data.length < 16) return;
                previewFrameCount++;
                long sum = 0; int yLength = Math.max(1, data.length * 2 / 3);
                int samples = Math.min(256, yLength);
                int step = Math.max(1, yLength / samples); int count = 0;
                for (int i = 0; i < data.length && count < samples; i += step) { sum += data[i] & 0xff; count++; }
                lastPreviewLuma = count == 0 ? -1 : sum / count;
            });
            camera.startPreview();
            timeoutTask = () -> retryOrFinish("Timed out waiting for camera callback");
            handler.postDelayed(timeoutTask, 25000L);
            waitForPreviewAndFocus(0);
        } catch (Exception e) { Log.e(TAG, "Camera open/setup failed", e); retryOrFinish(e.toString()); }
    }

    private void waitForPreviewAndFocus(int waitedMs) {
        if (finished || camera == null || captureStarted) return;
        if (previewFrameCount >= 8) {
            Log.i(TAG, "Preview ready: frames=" + previewFrameCount + " sampledLuma=" + lastPreviewLuma);
            try { camera.autoFocus((success, cam) -> handler.post(() -> { if (!finished && camera != null && !captureStarted) takeStillPicture(); })); }
            catch (Exception e) { Log.w(TAG, "Autofocus unavailable; using warmed preview", e); takeStillPicture(); }
            return;
        }
        if (waitedMs >= 12000) { retryOrFinish("Camera did not deliver enough preview frames; count=" + previewFrameCount); return; }
        handler.postDelayed(() -> waitForPreviewAndFocus(waitedMs + 250), 250);
    }

    private void takeStillPicture() {
        if (finished || camera == null || captureStarted) return;
        captureStarted = true;
        if (timeoutTask != null) handler.removeCallbacks(timeoutTask);
        try {
            camera.setPreviewCallback(null);
            camera.takePicture(null, null, (data, cam) -> handler.post(() -> {
                if (finished) return;
                try {
                    if (isInvalidOrNearlyBlack(data)) {
                        Log.e(TAG, "JPEG rejected: empty, corrupt or nearly black; bytes=" + (data == null ? 0 : data.length));
                        retryOrFinish("JPEG was invalid or nearly black");
                    } else {
                        saveJpeg(data);
                        Log.i(TAG, "Capture succeeded on attempt " + attempt + (manualTest ? " (manual test)" : ""));
                        finishCapture();
                    }
                } catch (Exception e) { Log.e(TAG, "JPEG processing failed", e); retryOrFinish(e.toString()); }
            }));
        } catch (Exception e) { Log.e(TAG, "takePicture failed", e); retryOrFinish(e.toString()); }
    }

    private boolean contains(List<String> values, String value) { return values != null && values.contains(value); }

    // Detects only an almost uniformly black frame. Dark night scenes are not rejected merely for being dim.
    private boolean isInvalidOrNearlyBlack(byte[] jpeg) {
        if (jpeg == null || jpeg.length < 1000) return true;
        BitmapFactory.Options opts = new BitmapFactory.Options(); opts.inSampleSize = 16; opts.inPreferredConfig = Bitmap.Config.RGB_565;
        Bitmap b = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, opts);
        if (b == null) return true;
        try {
            int w = b.getWidth(), h = b.getHeight(); if (w < 2 || h < 2) return true;
            int total = Math.min(1600, w * h), step = Math.max(1, (w * h) / total);
            int dark = 0, count = 0; long lumSum = 0;
            for (int i = 0; i < w * h && count < total; i += step) {
                int c = b.getPixel(i % w, i / w);
                int lum = (((c >> 16) & 255) * 299 + ((c >> 8) & 255) * 587 + (c & 255) * 114) / 1000;
                lumSum += lum; if (lum <= 5) dark++; count++;
            }
            double mean = count == 0 ? 0 : (double)lumSum / count;
            double darkRatio = count == 0 ? 1 : (double)dark / count;
            Log.i(TAG, "JPEG brightness mean=" + mean + " nearBlackRatio=" + darkRatio + " previewLuma=" + lastPreviewLuma);
            return count == 0 || (mean < 3.0 && darkRatio > 0.97);
        } finally { b.recycle(); }
    }

    private void saveJpeg(byte[] bytes) throws Exception {
        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "QuietSnap");
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("Could not create DCIM/QuietSnap");
        String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(new Date());
        File out = new File(dir, "QuietSnap_" + stamp + ".jpg");
        try (FileOutputStream fos = new FileOutputStream(out)) { fos.write(bytes); fos.flush(); fos.getFD().sync(); }
        sendBroadcast(new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, android.net.Uri.fromFile(out)));
        Log.i(TAG, "Saved JPEG: " + out.getAbsolutePath() + " bytes=" + bytes.length);
    }

    private void retryOrFinish(String reason) {
        if (finished) return;
        Log.w(TAG, "Capture attempt failed: " + reason);
        releaseCamera();
        if (timeoutTask != null) handler.removeCallbacks(timeoutTask);
        if (attempt < MAX_ATTEMPTS) handler.postDelayed(this::openAndCapture, 2500L);
        else { Log.e(TAG, "All capture attempts failed; no image saved"); finishCapture(); }
    }

    private void releaseCamera() {
        try { if (camera != null) { try { camera.setPreviewCallback(null); } catch (Exception ignored) {} try { camera.stopPreview(); } catch (Exception ignored) {} camera.release(); camera = null; } } catch (Exception e) { Log.w(TAG, "Camera release issue", e); }
        try { if (dummyTexture != null) { dummyTexture.release(); dummyTexture = null; } } catch (Exception ignored) {}
    }

    private void finishCapture() {
        if (finished) return;
        finished = true;
        if (handler != null) handler.post(() -> {
            if (timeoutTask != null) handler.removeCallbacks(timeoutTask);
            releaseCamera();
            try { if (wakeLock != null && wakeLock.isHeld()) wakeLock.release(); } catch (Exception ignored) {}
            stopForeground(true); stopSelf();
        });
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(CHANNEL, "QuietSnap kamera", NotificationManager.IMPORTANCE_LOW);
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);
        }
    }
    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public void onDestroy() {
        releaseCamera();
        try { if (wakeLock != null && wakeLock.isHeld()) wakeLock.release(); } catch (Exception ignored) {}
        try { if (thread != null) thread.quitSafely(); } catch (Exception ignored) {}
        super.onDestroy();
    }
}
