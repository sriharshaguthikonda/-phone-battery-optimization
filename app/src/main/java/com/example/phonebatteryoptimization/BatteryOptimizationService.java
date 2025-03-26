package com.example.phonebatteryoptimization;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

public class BatteryOptimizationService extends Service {
    private static final String TAG = "BatteryOptimization";
    private static final String CHANNEL_ID = "BatteryOptimizationServiceChannel";
    private static final int SERVICE_NOTIFICATION_ID = 100;
    private static final String ACTION_STOP_SERVICE = "com.example.phonebatteryoptimization.STOP_SERVICE";
    private static final String ACTION_SERVICE_STATE = "com.example.phonebatteryoptimization.SERVICE_STATE";

    private NotificationManager notificationManager;

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "BatteryOptimizationService created");
        createNotificationChannel();
        notificationManager = getSystemService(NotificationManager.class);
        broadcastServiceState(true);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "BatteryOptimizationService started");
        
        if (intent != null && ACTION_STOP_SERVICE.equals(intent.getAction())) {
            Log.d(TAG, "Received stop service request");
            stopSelf();
            return START_NOT_STICKY;
        }

        try {
            // Build the notification
            Notification notification = createNotification();
            
            // Start in the foreground
            startForeground(SERVICE_NOTIFICATION_ID, notification);
            
            return START_STICKY;
        } catch (Exception e) {
            Log.e(TAG, "Error starting service: " + e.getMessage());
            stopSelf();
            return START_NOT_STICKY;
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "BatteryOptimizationService destroyed");
        
        // Remove notification
        if (notificationManager != null) {
            notificationManager.cancel(SERVICE_NOTIFICATION_ID);
        }
        
        broadcastServiceState(false);
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel serviceChannel = new NotificationChannel(
                CHANNEL_ID,
                "Battery Optimization Service",
                NotificationManager.IMPORTANCE_LOW
            );
            serviceChannel.setDescription("Service running in background to optimize battery usage");
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(serviceChannel);
            }
        }
    }

    private Notification createNotification() {
        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent contentIntent = PendingIntent.getActivity(
            this,
            0,
            notificationIntent,
            PendingIntent.FLAG_IMMUTABLE
        );

        Intent stopIntent = new Intent(ACTION_STOP_SERVICE);
        PendingIntent stopPendingIntent = PendingIntent.getBroadcast(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE
        );

        return new NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Battery Optimization Running")
            .setContentText("Battery optimization is active")
            .setSmallIcon(R.drawable.ic_notification_icon)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_media_pause,
                "Stop Service",
                stopPendingIntent
            )
            .build();
    }

    private void broadcastServiceState(boolean isRunning) {
        Intent broadcastIntent = new Intent(ACTION_SERVICE_STATE);
        broadcastIntent.putExtra("isRunning", isRunning);
        sendBroadcast(broadcastIntent);
    }
}
