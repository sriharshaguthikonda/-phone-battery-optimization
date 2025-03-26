package com.example.phonebatteryoptimization;

import android.Manifest;
import android.app.Dialog;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresPermission;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.switchmaterial.SwitchMaterial;

import java.io.IOException;
import java.util.Set;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "BatteryOptimization";
    private static final String DELAY_NOTIFICATION_CHANNEL_ID = "BatteryOptimizationDelayChannel";
    private static final int BLUETOOTH_NOTIFICATION_ID = 1;
    private static final int WIFI_NOTIFICATION_ID = 2;
    private static final int HOTSPOT_NOTIFICATION_ID = 3;
    private static final int NOTIFICATION_PERMISSION_REQUEST_CODE = 2001;
    private static final int BLUETOOTH_PERMISSIONS_REQUEST_CODE = 1001;
    private static final int REQUEST_BLUETOOTH_PERMISSION = 1001;

    private BluetoothAdapter bluetoothAdapter;
    private BluetoothManager bluetoothManager;
    private SwitchMaterial bluetoothSwitch, wifiSwitch, hotspotSwitch;
    private TextView delayValueTextView;
    private SeekBar delaySeekBar;
    private WifiManager wifiManager;
    private Handler handler;
    private Runnable wifiCheckRunnable, hotspotCheckRunnable;
    private int delaySeconds = 5; // Default 5 seconds
    private Button manualBluetoothDisableButton;
    private PowerManager powerManager;
    private PowerManager.WakeLock wakeLock;
    private MediaPlayer alertMediaPlayer;
    private Handler bluetoothTimerHandler;
    private Runnable bluetoothTimerRunnable;
    private Button testAlertButton;
    private boolean isServiceRunning = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Start the service if not already running
        if (!isServiceRunning()) {
            startBatteryOptimizationService();
        }

        // Create notification channel
        createNotificationChannel();

        // Initialize PowerManager and create wake lock
        powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        
        // Initialize MediaPlayer for alert sound
        initializeAlertSound();
        
        initializeBluetooth();
        initializeWifi();
        initializeViews();
        setupDelaySeekBar();
        setupListeners();
        
        // Initialize test alert button
        initializeTestAlertButton();
    }

    private boolean isServiceRunning() {
        ActivityManager manager = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        for (ActivityManager.RunningServiceInfo service : manager.getRunningServices(Integer.MAX_VALUE)) {
            if (BatteryOptimizationService.class.getName().equals(service.service.getClassName())) {
                return true;
            }
        }
        return false;
    }

    private void startBatteryOptimizationService() {
        Intent serviceIntent = new Intent(this, BatteryOptimizationService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent);
        } else {
            startService(serviceIntent);
        }
        isServiceRunning = true;
    }

    private void initializeAlertSound() {
        Log.d(TAG, "Initializing alert sound");
        try {
            // Initialize MediaPlayer for alert sound
            Uri alertSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            alertMediaPlayer = new MediaPlayer();
            alertMediaPlayer.setDataSource(this, alertSoundUri);
            alertMediaPlayer.setAudioAttributes(
                new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build()
            );
            alertMediaPlayer.setVolume(1.0f, 1.0f); // Set maximum volume
            alertMediaPlayer.prepare();
            Log.d(TAG, "Alert sound initialized successfully");
        } catch (IOException e) {
            Log.e(TAG, "Error initializing alert sound: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void initializeBluetooth() {
        bluetoothManager = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
        bluetoothAdapter = bluetoothManager.getAdapter();
        if (bluetoothAdapter == null) {
            Toast.makeText(this, "Bluetooth is not supported on this device", Toast.LENGTH_LONG).show();
            bluetoothSwitch.setEnabled(false);
        }
    }

    private void disableBluetooth() {
        try {
            // Attempt Vivo-specific method
            Intent intent = new Intent("android.bluetooth.adapter.action.REQUEST_DISABLE");
            startActivity(intent);
            // stestAlertSystem();
        } catch (Exception e) {
            // Fallback to system settings
            try {
                Intent intent = new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS);
                startActivity(intent);
                Toast.makeText(this, "Please manually disable Bluetooth", Toast.LENGTH_LONG).show();
            } catch (Exception settingsException) {
                Toast.makeText(this, "Unable to open Bluetooth settings", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        
        // Handle Bluetooth permission
        if (requestCode == REQUEST_BLUETOOTH_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permission granted, try to disable Bluetooth again
                disableBluetooth();
            } else {
                Toast.makeText(this, "Bluetooth permission denied", Toast.LENGTH_SHORT).show();
            }
            return;
        }

        // Handle other permissions (if any)
        if (requestCode == BLUETOOTH_PERMISSIONS_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d(TAG, "Bluetooth permissions granted");
            } else {
                Log.e(TAG, "Bluetooth permissions denied");
                Toast.makeText(this, "Bluetooth permissions required", Toast.LENGTH_SHORT).show();
            }
        }

        // Handle notification permission
        if (requestCode == NOTIFICATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d(TAG, "Notification permission granted");
            } else {
                Log.e(TAG, "Notification permission denied");
                Toast.makeText(this, "Notification permission required for delay warnings", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void showBluetoothDisableDialog() {
        Log.d(TAG, "Showing Bluetooth disable dialog");
        
        // Acquire wake lock to keep screen on
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
        wakeLock = powerManager.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK | 
            PowerManager.ACQUIRE_CAUSES_WAKEUP | 
            PowerManager.ON_AFTER_RELEASE, 
            "PhoneBatteryOptimization:BluetoothDisableDialog"
        );
        wakeLock.acquire(10*60*1000L); // Wake lock for 10 minutes
        Log.d(TAG, "Wake lock acquired");

        // Play alert sound
        if (alertMediaPlayer != null) {
            try {
                alertMediaPlayer.start();
                Log.d(TAG, "Alert sound started");
            } catch (Exception e) {
                Log.e(TAG, "Error playing alert sound: " + e.getMessage());
                e.printStackTrace();
            }
        }

        // Create and show dialog
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.bluetooth_disable_dialog);
        
        // Make dialog appear on top and wake up screen
        Window window = dialog.getWindow();
        if (window != null) {
            window.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON |
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON |
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            );
            window.setGravity(Gravity.CENTER);
            Log.d(TAG, "Dialog window configured");
        }

        // Add buttons to dialog
        Button disableButton = dialog.findViewById(R.id.disable_bluetooth_button);
        Button cancelButton = dialog.findViewById(R.id.cancel_bluetooth_disable_button);

        if (disableButton != null && cancelButton != null) {
            disableButton.setOnClickListener(v -> {
                Log.d(TAG, "Disable Bluetooth button clicked");
                disableBluetooth();
                dialog.dismiss();
                if (wakeLock != null && wakeLock.isHeld()) {
                    wakeLock.release();
                }
            });

            cancelButton.setOnClickListener(v -> {
                Log.d(TAG, "Cancel button clicked");
                dialog.dismiss();
                if (wakeLock != null && wakeLock.isHeld()) {
                    wakeLock.release();
                }
            });
        } else {
            Log.e(TAG, "Dialog buttons not found");
        }

        dialog.show();
        Log.d(TAG, "Dialog shown");
    }

    private void startBluetoothTimer() {
        // Cancel any existing timer
        if (bluetoothTimerHandler != null && bluetoothTimerRunnable != null) {
            bluetoothTimerHandler.removeCallbacks(bluetoothTimerRunnable);
        }

        bluetoothTimerHandler = new Handler(Looper.getMainLooper());
        bluetoothTimerRunnable = new Runnable() {
            @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
            @Override
            public void run() {
                // Show delay notification
                showDelayNotification("Bluetooth");
                disableBluetooth();
                playNotificationSound();



                // Check if Bluetooth is currently enabled
                BluetoothAdapter bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
                if (bluetoothAdapter != null && bluetoothAdapter.isEnabled()) {
                    Log.d(TAG, "Bluetooth timer check: Bluetooth is enabled");
                    
                    // Get connected devices
                    Set<BluetoothDevice> connectedDevices = bluetoothAdapter.getBondedDevices();

                    // If no connected devices, show disable dialog
                    if (connectedDevices == null || connectedDevices.isEmpty()) {
                        Log.d(TAG, "No active Bluetooth connections, showing disable dialog");
                        runOnUiThread(() -> {
                            showBluetoothDisableDialog();
                        });
                    }
                }
            }
        };

        // Convert seconds to milliseconds for Handler.postDelayed
        long delayMillis = delaySeconds * 1000L;
        bluetoothTimerHandler.postDelayed(bluetoothTimerRunnable, delayMillis);
    }

    private void stopBluetoothTimer() {
        if (bluetoothTimerHandler != null && bluetoothTimerRunnable != null) {
            bluetoothTimerHandler.removeCallbacks(bluetoothTimerRunnable);
        }
    }

    private boolean checkBluetoothPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                    this,
                    new String[]{Manifest.permission.BLUETOOTH_CONNECT},
                    BLUETOOTH_PERMISSIONS_REQUEST_CODE
                );
                return false;
            }
        }
        return true;
    }

    private void setupListeners() {

        // Add manual Bluetooth disable button listener
        manualBluetoothDisableButton.setOnClickListener(v -> disableBluetooth());


        bluetoothSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                if (checkBluetoothPermissions()) {
                    registerBluetoothReceiver();
                    startBluetoothTimer(); // Start the timer when switch is enabled
                } else {
                    bluetoothSwitch.setChecked(false);
                }
            } else {
                unregisterBluetoothReceiver();
                stopBluetoothTimer(); // Stop the timer when switch is disabled
            }
        });


        wifiSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                startWifiCheck();
            } else {
                stopWifiCheck();
            }
        });

        hotspotSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                startHotspotCheck();
            } else {
                stopHotspotCheck();
            }
        });

        if (delaySeekBar != null) {
            delaySeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    delaySeconds = progress;
                    updateDelayValueTextView();
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {}

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }
    }

    private void initializeWifi() {
        wifiManager = (WifiManager) getSystemService(Context.WIFI_SERVICE);
        if (wifiManager == null) {
            Toast.makeText(this, "WiFi is not supported on this device", Toast.LENGTH_LONG).show();
            return;
        }
        handler = new Handler(Looper.getMainLooper());
    }

    private void initializeViews() {
        bluetoothSwitch = findViewById(R.id.bluetoothSwitch);
        wifiSwitch = findViewById(R.id.wifiSwitch);
        hotspotSwitch = findViewById(R.id.hotspotSwitch);
        delayValueTextView = findViewById(R.id.delayValueTextView);
        delaySeekBar = findViewById(R.id.delaySeekBar);
        manualBluetoothDisableButton = findViewById(R.id.manualBluetoothDisableButton);
        testAlertButton = findViewById(R.id.testAlertButton);
        
        // Initialize new UI components
        SwitchMaterial wakeScreenSwitch = findViewById(R.id.wakeScreenSwitch);
        SwitchMaterial alertSoundSwitch = findViewById(R.id.alertSoundSwitch);
        SeekBar soundVolumeSeekBar = findViewById(R.id.soundVolumeSeekBar);

        // Set up delay seek bar listener
        if (delaySeekBar != null) {
            delaySeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    delaySeconds = progress;
                    updateDelayValueTextView();
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {}

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }
    }

    private void setupDelaySeekBar() {
        // Set initial progress
        if (delaySeekBar != null) {
            delaySeekBar.setProgress(delaySeconds);
        }
        updateDelayValueTextView();
    }

    private void updateDelayValueTextView() {
        if (delayValueTextView != null) {
            String timeStr;
            if (delaySeconds < 60) {
                timeStr = delaySeconds + " seconds";
            } else {
                int minutes = delaySeconds / 60;
                int remainingSeconds = delaySeconds % 60;
                if (remainingSeconds == 0) {
                    timeStr = minutes + " minutes";
                } else {
                    timeStr = minutes + " minutes " + remainingSeconds + " seconds";
                }
            }
            delayValueTextView.setText(timeStr);
        }
    }

    private void registerBluetoothReceiver() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        registerReceiver(bluetoothReceiver, filter);
    }

    private void unregisterBluetoothReceiver() {
        try {
            unregisterReceiver(bluetoothReceiver);
        } catch (IllegalArgumentException e) {
            // Receiver was not registered
        }
    }

    private final BroadcastReceiver bluetoothReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)) {
                // Check permissions and disable Bluetooth
                boolean canDisableBluetooth = false;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    // For Android 12 and above
                    canDisableBluetooth = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT)
                            == PackageManager.PERMISSION_GRANTED;
                } else {
                    // For older Android versions
                    canDisableBluetooth = ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADMIN)
                            == PackageManager.PERMISSION_GRANTED;
                }

                if (canDisableBluetooth) {
                    Toast.makeText(context, "Headset disconnected. Turning off Bluetooth...", Toast.LENGTH_SHORT).show();
                    bluetoothAdapter.disable();
                    bluetoothSwitch.setChecked(false);
                } else {
                    Toast.makeText(context, "Cannot disable Bluetooth: Permission denied", Toast.LENGTH_SHORT).show();
                }
            }
        }
    };

    private void startWifiCheck() {
        wifiCheckRunnable = () -> {
            // Show delay notification
            showDelayNotification("WiFi");

            if (!wifiManager.isWifiEnabled()) {
                return;
            }

            int connectedDevices = wifiManager.getConnectionInfo().getIpAddress();
            if (connectedDevices == 0) {
                Toast.makeText(MainActivity.this, "No devices connected. Turning off Wi-Fi...", Toast.LENGTH_SHORT).show();
                wifiManager.setWifiEnabled(false);
            }
        };

        handler.postDelayed(wifiCheckRunnable, delaySeconds * 1000);
    }

    private void stopWifiCheck() {
        if (wifiCheckRunnable != null) {
            handler.removeCallbacks(wifiCheckRunnable);
        }
    }

    private void startHotspotCheck() {
        hotspotCheckRunnable = () -> {
            // TODO: Implement hotspot check
            // This would require additional permissions and API calls
        };

        handler.postDelayed(hotspotCheckRunnable, delaySeconds * 1000);
    }

    private void stopHotspotCheck() {
        if (hotspotCheckRunnable != null) {
            handler.removeCallbacks(hotspotCheckRunnable);
        }
    }

    private void initializeTestAlertButton() {
        testAlertButton = findViewById(R.id.testAlertButton);
        testAlertButton.setOnClickListener(v -> {
            Log.d(TAG, "Test Alert Button Clicked");
            testAlertSystem();
        });
    }

    private void testAlertSystem() {
        Log.d(TAG, "Starting test alert system");
        
        // Acquire wake lock to keep screen on
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
        wakeLock = powerManager.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK | 
            PowerManager.ACQUIRE_CAUSES_WAKEUP | 
            PowerManager.ON_AFTER_RELEASE, 
            "PhoneBatteryOptimization:TestAlertDialog"
        );
        wakeLock.acquire(10*60*1000L); // Wake lock for 10 minutes
        Log.d(TAG, "Test Wake lock acquired");

        // Play alert sound
        if (alertMediaPlayer != null) {
            try {
                alertMediaPlayer.start();
                Log.d(TAG, "Test alert sound started");
            } catch (Exception e) {
                Log.e(TAG, "Error playing test alert sound: " + e.getMessage());
                e.printStackTrace();
            }
        }

        // Create and show test dialog
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.bluetooth_disable_dialog);
        
        // Configure dialog window
        Window window = dialog.getWindow();
        if (window != null) {
            window.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON |
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON |
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            );
            window.setGravity(Gravity.CENTER);
            Log.d(TAG, "Test dialog window configured");
        }

        // Customize test dialog
        TextView titleTextView = dialog.findViewById(R.id.dialog_title);
        if (titleTextView != null) {
            titleTextView.setText("Test Alert System");
        }

        TextView messageTextView = dialog.findViewById(R.id.dialog_message);
        if (messageTextView != null) {
            messageTextView.setText("This is a test of the battery optimization alert system.");
        }

        // Add buttons to dialog
        Button disableButton = dialog.findViewById(R.id.disable_bluetooth_button);
        Button cancelButton = dialog.findViewById(R.id.cancel_bluetooth_disable_button);

        if (disableButton != null) {
            disableButton.setText("Dismiss");
        }

        if (disableButton != null && cancelButton != null) {
            disableButton.setOnClickListener(v -> {
                Log.d(TAG, "Test Dismiss button clicked");
                dialog.dismiss();
                if (wakeLock != null && wakeLock.isHeld()) {
                    wakeLock.release();
                }
            });

            cancelButton.setOnClickListener(v -> {
                Log.d(TAG, "Test Cancel button clicked");
                dialog.dismiss();
                if (wakeLock != null && wakeLock.isHeld()) {
                    wakeLock.release();
                }
            });
        } else {
            Log.e(TAG, "Test dialog buttons not found");
        }

        dialog.show();
        Log.d(TAG, "Test dialog shown");
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence name = "Battery Optimization Delay Notifications";
            String description = "Notifications about upcoming device disable actions";
            int importance = NotificationManager.IMPORTANCE_DEFAULT;
            NotificationChannel channel = new NotificationChannel(DELAY_NOTIFICATION_CHANNEL_ID, name, importance);
            channel.setDescription(description);
            
            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            notificationManager.createNotificationChannel(channel);
        }
    }

    private void playNotificationSound() {
        try {
            Uri notification = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            MediaPlayer mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(this, notification);
            mediaPlayer.setAudioAttributes(
                new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .build()
            );
            mediaPlayer.setVolume(1.0f, 1.0f); // Set maximum volume
            mediaPlayer.prepare();
            mediaPlayer.start();
            
            // Set up a handler to stop the sound after it plays
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try {
                    mediaPlayer.stop();
                    mediaPlayer.release();
                } catch (Exception e) {
                    Log.e(TAG, "Error stopping notification sound: " + e.getMessage());
                }
            }, 2000); // Stop after 2 seconds
        } catch (Exception e) {
            Log.e(TAG, "Error playing notification sound: " + e.getMessage());
        }
    }

    private void showDelayNotification(String deviceType) {
        Log.d(TAG, "Showing delay notification for " + deviceType);
        
        // Play notification sound
        playNotificationSound();
        
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, DELAY_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_icon)
            .setContentTitle("Battery Optimization")
            .setContentText(deviceType + " will be disabled in " + delaySeconds + " seconds if no active connection")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true);

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(this);
        
        // Check notification permission for Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) 
                != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, 
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 
                    NOTIFICATION_PERMISSION_REQUEST_CODE);
                return;
            }
        }

        // Generate a unique notification ID for each device type
        int notificationId = deviceType.equals("Bluetooth") ? BLUETOOTH_NOTIFICATION_ID 
        : deviceType.equals("WiFi") ? WIFI_NOTIFICATION_ID 
        : HOTSPOT_NOTIFICATION_ID;

        // Show the notification
        notificationManager.notify(notificationId, builder.build());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterBluetoothReceiver();
        stopWifiCheck();
        stopHotspotCheck();
        stopBluetoothTimer();

        // Release resources
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
        if (alertMediaPlayer != null) {
            try {
                alertMediaPlayer.stop();
                alertMediaPlayer.release();
                alertMediaPlayer = null;
            } catch (Exception e) {
                Log.e(TAG, "Error releasing MediaPlayer: " + e.getMessage());
            }
        }

        // Stop the service
        stopService(new Intent(this, BatteryOptimizationService.class));
        isServiceRunning = false;
    }
}
