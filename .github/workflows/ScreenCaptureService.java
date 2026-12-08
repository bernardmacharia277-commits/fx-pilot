package com.fxpilot.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Base64;
import android.util.DisplayMetrics;
import androidx.core.app.NotificationCompat;
import java.io.ByteArrayOutputStream;

public class ScreenCaptureService extends Service {
    static MediaProjection projection;
    static VirtualDisplay display;
    static ImageReader reader;
    static int W, H;
    static boolean active = false;
    static String last = null;

    @Override
    public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent in, int flags, int id) {
        if (in == null) { stopSelf(); return START_NOT_STICKY; }
        String ch = "fxpilot_capture";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(ch, "Screen coach", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(c);
        }
        Notification n = new NotificationCompat.Builder(this, ch)
            .setContentTitle("FX Pilot coach is watching your screen")
            .setContentText("Open the app to stop sharing")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true).build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(1, n);
        }
        MediaProjectionManager m = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        Intent data = in.getParcelableExtra("data");
        projection = m.getMediaProjection(in.getIntExtra("code", 0), data);
        projection.registerCallback(new MediaProjection.Callback() {
            @Override public void onStop() { release(); }
        }, new Handler(Looper.getMainLooper()));
        DisplayMetrics d = getResources().getDisplayMetrics();
        W = d.widthPixels / 2;
        H = d.heightPixels / 2;
        reader = ImageReader.newInstance(W, H, PixelFormat.RGBA_8888, 2);
        display = projection.createVirtualDisplay("fxpilot", W, H, d.densityDpi / 2,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, null);
        active = true;
        return START_NOT_STICKY;
    }

    static void release() {
        active = false;
        try { if (display != null) display.release(); } catch (Exception e) {}
        try { if (reader != null) reader.close(); } catch (Exception e) {}
        display = null; reader = null; projection = null; last = null;
    }

    static String grab() {
        if (!active || reader == null) return null;
        Image img = reader.acquireLatestImage();
        if (img == null) return last;
        try {
            Image.Plane p = img.getPlanes()[0];
            int w = p.getRowStride() / p.getPixelStride();
            Bitmap b = Bitmap.createBitmap(w, H, Bitmap.Config.ARGB_8888);
            b.copyPixelsFromBuffer(p.getBuffer());
            Bitmap c = Bitmap.createBitmap(b, 0, 0, W, H);
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            c.compress(Bitmap.CompressFormat.JPEG, 60, o);
            last = Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
            return last;
        } finally {
            img.close();
        }
    }

    @Override
    public void onDestroy() {
        try { if (projection != null) projection.stop(); } catch (Exception e) {}
        release();
        super.onDestroy();
    }
}
