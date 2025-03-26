package com.example.phonebatteryoptimization;

import android.Manifest;
import android.app.Dialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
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
import androidx.core.content.ContextCompat;

import com.google.android.material.switchmaterial.SwitchMaterial;

import java.io.IOException;

import java.util.Set;

import android.content.ContentResolver;


import java.lang.reflect.Method;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = "BatteryOptimization";

    private BluetoothAdapter bluetoothAdapter;
    private BluetoothManager bluetoothManager;
    private SwitchMaterial bluetoothSwitch, wifiSwitch, hotspotSwitch;
    private TextView delayValueTextView;
    private SeekBar delaySeekBar;
    private WifiManager wifiManager;
    private Handler handler;
    private Runnable wifiCheckRunnable, hotspotCheckRunnable;
    private int delayMinutes = 5;
    private Button manualBluetoothDisableButton;
    private PowerManager powerManager;
    private PowerManager.WakeLock wakeLock;
    private MediaPlayer alertMediaPlayer;
    private Handler bluetoothTimerHandler;
    private Runnable bluetoothTimerRunnable;

    // Permission request codes
    private static final int BLUETOOTH_PERMISSIONS_REQUEST_CODE = 1001;
    private static final int REQUEST_BLUETOOTH_PERMISSION = 1001;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Initialize PowerManager and create wake lock
        powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        
        // Initialize MediaPlayer for alert sound
        initializeAlertSound();
        
        initializeViews();
        initializeBluetooth();
        initializeWifi();
        setupDelaySeekBar();
        setupListeners();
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
        // Check if Bluetooth is supported
        if (bluetoothAdapter == null) {
            Toast.makeText(this, "Bluetooth is not supported on this device", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            // Vivo-specific method attempt
            if (Build.MANUFACTURER.equalsIgnoreCase("vivo")) {
                try {
                    // Try using reflection to access system settings
                    Method setBluetoothMethod = Settings.Global.class.getMethod(
                        "putInt", 
                        ContentResolver.class, 
                        String.class, 
                        int.class
                    );
                    
                    setBluetoothMethod.invoke(
                        null, 
                        getContentResolver(), 
                        "bluetooth_on", 
                        0
                    );
                    
                    // Attempt to disable via system service
                    if (bluetoothManager != null && bluetoothManager.getAdapter() != null) {
                        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                            // TODO: Consider calling
                            //    ActivityCompat#requestPermissions
                            // here to request the missing permissions, and then overriding
                            //   public void onRequestPermissionsResult(int requestCode, String[] permissions,
                            //                                          int[] grantResults)
                            // to handle the case where the user grants the permission. See the documentation
                            // for ActivityCompat#requestPermissions for more details.
                            return;
                        }
                        bluetoothManager.getAdapter().disable();
                    }
                    
                    Toast.makeText(this, "Bluetooth disabled on Vivo device", Toast.LENGTH_SHORT).show();
                    return;
                } catch (Exception vivoSpecificException) {
                    Log.e("BluetoothDisable", "Vivo-specific method failed", vivoSpecificException);
                }
            }

            // Standard Android method
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // For Android 12 and above
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) 
                        != PackageManager.PERMISSION_GRANTED) {
                    // Request permission if not granted
                    ActivityCompat.requestPermissions(this, 
                        new String[]{Manifest.permission.BLUETOOTH_CONNECT}, 
                        REQUEST_BLUETOOTH_PERMISSION);
                    return;
                }
            } else {
                // For older Android versions
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADMIN) 
                        != PackageManager.PERMISSION_GRANTED) {
                    ActivityCompat.requestPermissions(this, 
                        new String[]{Manifest.permission.BLUETOOTH_ADMIN}, 
                        REQUEST_BLUETOOTH_PERMISSION);
                    return;
                }
            }

            // Disable Bluetooth using standard method
            if (bluetoothAdapter.isEnabled()) {
                bluetoothAdapter.disable();
                Toast.makeText(this, "Bluetooth is being turned off", Toast.LENGTH_SHORT).show();
                
                // Uncheck the Bluetooth switch to reflect the state
                if (bluetoothSwitch != null) {
                    bluetoothSwitch.setChecked(false);
                }
            } else {
                Toast.makeText(this, "Bluetooth is already off", Toast.LENGTH_SHORT).show();
            }

        } catch (Exception e) {
            // Fallback error handling
            Toast.makeText(this, "Failed to disable Bluetooth: " + e.getMessage(), 
                Toast.LENGTH_SHORT).show();
            Log.e("BluetoothDisable", "Error disabling Bluetooth", e);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, 
                                           @NonNull int[] grantResults) {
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

        bluetoothTimerHandler.postDelayed(bluetoothTimerRunnable, delayMinutes * 60 * 1000);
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

        delaySeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                delayMinutes = progress;
                delayValueTextView.setText(progress + " minutes");
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void initializeWifi() {
        wifiManager = (WifiManager) getSystemService(Context.WIFI_SERVICE);
        if (wifiManager == null) {
            Toast.makeText(this, "WiFi is not supported on this device", Toast.LENGTH_LONG).show();
            return;
        }
        handler = new Handler(Looper.getMainLooper());
    }

    private void setupDelaySeekBar() {
        delaySeekBar.setProgress(delayMinutes);
        delayValueTextView.setText(delayMinutes + " minutes");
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
            if (!wifiManager.isWifiEnabled()) {
                return;
            }

            int connectedDevices = wifiManager.getConnectionInfo().getIpAddress();
            if (connectedDevices == 0) {
                Toast.makeText(MainActivity.this, "No devices connected. Turning off Wi-Fi...", Toast.LENGTH_SHORT).show();
                wifiManager.setWifiEnabled(false);
            }
        };

        handler.postDelayed(wifiCheckRunnable, delayMinutes * 60 * 1000);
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

        handler.postDelayed(hotspotCheckRunnable, delayMinutes * 60 * 1000);
    }

    private void stopHotspotCheck() {
        if (hotspotCheckRunnable != null) {
            handler.removeCallbacks(hotspotCheckRunnable);
        }
    }

    private void initializeViews() {
        bluetoothSwitch = findViewById(R.id.bluetoothSwitch);
        wifiSwitch = findViewById(R.id.wifiSwitch);
        hotspotSwitch = findViewById(R.id.hotspotSwitch);
        delaySeekBar = findViewById(R.id.delaySeekBar);
        delayValueTextView = findViewById(R.id.delayValueTextView);
        
        // Add manual Bluetooth disable button
        manualBluetoothDisableButton = findViewById(R.id.manualBluetoothDisableButton);
        
        // Initialize new UI components
        SwitchMaterial wakeScreenSwitch = findViewById(R.id.wakeScreenSwitch);
        SwitchMaterial alertSoundSwitch = findViewById(R.id.alertSoundSwitch);
        SeekBar soundVolumeSeekBar = findViewById(R.id.soundVolumeSeekBar);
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
    }
}
