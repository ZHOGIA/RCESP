/*
 * ---------------------------------------------------------
 * PROJECT INFORMATION
 * ---------------------------------------------------------
 * Creator     : ZHOGIA -- Mr. REP
 * GitHub      : https://github.com/ZHOGIA
 * Project     : RCESP
 * Created     : 2025
 * ---------------------------------------------------------
 * LICENSE: MIT License
 * Copyright (c) 2025 RCESP
 * */

package com.sevenity.rcesp;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class MainActivity extends AppCompatActivity {

    private static final UUID SERVICE_UUID = UUID.fromString("e1821f7b-a4cb-4a1a-9940-229568cbfb66");
    private static final UUID RX_CHAR_UUID = UUID.fromString("dcab7712-68c4-4083-8856-93ef18642369");
    private static final UUID TX_CHAR_UUID = UUID.fromString("5c20bd0f-856b-4375-bd25-d58b15b81928");
    private static final UUID CCCD_UUID    = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    // UI Components
    private TextView txtStatus, txtData, txtSettingsTitle;
    private DrawerLayout drawerLayout;

    // Drawer Items
    private Button btnShowScanner, btnTheme, btnStartScan, btnMapping;
    private LinearLayout layoutScannerContainer;
    private LinearLayout layoutMappingContainer;

    private ProgressBar progressBar;
    private RecyclerView rvDeviceList;
    private DeviceAdapter deviceAdapter;

    // Mapping UI
    private ListView listMapping;
    private MappingAdapter mappingAdapter;
    private AlertDialog mappingDialog;
    private boolean isMappingMode = false;
    private String currentMappingKey = null;

    private Button btnXboxA, btnXboxB, btnXboxX, btnXboxY;

    // Bluetooth
    private BluetoothAdapter bluetoothAdapter;
    private BluetoothLeScanner bluetoothLeScanner;
    private BluetoothGatt bluetoothGatt;
    private BluetoothGattCharacteristic rxCharacteristic;
    private boolean isConnected = false;
    private boolean isScanning = false;
    private ArrayList<BluetoothDevice> deviceList = new ArrayList<>();

    // Control
    private int throttle = 0;
    private int steering = 0;
    private Vibrator vibrator;
    private Handler dataHandler = new Handler();
    private boolean dataChanged = false;

    // Timer Scan
    private static final long SCAN_PERIOD = 10000;

    // Preferences
    private SharedPreferences sharedPreferences;
    private static final String PREF_NAME = "RCDriftPrefs";
    private static final String KEY_THEME = "NightMode";


    private static final String KEY_MAP_GAS = "MAP_GAS";
    private static final String KEY_MAP_BRAKE = "MAP_BRAKE";
    private static final String KEY_MAP_BTN_A = "MAP_BTN_A";
    private static final String KEY_MAP_BTN_B = "MAP_BTN_B";
    private static final String KEY_MAP_BTN_X = "MAP_BTN_X";
    private static final String KEY_MAP_BTN_Y = "MAP_BTN_Y";

    // Mapping Data Structure
    private Map<String, Integer> buttonMapping = new HashMap<>();
    private Map<String, Integer> axisMapping = new HashMap<>();

    @SuppressLint("ClickableViewAccessibility")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sharedPreferences = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        boolean isNightMode = sharedPreferences.getBoolean(KEY_THEME, true);
        if (isNightMode) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        }

        loadButtonMapping();

        setContentView(R.layout.activity_main);

        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);

        txtStatus = findViewById(R.id.txtStatus);
        txtData = findViewById(R.id.txtData);
        drawerLayout = findViewById(R.id.drawerLayout);
        ImageButton btnSettings = findViewById(R.id.btnSettings);

        LinearLayout drawerContainer = (LinearLayout) drawerLayout.getChildAt(1);
        txtSettingsTitle = (TextView) drawerContainer.getChildAt(0);

        btnTheme = findViewById(R.id.btnTheme);
        updateThemeButtonText();

        btnShowScanner = findViewById(R.id.btnShowScanner);
        btnMapping = findViewById(R.id.btnMapping);
        layoutScannerContainer = findViewById(R.id.layoutScannerContainer);
        layoutMappingContainer = findViewById(R.id.layoutMappingContainer);

        btnXboxA = findViewById(R.id.xboxA);
        btnXboxB = findViewById(R.id.xboxB);
        btnXboxX = findViewById(R.id.xboxX);
        btnXboxY = findViewById(R.id.xboxY);

        btnStartScan = findViewById(R.id.btnStartScan);
        progressBar = findViewById(R.id.progressBar);
        rvDeviceList = findViewById(R.id.rvDeviceList);
        rvDeviceList.setLayoutManager(new LinearLayoutManager(this));
        deviceAdapter = new DeviceAdapter(deviceList, this::connectToDevice);
        rvDeviceList.setAdapter(deviceAdapter);

        listMapping = findViewById(R.id.listMapping);
        setupMappingList();

        BluetoothManager bluetoothManager = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
        bluetoothAdapter = bluetoothManager.getAdapter();

        btnSettings.setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.END));
        btnTheme.setOnClickListener(v -> toggleTheme());

        btnShowScanner.setOnClickListener(v -> {
            toggleMenuSection(layoutScannerContainer, btnShowScanner, "📡  OPEN DEVICE SCANNER", "❌  CLOSE SCANNER");
            if (layoutMappingContainer.getVisibility() == View.VISIBLE) {
                layoutMappingContainer.setVisibility(View.GONE);
                btnMapping.setText("🎮  BUTTON MAPPING");
            }
        });

        btnMapping.setOnClickListener(v -> {
            toggleMenuSection(layoutMappingContainer, btnMapping, "🎮  BUTTON MAPPING", "❌  CLOSE MAPPING");
            if (layoutScannerContainer.getVisibility() == View.VISIBLE) {
                layoutScannerContainer.setVisibility(View.GONE);
                btnShowScanner.setText("📡  OPEN DEVICE SCANNER");
            }
        });

        btnStartScan.setOnClickListener(v -> {
            if (isConnected) disconnectDevice();
            else startScan();
        });

        setupTouchButton(findViewById(R.id.btnForward), 255, 0, true);
        setupTouchButton(findViewById(R.id.btnBackward), -255, 0, true);
        setupTouchButton(findViewById(R.id.btnLeft), -255, 0, false);
        setupTouchButton(findViewById(R.id.btnRight), 255, 0, false);

        startDataLoop();
    }

    private void toggleMenuSection(View container, Button button, String textOpen, String textClose) {
        if (container.getVisibility() == View.VISIBLE) {
            container.setVisibility(View.GONE);
            button.setText(textOpen);
            btnTheme.setVisibility(View.VISIBLE);
            txtSettingsTitle.setVisibility(View.VISIBLE);
            if (button == btnShowScanner) btnMapping.setVisibility(View.VISIBLE);
            if (button == btnMapping) btnShowScanner.setVisibility(View.VISIBLE);
        } else {
            container.setVisibility(View.VISIBLE);
            button.setText(textClose);
            btnTheme.setVisibility(View.GONE);
            txtSettingsTitle.setVisibility(View.GONE);
            if (button == btnShowScanner) btnMapping.setVisibility(View.GONE);
            if (button == btnMapping) btnShowScanner.setVisibility(View.GONE);
        }
    }

    private void loadButtonMapping() {
        buttonMapping.put(KEY_MAP_BTN_A, sharedPreferences.getInt(KEY_MAP_BTN_A, KeyEvent.KEYCODE_BUTTON_A));
        buttonMapping.put(KEY_MAP_BTN_B, sharedPreferences.getInt(KEY_MAP_BTN_B, KeyEvent.KEYCODE_BUTTON_B));
        buttonMapping.put(KEY_MAP_BTN_X, sharedPreferences.getInt(KEY_MAP_BTN_X, KeyEvent.KEYCODE_BUTTON_X));
        buttonMapping.put(KEY_MAP_BTN_Y, sharedPreferences.getInt(KEY_MAP_BTN_Y, KeyEvent.KEYCODE_BUTTON_Y));
        axisMapping.put(KEY_MAP_GAS, sharedPreferences.getInt(KEY_MAP_GAS, MotionEvent.AXIS_RTRIGGER));
        axisMapping.put(KEY_MAP_BRAKE, sharedPreferences.getInt(KEY_MAP_BRAKE, MotionEvent.AXIS_LTRIGGER));
    }

    private void setupMappingList() {
        List<MappingItem> items = new ArrayList<>();
        items.add(new MappingItem("Gas (Throttle)", getKeyName(axisMapping.get(KEY_MAP_GAS), true), KEY_MAP_GAS, true));
        items.add(new MappingItem("Rem (Brake/Reverse)", getKeyName(axisMapping.get(KEY_MAP_BRAKE), true), KEY_MAP_BRAKE, true));
        items.add(new MappingItem("Button A", getKeyName(buttonMapping.get(KEY_MAP_BTN_A), false), KEY_MAP_BTN_A, false));
        items.add(new MappingItem("Button B", getKeyName(buttonMapping.get(KEY_MAP_BTN_B), false), KEY_MAP_BTN_B, false));
        items.add(new MappingItem("Button X", getKeyName(buttonMapping.get(KEY_MAP_BTN_X), false), KEY_MAP_BTN_X, false));
        items.add(new MappingItem("Button Y", getKeyName(buttonMapping.get(KEY_MAP_BTN_Y), false), KEY_MAP_BTN_Y, false));

        items.add(new MappingItem("RESET TO DEFAULT", "", "RESET", false));

        mappingAdapter = new MappingAdapter(this, items);
        listMapping.setAdapter(mappingAdapter);

        listMapping.setOnItemClickListener((parent, view, position, id) -> {
            MappingItem item = items.get(position);
            if (item.keyId.equals("RESET")) {
                resetMappingToDefault();
            } else {
                showMappingDialog(item);
            }
        });
    }

    private void showMappingDialog(MappingItem item) {
        isMappingMode = true;
        currentMappingKey = item.keyId;
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Ubah Tombol: " + item.label);
        builder.setMessage("Tekan tombol atau gerakkan trigger pada joystick sekarang...");
        builder.setNegativeButton("Batal", (dialog, which) -> {
            isMappingMode = false;
            currentMappingKey = null;
            dialog.dismiss();
        });
        builder.setOnCancelListener(dialog -> {
            isMappingMode = false;
            currentMappingKey = null;
        });

        mappingDialog = builder.create();
        mappingDialog.setOnKeyListener((dialog, keyCode, event) -> {
            if (isMappingMode && event.getAction() == KeyEvent.ACTION_DOWN) {
                if (!item.isAxis) {
                    saveButtonMapping(item.keyId, keyCode);
                    mappingDialog.dismiss();
                    return true;
                }
            }
            return false;
        });

        mappingDialog.show();
    }

    private void resetMappingToDefault() {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.remove(KEY_MAP_GAS);
        editor.remove(KEY_MAP_BRAKE);
        editor.remove(KEY_MAP_BTN_A);
        editor.remove(KEY_MAP_BTN_B);
        editor.remove(KEY_MAP_BTN_X);
        editor.remove(KEY_MAP_BTN_Y);
        editor.apply();

        loadButtonMapping();
        setupMappingList();
        Toast.makeText(this, "Tombol dikembalikan ke Default (Xbox Style)", Toast.LENGTH_SHORT).show();
    }

    private void saveButtonMapping(String keyId, int keyCode) {
        buttonMapping.put(keyId, keyCode);
        sharedPreferences.edit().putInt(keyId, keyCode).apply();
        isMappingMode = false;
        currentMappingKey = null;
        setupMappingList();
        Toast.makeText(this, "Tombol Disimpan!", Toast.LENGTH_SHORT).show();
    }

    private void saveAxisMapping(String keyId, int axisCode) {
        axisMapping.put(keyId, axisCode);
        sharedPreferences.edit().putInt(keyId, axisCode).apply();
        isMappingMode = false;
        currentMappingKey = null;
        setupMappingList();
        if (mappingDialog != null && mappingDialog.isShowing()) mappingDialog.dismiss();
        Toast.makeText(this, "Trigger Disimpan!", Toast.LENGTH_SHORT).show();
    }

    private String getKeyName(int code, boolean isAxis) {
        if (isAxis) {
            return MotionEvent.axisToString(code);
        } else {
            return KeyEvent.keyCodeToString(code).replace("KEYCODE_BUTTON_", "");
        }
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if (isMappingMode && currentMappingKey != null) {
            if (currentMappingKey.equals(KEY_MAP_GAS) || currentMappingKey.equals(KEY_MAP_BRAKE)) {
                int[] axesToCheck = {MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_GAS, MotionEvent.AXIS_BRAKE, MotionEvent.AXIS_RZ, MotionEvent.AXIS_Z};

                for (int axis : axesToCheck) {
                    if (event.getAxisValue(axis) > 0.5f) {
                        saveAxisMapping(currentMappingKey, axis);
                        return true;
                    }
                }
            }
        }

        if ((event.getSource() & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
                (event.getSource() & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) {

            int gasAxis = axisMapping.get(KEY_MAP_GAS);
            int brakeAxis = axisMapping.get(KEY_MAP_BRAKE);

            float inputRT = event.getAxisValue(gasAxis);
            float inputLT = event.getAxisValue(brakeAxis);

            int newThrottle = (int) ((inputRT * 255) - (inputLT * 255));

            float inputSteer = event.getAxisValue(MotionEvent.AXIS_X);
            if (Math.abs(inputSteer) < 0.1) {
                inputSteer = event.getAxisValue(MotionEvent.AXIS_Z);
            }
            int newSteering = (int) (inputSteer * 255);

            if (Math.abs(newThrottle) < 20) newThrottle = 0;
            if (Math.abs(newSteering) < 20) newSteering = 0;

            if (newThrottle != throttle || newSteering != steering) {
                throttle = newThrottle;
                steering = newSteering;
                dataChanged = true;
                updateDebugText();
            }
            return true;
        }
        return super.onGenericMotionEvent(event);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {

        if (isMappingMode && currentMappingKey != null) {
            if (!currentMappingKey.equals(KEY_MAP_GAS) && !currentMappingKey.equals(KEY_MAP_BRAKE)) {
                saveButtonMapping(currentMappingKey, keyCode);
                return true;
            }
        }

        boolean handled = false;

        if ((event.getSource() & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (event.getSource() & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK) {

            if (keyCode == buttonMapping.get(KEY_MAP_BTN_A)) {
                animateButtonPress(btnXboxA);
                handled = true;
            } else if (keyCode == buttonMapping.get(KEY_MAP_BTN_B)) {
                animateButtonPress(btnXboxB);
                handled = true;
            } else if (keyCode == buttonMapping.get(KEY_MAP_BTN_X)) {
                animateButtonPress(btnXboxX);
                handled = true;
            } else if (keyCode == buttonMapping.get(KEY_MAP_BTN_Y)) {
                animateButtonPress(btnXboxY);
                handled = true;
            }

            if (keyCode == KeyEvent.KEYCODE_BUTTON_START || keyCode == KeyEvent.KEYCODE_BUTTON_SELECT || keyCode == KeyEvent.KEYCODE_MENU) {
                handled = true;
            }
        }

        return handled || super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if ((event.getSource() & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) {
            if (keyCode == buttonMapping.get(KEY_MAP_BTN_A)) {
                releaseButtonPress(btnXboxA);
                return true;
            } else if (keyCode == buttonMapping.get(KEY_MAP_BTN_B)) {
                releaseButtonPress(btnXboxB);
                return true;
            } else if (keyCode == buttonMapping.get(KEY_MAP_BTN_X)) {
                releaseButtonPress(btnXboxX);
                return true;
            } else if (keyCode == buttonMapping.get(KEY_MAP_BTN_Y)) {
                releaseButtonPress(btnXboxY);
                return true;
            }
        }
        return super.onKeyUp(keyCode, event);
    }

    private void animateButtonPress(Button btn) {
        if(btn != null) {
            btn.setPressed(true);
            btn.animate().scaleX(0.9f).scaleY(0.9f).setDuration(50).start();
            vibrateHP();
        }
    }

    private void releaseButtonPress(Button btn) {
        if(btn != null) {
            btn.setPressed(false);
            btn.animate().scaleX(1.0f).scaleY(1.0f).setDuration(50).start();
        }
    }

    @SuppressLint("MissingPermission")
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (bluetoothGatt != null) {
            Log.d("BLE", "App Destroyed: Closing GATT connection");
            bluetoothGatt.disconnect();
            bluetoothGatt.close();
            bluetoothGatt = null;
        }
    }

    private void updateThemeButtonText() {
        boolean isNight = sharedPreferences.getBoolean(KEY_THEME, true);
        if (isNight) {
            btnTheme.setText("☀️ SWITCH TO DAY MODE");
        } else {
            btnTheme.setText("🌙 SWITCH TO NIGHT MODE");
        }
    }

    private void toggleTheme() {
        boolean isNight = sharedPreferences.getBoolean(KEY_THEME, true);
        SharedPreferences.Editor editor = sharedPreferences.edit();

        if (isNight) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
            editor.putBoolean(KEY_THEME, false);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
            editor.putBoolean(KEY_THEME, true);
        }
        editor.apply();
    }

    private void vibrateHP() {
        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(50);
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupTouchButton(View view, int value, int neutral, boolean isThrottle) {
        view.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                vibrateHP();
                if (isThrottle) throttle = value;
                else steering = value;
                dataChanged = true;
                v.setPressed(true);
            } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                if (isThrottle) throttle = neutral;
                else steering = neutral;
                dataChanged = true;
                v.setPressed(false);
            }
            updateDebugText();
            return true;
        });
    }

    private void updateDebugText() {
        runOnUiThread(() -> txtData.setText("GAS: " + throttle + " | BELOK: " + steering));
    }

    private void startDataLoop() {
        dataHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isConnected && dataChanged) {
                    sendDataToESP32();
                    dataChanged = false;
                }
                dataHandler.postDelayed(this, 50);
            }
        }, 50);
    }

    @SuppressLint("MissingPermission")
    private void startScan() {
        if (!hasPermissions()) {
            requestPermissions();
            return;
        }

        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled()) {
            Toast.makeText(this, "Nyalakan Bluetooth Dulu!", Toast.LENGTH_SHORT).show();
            return;
        }

        deviceList.clear();
        deviceAdapter.notifyDataSetChanged();
        bluetoothLeScanner = bluetoothAdapter.getBluetoothLeScanner();

        if (bluetoothLeScanner == null) return;

        isScanning = true;
        progressBar.setVisibility(View.VISIBLE);
        btnStartScan.setText("MENCARI...");
        btnStartScan.setEnabled(false);
        btnStartScan.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.teal_700));

        bluetoothLeScanner.startScan(scanCallback);

        new Handler().postDelayed(() -> {
            if (isScanning) {
                isScanning = false;
                bluetoothLeScanner.stopScan(scanCallback);
                progressBar.setVisibility(View.GONE);
                btnStartScan.setText("ULANGI SCAN");
                btnStartScan.setEnabled(true);
            }
        }, SCAN_PERIOD);
    }

    @SuppressLint("MissingPermission")
    private void disconnectDevice() {
        if (bluetoothGatt != null) {
            bluetoothGatt.disconnect();
        }
    }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override
        @SuppressLint("MissingPermission")
        public void onScanResult(int callbackType, ScanResult result) {
            super.onScanResult(callbackType, result);
            runOnUiThread(() -> {
                BluetoothDevice device = result.getDevice();
                if (!containsDevice(device)) {
                    deviceList.add(device);
                    deviceAdapter.notifyItemInserted(deviceList.size() - 1);
                }
            });
        }

        @Override
        public void onBatchScanResults(List<ScanResult> results) {
            super.onBatchScanResults(results);
            for (ScanResult result : results) {
                runOnUiThread(() -> {
                    BluetoothDevice device = result.getDevice();
                    if (!containsDevice(device)) {
                        deviceList.add(device);
                        deviceAdapter.notifyItemInserted(deviceList.size() - 1);
                    }
                });
            }
        }

        @Override
        public void onScanFailed(int errorCode) {
            super.onScanFailed(errorCode);
            runOnUiThread(() -> Toast.makeText(MainActivity.this, "Scan Error: " + errorCode, Toast.LENGTH_SHORT).show());
        }
    };

    private boolean containsDevice(BluetoothDevice device) {
        for (BluetoothDevice d : deviceList) {
            if (d.getAddress().equals(device.getAddress())) return true;
        }
        return false;
    }

    @SuppressLint("MissingPermission")
    private void connectToDevice(BluetoothDevice device) {
        if (isScanning) {
            bluetoothLeScanner.stopScan(scanCallback);
            isScanning = false;
        }

        txtStatus.setText("CONNECTING...");

        if (bluetoothGatt != null) {
            bluetoothGatt.disconnect();
            bluetoothGatt.close();
            bluetoothGatt = null;
        }

        bluetoothGatt = device.connectGatt(this, false, gattCallback);

        drawerLayout.closeDrawer(GravityCompat.END);
        layoutScannerContainer.setVisibility(View.GONE);
        btnShowScanner.setText("📡  OPEN DEVICE SCANNER");
        btnTheme.setVisibility(View.VISIBLE);
        txtSettingsTitle.setVisibility(View.VISIBLE);
    }

    private final BluetoothGattCallback gattCallback = new BluetoothGattCallback() {
        @Override
        @SuppressLint("MissingPermission")
        public void onConnectionStateChange(BluetoothGatt gatt, int status, int newState) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    runOnUiThread(() -> {
                        isConnected = true;
                        txtStatus.setText("CONNECTED (Configuring...)");
                        txtStatus.setTextColor(Color.YELLOW);
                        btnStartScan.setText("PUTUSKAN KONEKSI");
                        btnStartScan.setBackgroundColor(Color.RED);
                        btnStartScan.setEnabled(true);
                    });

                    Log.i("BLE", "Requesting MTU...");
                    boolean mtuResult = gatt.requestMtu(512);

                    if (!mtuResult) {
                        Log.w("BLE", "Request MTU Failed/Skipped, starting Discovery direct.");
                        gatt.discoverServices();
                    }

                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    runOnUiThread(() -> {
                        isConnected = false;
                        txtStatus.setText("DISCONNECTED");
                        txtStatus.setTextColor(Color.RED);
                        btnStartScan.setText("MENCARI...");
                        btnStartScan.setBackgroundTintList(ContextCompat.getColorStateList(MainActivity.this, R.color.teal_700));
                        btnStartScan.setEnabled(true);
                    });
                    gatt.close();
                    if (bluetoothGatt == gatt) {
                        bluetoothGatt = null;
                    }
                }
            } else {
                Log.e("BLE", "Connection Error: " + status);
                runOnUiThread(() -> {
                    txtStatus.setText("CONN ERROR: " + status);
                    txtStatus.setTextColor(Color.RED);
                    isConnected = false;
                });
                gatt.close();
                if (bluetoothGatt == gatt) {
                    bluetoothGatt = null;
                }
            }
        }

        @Override
        @SuppressLint("MissingPermission")
        public void onMtuChanged(BluetoothGatt gatt, int mtu, int status) {
            Log.i("BLE", "MTU Changed: " + mtu);
            gatt.discoverServices();
        }

        @Override
        @SuppressLint("MissingPermission")
        public void onServicesDiscovered(BluetoothGatt gatt, int status) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                BluetoothGattService service = gatt.getService(SERVICE_UUID);
                if (service != null) {
                    rxCharacteristic = service.getCharacteristic(RX_CHAR_UUID);
                    BluetoothGattCharacteristic txCharacteristic = service.getCharacteristic(TX_CHAR_UUID);

                    if (rxCharacteristic != null && txCharacteristic != null) {

                        gatt.setCharacteristicNotification(txCharacteristic, true);
                        BluetoothGattDescriptor descriptor = txCharacteristic.getDescriptor(CCCD_UUID);
                        if (descriptor != null) {
                            descriptor.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                            gatt.writeDescriptor(descriptor);
                        }

                        runOnUiThread(() -> {
                            txtStatus.setText("CONNECTED (READY!)");
                            txtStatus.setTextColor(Color.GREEN);
                            Toast.makeText(MainActivity.this, "SIAP NGE-DRIFT BOS!", Toast.LENGTH_SHORT).show();
                        });

                    } else {
                        Log.e("BLE", "Char UUID not found");
                        runOnUiThread(() -> txtStatus.setText("ERR: CHAR UUID"));
                    }
                } else {
                    Log.e("BLE", "Service UUID not found");
                    runOnUiThread(() -> txtStatus.setText("ERR: SERVICE UUID"));
                }
            }
        }
    };

    @SuppressLint("MissingPermission")
    private void sendDataToESP32() {
        if (bluetoothGatt != null && rxCharacteristic != null) {
            String value = throttle + "," + steering;
            rxCharacteristic.setValue(value.getBytes());
            bluetoothGatt.writeCharacteristic(rxCharacteristic);
        }
    }

    private boolean hasPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
        } else {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        }
    }

    private void requestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ActivityCompat.requestPermissions(this, new String[]{
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
            }, 1);
        } else {
            ActivityCompat.requestPermissions(this, new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            }, 1);
        }
    }

    static class DeviceAdapter extends RecyclerView.Adapter<DeviceAdapter.ViewHolder> {
        private List<BluetoothDevice> devices;
        private OnItemClickListener listener;

        public interface OnItemClickListener {
            void onItemClick(BluetoothDevice device);
        }

        public DeviceAdapter(List<BluetoothDevice> devices, OnItemClickListener listener) {
            this.devices = devices;
            this.listener = listener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_device, parent, false);
            return new ViewHolder(view);
        }

        @Override
        @SuppressLint("MissingPermission")
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            BluetoothDevice device = devices.get(position);
            String name = device.getName();

            Context context = holder.itemView.getContext();

            if (name != null && name.length() > 0) {
                holder.txtName.setText(name);
                holder.txtName.setTextColor(ContextCompat.getColor(context, R.color.text_primary));
            } else {
                holder.txtName.setText("Unknown Device");
                holder.txtName.setTextColor(Color.GRAY);
            }

            holder.txtMac.setText(device.getAddress());

            String typeStr = "BT";
            if (device.getType() == BluetoothDevice.DEVICE_TYPE_LE) typeStr = "BLE";
            holder.txtType.setText(typeStr);

            holder.itemView.setOnClickListener(v -> listener.onItemClick(device));
        }

        @Override
        public int getItemCount() { return devices.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView txtName, txtMac, txtType;
            ViewHolder(View itemView) {
                super(itemView);
                txtName = itemView.findViewById(R.id.deviceName);
                txtMac = itemView.findViewById(R.id.deviceMac);
                txtType = itemView.findViewById(R.id.deviceType);
            }
        }
    }

    static class MappingAdapter extends ArrayAdapter<MappingItem> {
        public MappingAdapter(Context context, List<MappingItem> items) {
            super(context, 0, items);
        }

        @NonNull
        @Override
        public View getView(int position, View convertView, @NonNull ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(getContext()).inflate(R.layout.item_mapping, parent, false);
            }
            MappingItem item = getItem(position);
            TextView txtLabel = convertView.findViewById(R.id.txtMapLabel);
            TextView txtValue = convertView.findViewById(R.id.txtMapValue);

            if (item != null) {
                txtLabel.setText(item.label);
                txtValue.setText(item.keyId.equals("RESET") ? "" : item.currentKeyName);

                if (item.keyId.equals("RESET")) {
                    txtLabel.setTextColor(Color.RED);
                    txtLabel.setGravity(android.view.Gravity.CENTER);
                } else {
                    txtLabel.setTextColor(ContextCompat.getColor(getContext(), R.color.text_primary));
                    txtLabel.setGravity(android.view.Gravity.START);
                }
            }
            return convertView;
        }
    }

    static class MappingItem {
        String label;
        String currentKeyName;
        String keyId;
        boolean isAxis;

        MappingItem(String label, String currentKeyName, String keyId, boolean isAxis) {
            this.label = label;
            this.currentKeyName = currentKeyName;
            this.keyId = keyId;
            this.isAxis = isAxis;
        }
    }
}