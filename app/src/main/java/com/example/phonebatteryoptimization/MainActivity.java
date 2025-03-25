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
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.google.android.material.switchmaterial.SwitchMaterial;

public class MainActivity extends AppCompatActivity {
    private SwitchMaterial bluetoothSwitch, wifiSwitch, hotspotSwitch;
    private TextView delayValueTextView;
    private SeekBar delaySeekBar;
    private BluetoothAdapter bluetoothAdapter;
    private WifiManager wifiManager;
    private Handler handler;
    private Runnable wifiCheckRunnable, hotspotCheckRunnable;
    private int delayMinutes = 5;

    // Permission request codes
    private static final int BLUETOOTH_PERMISSION_REQUEST_CODE = 1001;
    private static final int BLUETOOTH_ADMIN_PERMISSION_REQUEST_CODE = 1002;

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
    }

    private void setupListeners() {
        bluetoothSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                registerBluetoothReceiver();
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

    private void initializeBluetooth() {
        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
        if (bluetoothAdapter == null) {
            Toast.makeText(this, "Bluetooth is not supported on this device", Toast.LENGTH_LONG).show();
            return;
        }
        
        // Check and request Bluetooth permissions
        checkBluetoothPermissions();
    }

    private void checkBluetoothPermissions() {
        // Check for BLUETOOTH permission
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH) 
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, 
                new String[]{Manifest.permission.BLUETOOTH}, 
                BLUETOOTH_PERMISSION_REQUEST_CODE);
        }

        // Check for BLUETOOTH_ADMIN permission
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADMIN) 
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, 
                new String[]{Manifest.permission.BLUETOOTH_ADMIN}, 
                BLUETOOTH_ADMIN_PERMISSION_REQUEST_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, 
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        
        switch (requestCode) {
            case BLUETOOTH_PERMISSION_REQUEST_CODE:
            case BLUETOOTH_ADMIN_PERMISSION_REQUEST_CODE:
                if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this, "Bluetooth permission granted", Toast.LENGTH_SHORT).show();
                    registerBluetoothReceiver();
                } else {
                    Toast.makeText(this, "Bluetooth permission denied", Toast.LENGTH_SHORT).show();
                    bluetoothSwitch.setChecked(false);
                }
                break;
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
                // Check permissions before disabling Bluetooth
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADMIN) 
                        == PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(context, "Headset disconnected. Turning off Bluetooth...", Toast.LENGTH_SHORT).show();
                    bluetoothAdapter.disable();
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