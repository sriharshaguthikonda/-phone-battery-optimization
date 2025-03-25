package com.example.phonebatteryoptimization;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.SeekBar;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.example.phonebatteryoptimization.databinding.ActivityMainBinding;

public class MainActivity extends AppCompatActivity {
    private ActivityMainBinding binding;
    private BluetoothAdapter bluetoothAdapter;
    private WifiManager wifiManager;
    private Handler handler;
    private Runnable wifiCheckRunnable, hotspotCheckRunnable;
    private int delayMinutes = 5;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        initializeBluetooth();
        initializeWifi();
        setupDelaySeekBar();
        setupListeners();
    }

    private void setupListeners() {
        binding.bluetoothSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                registerBluetoothReceiver();
            } else {
                unregisterBluetoothReceiver();
            }
        });

        binding.wifiSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                startWifiCheck();
            } else {
                stopWifiCheck();
            }
        });

        binding.hotspotSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                startHotspotCheck();
            } else {
                stopHotspotCheck();
            }
        });

        binding.delaySeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                delayMinutes = progress;
                binding.delayValueTextView.setText(progress + " minutes");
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
        registerBluetoothReceiver();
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
        binding.delaySeekBar.setProgress(delayMinutes);
        binding.delayValueTextView.setText(delayMinutes + " minutes");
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
                Toast.makeText(context, "Headset disconnected. Turning off Bluetooth...", Toast.LENGTH_SHORT).show();
                bluetoothAdapter.disable();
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
        binding = null;
    }
}
