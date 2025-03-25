package com.example.phonebatteryoptimization;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private SwitchMaterial bluetoothSwitch, wifiSwitch, hotspotSwitch;
    private TextView delayValueTextView;
    private SeekBar delaySeekBar;
    private BluetoothAdapter bluetoothAdapter;
    private WifiManager wifiManager;
    private Handler handler;
    private Runnable wifiCheckRunnable, hotspotCheckRunnable;
    private int delayMinutes = 5;
    private Button manualBluetoothDisableButton;

    // Permission request codes
    private static final int BLUETOOTH_PERMISSIONS_REQUEST_CODE = 1001;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initializeViews();
        initializeBluetooth();
        initializeWifi();
        setupDelaySeekBar();
        setupListeners();
    }

    private void initializeViews() {
        bluetoothSwitch = findViewById(R.id.bluetoothSwitch);
        wifiSwitch = findViewById(R.id.wifiSwitch);
        hotspotSwitch = findViewById(R.id.hotspotSwitch);
        delaySeekBar = findViewById(R.id.delaySeekBar);
        delayValueTextView = findViewById(R.id.delayValueTextView);
        
        // Add manual Bluetooth disable button
        manualBluetoothDisableButton = findViewById(R.id.manualBluetoothDisableButton);
    }

    private void setupListeners() {

        // Add manual Bluetooth disable button listener
        manualBluetoothDisableButton.setOnClickListener(v -> disableBluetooth());


        bluetoothSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                if (checkBluetoothPermissions()) {
                    registerBluetoothReceiver();
                } else {
                    bluetoothSwitch.setChecked(false);
                }
            } else {
                unregisterBluetoothReceiver();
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

    private void disableBluetooth() {
        // Comprehensive Bluetooth disable method with proper permission checks
        if (bluetoothAdapter == null) {
            Toast.makeText(this, "Bluetooth is not supported on this device", Toast.LENGTH_SHORT).show();
            return;
        }

        // Check permissions based on Android version
        boolean canDisableBluetooth = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // For Android 12 and above
            canDisableBluetooth = ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
                    == PackageManager.PERMISSION_GRANTED;
        } else {
            // For older Android versions
            canDisableBluetooth = ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADMIN)
                    == PackageManager.PERMISSION_GRANTED;
        }

        if (canDisableBluetooth) {
            if (bluetoothAdapter.isEnabled()) {
                bluetoothAdapter.disable();
                Toast.makeText(this, "Bluetooth is being turned off", Toast.LENGTH_SHORT).show();
                
                // Uncheck the Bluetooth switch to reflect the state
                bluetoothSwitch.setChecked(false);
            } else {
                Toast.makeText(this, "Bluetooth is already off", Toast.LENGTH_SHORT).show();
            }
        } else {
            Toast.makeText(this, "Cannot disable Bluetooth: Permission denied", Toast.LENGTH_SHORT).show();
        }
    }

    private void initializeBluetooth() {
        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
        if (bluetoothAdapter == null) {
            Toast.makeText(this, "Bluetooth is not supported on this device", Toast.LENGTH_LONG).show();
            return;
        }
        
        // Check and request Bluetooth permissions
        checkBluetoothPermissions();
    }

    private boolean checkBluetoothPermissions() {
        // Permissions to check based on Android version
        List<String> permissionsToRequest = new ArrayList<>();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // For Android 12 and above
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) 
                    != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_CONNECT);
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) 
                    != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_SCAN);
            }
        } else {
            // For older Android versions
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH) 
                    != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH);
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADMIN) 
                    != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_ADMIN);
            }
        }

        // Request permissions if needed
        if (!permissionsToRequest.isEmpty()) {
            ActivityCompat.requestPermissions(this, 
                permissionsToRequest.toArray(new String[0]), 
                BLUETOOTH_PERMISSIONS_REQUEST_CODE);
            return false;
        }
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, 
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        
        if (requestCode == BLUETOOTH_PERMISSIONS_REQUEST_CODE) {
            boolean allPermissionsGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allPermissionsGranted = false;
                    break;
                }
            }

            if (allPermissionsGranted) {
                Toast.makeText(this, "Bluetooth permissions granted", Toast.LENGTH_SHORT).show();
                bluetoothSwitch.setChecked(true);
                registerBluetoothReceiver();
            } else {
                Toast.makeText(this, "Bluetooth permissions denied", Toast.LENGTH_SHORT).show();
                bluetoothSwitch.setChecked(false);
            }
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

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterBluetoothReceiver();
        stopWifiCheck();
        stopHotspotCheck();
    }
}