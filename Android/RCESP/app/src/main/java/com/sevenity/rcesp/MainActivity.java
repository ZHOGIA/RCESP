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
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.Switch;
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

    // --- UUID SESUAI ESP32 ---
    private static final UUID SERVICE_UUID = UUID.fromString("e1821f7b-a4cb-4a1a-9940-229568cbfb66");
    private static final UUID RX_CHAR_UUID = UUID.fromString("dcab7712-68c4-4083-8856-93ef18642369"); // Write
    private static final UUID TX_CHAR_UUID = UUID.fromString("5c20bd0f-856b-4375-bd25-d58b15b81928"); // Notify
    private static final UUID CCCD_UUID    = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    // UI Components
    private TextView txtStatus, txtData, txtSettingsTitle;
    private DrawerLayout drawerLayout;

    // Drawer Items
    private Button btnShowScanner, btnTheme, btnStartScan, btnMapping, btnSwitchMode, btnVibration;
    private LinearLayout layoutScannerContainer, layoutMappingContainer, layoutVibrationContainer;

    // Scanner UI
    private ProgressBar progressBar;
    private RecyclerView rvDeviceList;
    private DeviceAdapter deviceAdapter;

    // Mapping UI
    private ListView listMapping;
    private MappingAdapter mappingAdapter;
    private AlertDialog mappingDialog;
    private boolean isMappingMode = false;
    private String currentMappingKey = null;

    // Vibration UI
    private Switch switchVibration;
    private SeekBar seekVibration;
    private TextView txtVibLevel;
    private Button btnSaveVibration;

    // Visual Buttons (Xbox Style)
    private Button btnXboxA, btnXboxB, btnXboxX, btnXboxY;

    // Bluetooth Variables
    private BluetoothAdapter bluetoothAdapter;
    private BluetoothLeScanner bluetoothLeScanner;
    private BluetoothGatt bluetoothGatt;
    private BluetoothGattCharacteristic rxCharacteristic;
    private boolean isConnected = false;
    private boolean isScanning = false;
    private ArrayList<BluetoothDevice> deviceList = new ArrayList<>();

    // Control & Mode Variables
    private boolean isClassicMode = false;
    private int throttle = 0;
    private int steering = 0;
    private String lastCommand = "";

    private Vibrator vibrator;
    private Handler dataHandler = new Handler();
    private boolean dataChanged = false;

    // Timer Scan
    private static final long SCAN_PERIOD = 10000;

    // Preferences
    private SharedPreferences sharedPreferences;
    private static final String PREF_NAME = "RCDriftPrefs";
    private static final String KEY_THEME = "NightMode";
    private static final String KEY_MODE_CLASSIC = "IsClassicMode";

    // Vibration Settings Keys
    private boolean isVibrationEnabled = true;
    private int vibrationStrength = 1; // 0=Low, 1=Med, 2=High
    private static final String KEY_VIB_ENABLE = "VibEnable";
    private static final String KEY_VIB_STRENGTH = "VibStrength";

    // --- MAPPING KEYS ---
    private static final String KEY_MAP_GAS = "MAP_GAS";
    private static final String KEY_MAP_BRAKE = "MAP_BRAKE";
    private static final String KEY_MAP_BTN_A = "MAP_BTN_A";
    private static final String KEY_MAP_BTN_B = "MAP_BTN_B";
    private static final String KEY_MAP_BTN_X = "MAP_BTN_X";
    private static final String KEY_MAP_BTN_Y = "MAP_BTN_Y";

    // Keys Khusus Classic Command
    private static final String CMD_BTN_A = "CMD_BTN_A";
    private static final String CMD_BTN_B = "CMD_BTN_B";
    private static final String CMD_BTN_X = "CMD_BTN_X";
    private static final String CMD_BTN_Y = "CMD_BTN_Y";

    // Keys Khusus Touch Command (Navigasi Layar)
    private static final String CMD_TOUCH_FWD = "CMD_TOUCH_FWD";
    private static final String CMD_TOUCH_BWD = "CMD_TOUCH_BWD";
    private static final String CMD_TOUCH_LEFT = "CMD_TOUCH_LEFT";
    private static final String CMD_TOUCH_RIGHT = "CMD_TOUCH_RIGHT";

    // Mapping Data
    private Map<String, Integer> buttonMapping = new HashMap<>();
    private Map<String, Integer> axisMapping = new HashMap<>();
    private Map<String, String> commandMapping = new HashMap<>();

    @SuppressLint("ClickableViewAccessibility")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // Load Preferences
        sharedPreferences = getSharedPreferences(PREF_NAME, MODE_PRIVATE);

        // Theme
        boolean isNightMode = sharedPreferences.getBoolean(KEY_THEME, true);
        if (isNightMode) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        }

        // Mode & Vibration
        isClassicMode = sharedPreferences.getBoolean(KEY_MODE_CLASSIC, false);
        isVibrationEnabled = sharedPreferences.getBoolean(KEY_VIB_ENABLE, true);
        vibrationStrength = sharedPreferences.getInt(KEY_VIB_STRENGTH, 1);

        loadButtonMapping();

        setContentView(R.layout.activity_main);

        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);

        // Init Main UI
        txtStatus = findViewById(R.id.txtStatus);
        txtData = findViewById(R.id.txtData);
        drawerLayout = findViewById(R.id.drawerLayout);
        ImageButton btnSettings = findViewById(R.id.btnSettings);

        // Drawer Title Init (Safe way)
        txtSettingsTitle = findViewById(R.id.txtSettingsTitle);

        // Drawer Buttons
        btnTheme = findViewById(R.id.btnTheme);
        updateThemeButtonText();

        btnSwitchMode = findViewById(R.id.btnSwitchMode);
        updateModeButtonText();

        btnShowScanner = findViewById(R.id.btnShowScanner);
        btnMapping = findViewById(R.id.btnMapping);
        btnVibration = findViewById(R.id.btnVibration);

        // Containers
        layoutScannerContainer = findViewById(R.id.layoutScannerContainer);
        layoutMappingContainer = findViewById(R.id.layoutMappingContainer);
        layoutVibrationContainer = findViewById(R.id.layoutVibrationContainer);

        // Vibration UI
        switchVibration = findViewById(R.id.switchVibration);
        seekVibration = findViewById(R.id.seekVibration);
        txtVibLevel = findViewById(R.id.txtVibLevel);
        btnSaveVibration = findViewById(R.id.btnSaveVibration);

        // Set Initial State Vibration UI
        switchVibration.setChecked(isVibrationEnabled);
        seekVibration.setProgress(vibrationStrength);
        updateVibLevelText(vibrationStrength);

        // Visual Buttons
        btnXboxA = findViewById(R.id.xboxA);
        btnXboxB = findViewById(R.id.xboxB);
        btnXboxX = findViewById(R.id.xboxX);
        btnXboxY = findViewById(R.id.xboxY);

        // Setup Scanner UI
        btnStartScan = findViewById(R.id.btnStartScan);
        progressBar = findViewById(R.id.progressBar);
        rvDeviceList = findViewById(R.id.rvDeviceList);
        rvDeviceList.setLayoutManager(new LinearLayoutManager(this));
        deviceAdapter = new DeviceAdapter(deviceList, this::connectToDevice);
        rvDeviceList.setAdapter(deviceAdapter);

        // Setup Mapping List
        listMapping = findViewById(R.id.listMapping);
        setupMappingList();

        BluetoothManager bluetoothManager = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
        bluetoothAdapter = bluetoothManager.getAdapter();

        // --- LISTENERS ---

        btnSettings.setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.END));
        btnTheme.setOnClickListener(v -> toggleTheme());
        btnSwitchMode.setOnClickListener(v -> toggleConnectionMode());

        // LOGIC MENU YANG DIPERBAIKI (Saling Hide/Show)

        // 1. Menu Scanner
        btnShowScanner.setOnClickListener(v -> {
            boolean isOpening = (layoutScannerContainer.getVisibility() == View.GONE);
            toggleMenuSection(layoutScannerContainer, btnShowScanner, "📡  OPEN DEVICE SCANNER", "❌  CLOSE SCANNER", isOpening);
        });

        // 2. Menu Mapping
        btnMapping.setOnClickListener(v -> {
            boolean isOpening = (layoutMappingContainer.getVisibility() == View.GONE);
            toggleMenuSection(layoutMappingContainer, btnMapping, "🎮  BUTTON MAPPING", "❌  CLOSE MAPPING", isOpening);
        });

        // 3. Menu Vibration
        btnVibration.setOnClickListener(v -> {
            boolean isOpening = (layoutVibrationContainer.getVisibility() == View.GONE);
            toggleMenuSection(layoutVibrationContainer, btnVibration, "📳  VIBRATION FEEDBACK", "❌  CLOSE VIBRATION", isOpening);
        });

        // Scanner Action
        btnStartScan.setOnClickListener(v -> {
            if (isConnected) disconnectDevice();
            else startScan();
        });

        // Vibration Action
        seekVibration.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                updateVibLevelText(progress);
                if (fromUser) vibrateHP(true); // Force preview
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnSaveVibration.setOnClickListener(v -> {
            isVibrationEnabled = switchVibration.isChecked();
            vibrationStrength = seekVibration.getProgress();

            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putBoolean(KEY_VIB_ENABLE, isVibrationEnabled);
            editor.putInt(KEY_VIB_STRENGTH, vibrationStrength);
            editor.apply();

            Toast.makeText(this, "Vibration Saved!", Toast.LENGTH_SHORT).show();
            vibrateHP(); // Test

            // Tutup menu otomatis setelah save
            toggleMenuSection(layoutVibrationContainer, btnVibration, "📳  VIBRATION FEEDBACK", "❌  CLOSE VIBRATION", false);
        });

        // Touch Controls (On Screen) with VIBRATION & Custom Commands!
        setupTouchButton(findViewById(R.id.btnForward), 255, 0, true, CMD_TOUCH_FWD);
        setupTouchButton(findViewById(R.id.btnBackward), -255, 0, true, CMD_TOUCH_BWD);
        setupTouchButton(findViewById(R.id.btnLeft), -255, 0, false, CMD_TOUCH_LEFT);
        setupTouchButton(findViewById(R.id.btnRight), 255, 0, false, CMD_TOUCH_RIGHT);

        // Setup Xbox Button On Screen Listeners
        setupXboxOnScreenControls();

        updateDebugText();
        startDataLoop();
    }

    // Fungsi Baru: Menangani Tombol Xbox di Layar
    @SuppressLint("ClickableViewAccessibility")
    private void setupXboxOnScreenControls() {
        View.OnTouchListener xboxTouchListener = (v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                vibrateHP();
                animateButtonPress((Button) v);

                if (isClassicMode) {
                    String cmd = "";
                    int id = v.getId();
                    if (id == R.id.xboxA) cmd = commandMapping.get(CMD_BTN_A);
                    else if (id == R.id.xboxB) cmd = commandMapping.get(CMD_BTN_B);
                    else if (id == R.id.xboxX) cmd = commandMapping.get(CMD_BTN_X);
                    else if (id == R.id.xboxY) cmd = commandMapping.get(CMD_BTN_Y);

                    if (cmd != null && !cmd.isEmpty()) {
                        lastCommand = cmd;
                        dataChanged = true;
                        updateDebugText();
                    }
                }
                // Di Mode BLE, tombol ini visual only (atau bisa ditambah logic lain nanti)
                return true;
            } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                releaseButtonPress((Button) v);
                return true;
            }
            return false;
        };

        btnXboxA.setOnTouchListener(xboxTouchListener);
        btnXboxB.setOnTouchListener(xboxTouchListener);
        btnXboxX.setOnTouchListener(xboxTouchListener);
        btnXboxY.setOnTouchListener(xboxTouchListener);
    }

    // --- FIX LOGIC TOGGLE MENU ---
    // Fungsi ini sekarang mengatur visibilitas SEMUA tombol menu utama
    private void toggleMenuSection(View container, Button triggerButton, String textOpen, String textClose, boolean open) {
        if (open) {
            // BUKA MENU INI
            container.setVisibility(View.VISIBLE);
            triggerButton.setText(textClose);

            // Sembunyikan SEMUA tombol menu utama LAINNYA agar bersih
            txtSettingsTitle.setVisibility(View.GONE);
            btnTheme.setVisibility(View.GONE);
            btnSwitchMode.setVisibility(View.GONE);

            // Sembunyikan tombol pemicu menu lain
            if (triggerButton != btnShowScanner) btnShowScanner.setVisibility(View.GONE);
            if (triggerButton != btnMapping) btnMapping.setVisibility(View.GONE);
            if (triggerButton != btnVibration) btnVibration.setVisibility(View.GONE);

            // Pastikan container lain tertutup (safety)
            if (container != layoutScannerContainer) layoutScannerContainer.setVisibility(View.GONE);
            if (container != layoutMappingContainer) layoutMappingContainer.setVisibility(View.GONE);
            if (container != layoutVibrationContainer) layoutVibrationContainer.setVisibility(View.GONE);

        } else {
            // TUTUP MENU INI (KEMBALI KE MENU UTAMA)
            container.setVisibility(View.GONE);
            triggerButton.setText(textOpen);

            // Munculkan kembali SEMUA tombol menu utama
            txtSettingsTitle.setVisibility(View.VISIBLE);
            btnTheme.setVisibility(View.VISIBLE);
            btnSwitchMode.setVisibility(View.VISIBLE);

            btnShowScanner.setVisibility(View.VISIBLE);
            btnMapping.setVisibility(View.VISIBLE);
            btnVibration.setVisibility(View.VISIBLE);

            // Reset Text tombol lain (just in case)
            btnShowScanner.setText("📡  OPEN DEVICE SCANNER");
            btnMapping.setText("🎮  BUTTON MAPPING");
            btnVibration.setText("📳  VIBRATION FEEDBACK");
        }
    }

    // --- VIBRATION LOGIC ---
    private void updateVibLevelText(int progress) {
        String label = "Medium";
        if (progress == 0) label = "Low";
        else if (progress == 2) label = "High";
        txtVibLevel.setText("Strength: " + label);
    }

    private void vibrateHP() { vibrateHP(false); }

    private void vibrateHP(boolean force) {
        if (!isVibrationEnabled && !force) return;

        if (vibrator != null && vibrator.hasVibrator()) {
            int duration = 50;
            int amplitude = VibrationEffect.DEFAULT_AMPLITUDE;

            if (vibrationStrength == 0) { duration = 30; amplitude = 100; }
            else if (vibrationStrength == 2) { duration = 80; amplitude = 255; }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude));
            } else {
                vibrator.vibrate(duration);
            }
        }
    }

    // --- MODE SWITCH LOGIC ---
    private void updateModeButtonText() {
        if (isClassicMode) {
            btnSwitchMode.setText("🔄 SWITCH TO BLE MODE");
            txtStatus.setText("MODE: CLASSIC (Command)");
        } else {
            btnSwitchMode.setText("🔄 SWITCH TO CLASSIC MODE");
            txtStatus.setText("MODE: BLE (Analog)");
        }
    }

    private void toggleConnectionMode() {
        if (isConnected) disconnectDevice();

        isClassicMode = !isClassicMode;
        sharedPreferences.edit().putBoolean(KEY_MODE_CLASSIC, isClassicMode).apply();

        updateModeButtonText();
        updateDebugText();
        setupMappingList();

        deviceList.clear();
        deviceAdapter.notifyDataSetChanged();

        Toast.makeText(this, "Mode berubah ke: " + (isClassicMode ? "CLASSIC" : "BLE"), Toast.LENGTH_SHORT).show();
    }

    private void updateDebugText() {
        runOnUiThread(() -> {
            if (isClassicMode) {
                txtData.setText("LAST CMD: " + lastCommand);
            } else {
                txtData.setText("GAS: " + throttle + " | BELOK: " + steering);
            }
        });
    }

    // --- MAPPING LOGIC ---
    private void loadButtonMapping() {
        buttonMapping.put(KEY_MAP_BTN_A, sharedPreferences.getInt(KEY_MAP_BTN_A, KeyEvent.KEYCODE_BUTTON_A));
        buttonMapping.put(KEY_MAP_BTN_B, sharedPreferences.getInt(KEY_MAP_BTN_B, KeyEvent.KEYCODE_BUTTON_B));
        buttonMapping.put(KEY_MAP_BTN_X, sharedPreferences.getInt(KEY_MAP_BTN_X, KeyEvent.KEYCODE_BUTTON_X));
        buttonMapping.put(KEY_MAP_BTN_Y, sharedPreferences.getInt(KEY_MAP_BTN_Y, KeyEvent.KEYCODE_BUTTON_Y));

        axisMapping.put(KEY_MAP_GAS, sharedPreferences.getInt(KEY_MAP_GAS, MotionEvent.AXIS_RTRIGGER));
        axisMapping.put(KEY_MAP_BRAKE, sharedPreferences.getInt(KEY_MAP_BRAKE, MotionEvent.AXIS_LTRIGGER));

        commandMapping.put(CMD_BTN_A, sharedPreferences.getString(CMD_BTN_A, "a"));
        commandMapping.put(CMD_BTN_B, sharedPreferences.getString(CMD_BTN_B, "b"));
        commandMapping.put(CMD_BTN_X, sharedPreferences.getString(CMD_BTN_X, "x"));
        commandMapping.put(CMD_BTN_Y, sharedPreferences.getString(CMD_BTN_Y, "y"));

        // Default Command Touch Navigasi
        commandMapping.put(CMD_TOUCH_FWD, sharedPreferences.getString(CMD_TOUCH_FWD, "F"));
        commandMapping.put(CMD_TOUCH_BWD, sharedPreferences.getString(CMD_TOUCH_BWD, "B"));
        commandMapping.put(CMD_TOUCH_LEFT, sharedPreferences.getString(CMD_TOUCH_LEFT, "L"));
        commandMapping.put(CMD_TOUCH_RIGHT, sharedPreferences.getString(CMD_TOUCH_RIGHT, "R"));
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupMappingList() {
        List<MappingItem> items = new ArrayList<>();

        if (isClassicMode) {
            // Mapping Command untuk Mode Klasik (Huruf/Kata)
            items.add(new MappingItem("Touch Forward (Cmd)", commandMapping.get(CMD_TOUCH_FWD), CMD_TOUCH_FWD, false, true));
            items.add(new MappingItem("Touch Backward (Cmd)", commandMapping.get(CMD_TOUCH_BWD), CMD_TOUCH_BWD, false, true));
            items.add(new MappingItem("Touch Left (Cmd)", commandMapping.get(CMD_TOUCH_LEFT), CMD_TOUCH_LEFT, false, true));
            items.add(new MappingItem("Touch Right (Cmd)", commandMapping.get(CMD_TOUCH_RIGHT), CMD_TOUCH_RIGHT, false, true));

            items.add(new MappingItem("Tombol A (Command)", commandMapping.get(CMD_BTN_A), CMD_BTN_A, false, true));
            items.add(new MappingItem("Tombol B (Command)", commandMapping.get(CMD_BTN_B), CMD_BTN_B, false, true));
            items.add(new MappingItem("Tombol X (Command)", commandMapping.get(CMD_BTN_X), CMD_BTN_X, false, true));
            items.add(new MappingItem("Tombol Y (Command)", commandMapping.get(CMD_BTN_Y), CMD_BTN_Y, false, true));
        } else {
            // Mapping Fisik untuk Mode BLE
            items.add(new MappingItem("Gas (Throttle)", getKeyName(axisMapping.get(KEY_MAP_GAS), true), KEY_MAP_GAS, true, false));
            items.add(new MappingItem("Rem (Brake)", getKeyName(axisMapping.get(KEY_MAP_BRAKE), true), KEY_MAP_BRAKE, true, false));
            items.add(new MappingItem("Button A", getKeyName(buttonMapping.get(KEY_MAP_BTN_A), false), KEY_MAP_BTN_A, false, false));
            items.add(new MappingItem("Button B", getKeyName(buttonMapping.get(KEY_MAP_BTN_B), false), KEY_MAP_BTN_B, false, false));
            items.add(new MappingItem("Button X", getKeyName(buttonMapping.get(KEY_MAP_BTN_X), false), KEY_MAP_BTN_X, false, false));
            items.add(new MappingItem("Button Y", getKeyName(buttonMapping.get(KEY_MAP_BTN_Y), false), KEY_MAP_BTN_Y, false, false));
        }

        items.add(new MappingItem("RESET TO DEFAULT", "", "RESET", false, false));

        mappingAdapter = new MappingAdapter(this, items);
        listMapping.setAdapter(mappingAdapter);

        listMapping.setOnItemClickListener((parent, view, position, id) -> {
            MappingItem item = items.get(position);
            if (item.keyId.equals("RESET")) resetMappingToDefault();
            else showMappingDialog(item);
        });
        listMapping.setOnTouchListener((v, event) -> {
            int action = event.getAction();
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    // Disallow ScrollView to intercept touch events.
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    break;

                case MotionEvent.ACTION_UP:
                    // Allow ScrollView to intercept touch events.
                    v.getParent().requestDisallowInterceptTouchEvent(false);
                    break;
            }

            // Handle ListView touch events.
            v.onTouchEvent(event);
            return true;
        });

        rvDeviceList.setOnTouchListener((v, event) -> {
            int action = event.getAction();
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    break;

                case MotionEvent.ACTION_UP:
                    v.getParent().requestDisallowInterceptTouchEvent(false);
                    break;
            }
            v.onTouchEvent(event);
            return true;
        });

    }

    private void showMappingDialog(MappingItem item) {
        isMappingMode = true;
        currentMappingKey = item.keyId;

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Ubah: " + item.label);

        if (isClassicMode && item.isCommandMode) {
            final EditText inputCommand = new EditText(this);
            inputCommand.setHint("Ketik command (contoh: a, on, off)");
            inputCommand.setText(commandMapping.get(item.keyId));

            LinearLayout container = new LinearLayout(this);
            container.setOrientation(LinearLayout.VERTICAL);
            container.setPadding(50, 20, 50, 0);

            TextView txtInstr = new TextView(this);
            // Instruksi beda tergantung apa yg diedit
            if (item.keyId.startsWith("CMD_TOUCH")) {
                txtInstr.setText("Masukkan karakter/kata yang akan dikirim saat tombol layar ditekan.");
            } else {
                txtInstr.setText("1. Masukkan Command Text\n2. (Opsional) Tekan tombol Joystick untuk re-map fisik.");
            }
            txtInstr.setTextColor(Color.GRAY);

            container.addView(txtInstr);
            container.addView(inputCommand);
            builder.setView(container);

            builder.setPositiveButton("Simpan Command", (dialog, which) -> {
                String newCmd = inputCommand.getText().toString();
                if (!newCmd.isEmpty()) {
                    saveCommandMapping(item.keyId, newCmd);
                }
                isMappingMode = false;
                currentMappingKey = null;
            });
        } else {
            builder.setMessage("Tekan tombol atau gerakkan trigger pada joystick sekarang...");
        }

        builder.setNegativeButton("Batal", (dialog, which) -> {
            isMappingMode = false;
            currentMappingKey = null;
            dialog.dismiss();
        });
        builder.setOnCancelListener(dialog -> { isMappingMode = false; currentMappingKey = null; });

        mappingDialog = builder.create();

        mappingDialog.setOnKeyListener((dialog, keyCode, event) -> {
            if (isMappingMode && event.getAction() == KeyEvent.ACTION_DOWN) {
                // Untuk tombol Touch Navigasi, kita gak perlu remap fisik, jadi skip aja
                if (item.keyId.startsWith("CMD_TOUCH")) return false;

                String targetPhysicalKey = item.keyId;
                if (isClassicMode) {
                    if (item.keyId.equals(CMD_BTN_A)) targetPhysicalKey = KEY_MAP_BTN_A;
                    else if (item.keyId.equals(CMD_BTN_B)) targetPhysicalKey = KEY_MAP_BTN_B;
                    else if (item.keyId.equals(CMD_BTN_X)) targetPhysicalKey = KEY_MAP_BTN_X;
                    else if (item.keyId.equals(CMD_BTN_Y)) targetPhysicalKey = KEY_MAP_BTN_Y;
                }

                if (!item.isAxis) {
                    saveButtonMapping(targetPhysicalKey, keyCode);
                    if (!isClassicMode) mappingDialog.dismiss();
                    else Toast.makeText(MainActivity.this, "Tombol Fisik Terdeteksi!", Toast.LENGTH_SHORT).show();
                    return true;
                }
            }
            return false;
        });

        mappingDialog.show();
    }

    private void resetMappingToDefault() {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.remove(KEY_MAP_GAS); editor.remove(KEY_MAP_BRAKE);
        editor.remove(KEY_MAP_BTN_A); editor.remove(KEY_MAP_BTN_B);
        editor.remove(KEY_MAP_BTN_X); editor.remove(KEY_MAP_BTN_Y);
        editor.remove(CMD_BTN_A); editor.remove(CMD_BTN_B);
        editor.remove(CMD_BTN_X); editor.remove(CMD_BTN_Y);
        // Reset Touch Nav
        editor.remove(CMD_TOUCH_FWD); editor.remove(CMD_TOUCH_BWD);
        editor.remove(CMD_TOUCH_LEFT); editor.remove(CMD_TOUCH_RIGHT);

        editor.apply();
        loadButtonMapping();
        setupMappingList();
        Toast.makeText(this, "Reset Default OK", Toast.LENGTH_SHORT).show();
    }

    private void saveButtonMapping(String keyId, int keyCode) {
        buttonMapping.put(keyId, keyCode);
        sharedPreferences.edit().putInt(keyId, keyCode).apply();
        if (!isClassicMode) {
            isMappingMode = false; currentMappingKey = null;
            setupMappingList();
        }
    }

    private void saveCommandMapping(String keyId, String command) {
        commandMapping.put(keyId, command);
        sharedPreferences.edit().putString(keyId, command).apply();
        setupMappingList();
        Toast.makeText(this, "Command Disimpan: " + command, Toast.LENGTH_SHORT).show();
    }

    private void saveAxisMapping(String keyId, int axisCode) {
        axisMapping.put(keyId, axisCode);
        sharedPreferences.edit().putInt(keyId, axisCode).apply();
        isMappingMode = false; currentMappingKey = null;
        setupMappingList();
        if (mappingDialog != null) mappingDialog.dismiss();
        Toast.makeText(this, "Trigger Disimpan!", Toast.LENGTH_SHORT).show();
    }

    private String getKeyName(int code, boolean isAxis) {
        if (isAxis) return MotionEvent.axisToString(code);
        else return KeyEvent.keyCodeToString(code).replace("KEYCODE_BUTTON_", "");
    }

    // --- INPUT HANDLING ---
    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if (isMappingMode && currentMappingKey != null && !isClassicMode) {
            if (currentMappingKey.equals(KEY_MAP_GAS) || currentMappingKey.equals(KEY_MAP_BRAKE)) {
                int[] axes = {MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_GAS, MotionEvent.AXIS_BRAKE, MotionEvent.AXIS_RZ, MotionEvent.AXIS_Z};
                for (int axis : axes) {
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
            if (Math.abs(inputSteer) < 0.1) inputSteer = event.getAxisValue(MotionEvent.AXIS_Z);
            int newSteering = (int) (inputSteer * 255);

            if (Math.abs(newThrottle) < 20) newThrottle = 0;
            if (Math.abs(newSteering) < 20) newSteering = 0;

            if (isClassicMode) {
                String cmd = "S";
                if (newThrottle > 50) cmd = "F";
                else if (newThrottle < -50) cmd = "B";

                if (newSteering > 50) cmd = "R";
                else if (newSteering < -50) cmd = "L";

                if (!cmd.equals(lastCommand)) {
                    lastCommand = cmd;
                    dataChanged = true;
                    updateDebugText();
                }
            } else {
                if (newThrottle != throttle || newSteering != steering) {
                    throttle = newThrottle;
                    steering = newSteering;
                    dataChanged = true;
                    updateDebugText();
                }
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

            String cmdButton = "";

            if (keyCode == buttonMapping.get(KEY_MAP_BTN_A)) {
                animateButtonPress(btnXboxA);
                cmdButton = isClassicMode ? commandMapping.get(CMD_BTN_A) : "";
                vibrateHP(); // GETAR DI SINI (TOMBOL A)
                handled = true;
            } else if (keyCode == buttonMapping.get(KEY_MAP_BTN_B)) {
                animateButtonPress(btnXboxB);
                cmdButton = isClassicMode ? commandMapping.get(CMD_BTN_B) : "";
                vibrateHP(); // GETAR DI SINI (TOMBOL B)
                handled = true;
            } else if (keyCode == buttonMapping.get(KEY_MAP_BTN_X)) {
                animateButtonPress(btnXboxX);
                cmdButton = isClassicMode ? commandMapping.get(CMD_BTN_X) : "";
                vibrateHP(); // GETAR DI SINI (TOMBOL X)
                handled = true;
            } else if (keyCode == buttonMapping.get(KEY_MAP_BTN_Y)) {
                animateButtonPress(btnXboxY);
                cmdButton = isClassicMode ? commandMapping.get(CMD_BTN_Y) : "";
                vibrateHP(); // GETAR DI SINI (TOMBOL Y)
                handled = true;
            }

            if (keyCode == KeyEvent.KEYCODE_BUTTON_START || keyCode == KeyEvent.KEYCODE_BUTTON_SELECT || keyCode == KeyEvent.KEYCODE_MENU) {
                handled = true;
            }

            if (isClassicMode && !cmdButton.isEmpty()) {
                lastCommand = cmdButton;
                dataChanged = true;
                updateDebugText();
            }
        }
        return handled || super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if ((event.getSource() & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) {
            if (keyCode == buttonMapping.get(KEY_MAP_BTN_A)) { releaseButtonPress(btnXboxA); return true; }
            if (keyCode == buttonMapping.get(KEY_MAP_BTN_B)) { releaseButtonPress(btnXboxB); return true; }
            if (keyCode == buttonMapping.get(KEY_MAP_BTN_X)) { releaseButtonPress(btnXboxX); return true; }
            if (keyCode == buttonMapping.get(KEY_MAP_BTN_Y)) { releaseButtonPress(btnXboxY); return true; }
        }
        return super.onKeyUp(keyCode, event);
    }

    private void animateButtonPress(Button btn) { if(btn!=null) { btn.setPressed(true); btn.animate().scaleX(0.9f).scaleY(0.9f).setDuration(50).start(); } }
    private void releaseButtonPress(Button btn) { if(btn!=null) { btn.setPressed(false); btn.animate().scaleX(1f).scaleY(1f).setDuration(50).start(); } }

    @SuppressLint("MissingPermission")
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (bluetoothGatt != null) {
            bluetoothGatt.disconnect();
            bluetoothGatt.close();
            bluetoothGatt = null;
        }
    }

    private void updateThemeButtonText() {
        boolean isNight = sharedPreferences.getBoolean(KEY_THEME, true);
        btnTheme.setText(isNight ? "☀️ SWITCH TO DAY MODE" : "🌙 SWITCH TO NIGHT MODE");
    }

    private void toggleTheme() {
        boolean isNight = sharedPreferences.getBoolean(KEY_THEME, true);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        if (isNight) { AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO); editor.putBoolean(KEY_THEME, false); }
        else { AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES); editor.putBoolean(KEY_THEME, true); }
        editor.apply();
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupTouchButton(View view, int value, int neutral, boolean isThrottle, String commandKey) {
        view.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                vibrateHP();
                if (isThrottle) throttle = value; else steering = value;

                if (isClassicMode) {
                    // Ambil command dari mapping yang sudah diload
                    lastCommand = commandMapping.get(commandKey);
                }

                dataChanged = true;
                v.setPressed(true);
            } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                if (isThrottle) throttle = neutral; else steering = neutral;
                if (isClassicMode) lastCommand = "S";
                dataChanged = true;
                v.setPressed(false);
            }
            updateDebugText();
            return true;
        });
    }

    private void startDataLoop() {
        dataHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isConnected && dataChanged) {
                    sendDataToESP32();
                    dataChanged = false; // Reset flag
                }
                dataHandler.postDelayed(this, 50);
            }
        }, 50);
    }

    @SuppressLint("MissingPermission")
    private void startScan() {
        if (!hasPermissions()) { requestPermissions(); return; }
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled()) { Toast.makeText(this, "Nyalakan Bluetooth!", Toast.LENGTH_SHORT).show(); return; }

        deviceList.clear();
        deviceAdapter.notifyDataSetChanged();

        bluetoothLeScanner = bluetoothAdapter.getBluetoothLeScanner();
        if (bluetoothLeScanner != null) {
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
    }

    @SuppressLint("MissingPermission")
    private void disconnectDevice() {
        if (bluetoothGatt != null) bluetoothGatt.disconnect();
    }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override @SuppressLint("MissingPermission")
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
        @Override public void onBatchScanResults(List<ScanResult> results) {
            super.onBatchScanResults(results);
            for (ScanResult result : results) { runOnUiThread(() -> { if (!containsDevice(result.getDevice())) { deviceList.add(result.getDevice()); deviceAdapter.notifyItemInserted(deviceList.size() - 1); } }); }
        }
    };

    private boolean containsDevice(BluetoothDevice device) {
        for (BluetoothDevice d : deviceList) { if (d.getAddress().equals(device.getAddress())) return true; }
        return false;
    }

    @SuppressLint("MissingPermission")
    private void connectToDevice(BluetoothDevice device) {
        if (isScanning && bluetoothLeScanner != null) {
            bluetoothLeScanner.stopScan(scanCallback);
            isScanning = false;
        }
        txtStatus.setText("CONNECTING...");
        if (bluetoothGatt != null) { bluetoothGatt.disconnect(); bluetoothGatt.close(); bluetoothGatt = null; }

        bluetoothGatt = device.connectGatt(this, false, gattCallback);

        // RESET MENU SAAT KONEK (TUTUP SCANNER)
        drawerLayout.closeDrawer(GravityCompat.END);

        // Panggil toggleMenuSection dengan 'false' untuk reset tampilan menu
        toggleMenuSection(layoutScannerContainer, btnShowScanner, "📡  OPEN DEVICE SCANNER", "", false);
    }

    private final BluetoothGattCallback gattCallback = new BluetoothGattCallback() {
        @Override @SuppressLint("MissingPermission")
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
                    if (!gatt.requestMtu(512)) gatt.discoverServices();
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    runOnUiThread(() -> {
                        isConnected = false;
                        txtStatus.setText("DISCONNECTED");
                        txtStatus.setTextColor(Color.RED);
                        btnStartScan.setText("MENCARI...");
                        btnStartScan.setBackgroundTintList(ContextCompat.getColorStateList(MainActivity.this, R.color.teal_700));
                        btnStartScan.setEnabled(true);
                    });
                    gatt.close(); if (bluetoothGatt == gatt) bluetoothGatt = null;
                }
            } else {
                runOnUiThread(() -> { txtStatus.setText("CONN ERROR: " + status); txtStatus.setTextColor(Color.RED); isConnected = false; });
                gatt.close(); if (bluetoothGatt == gatt) bluetoothGatt = null;
            }
        }
        @Override @SuppressLint("MissingPermission")
        public void onMtuChanged(BluetoothGatt gatt, int mtu, int status) { gatt.discoverServices(); }
        @Override @SuppressLint("MissingPermission")
        public void onServicesDiscovered(BluetoothGatt gatt, int status) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                BluetoothGattService service = gatt.getService(SERVICE_UUID);
                if (service != null) {
                    rxCharacteristic = service.getCharacteristic(RX_CHAR_UUID);
                    BluetoothGattCharacteristic txCharacteristic = service.getCharacteristic(TX_CHAR_UUID);
                    if (rxCharacteristic != null && txCharacteristic != null) {
                        gatt.setCharacteristicNotification(txCharacteristic, true);
                        BluetoothGattDescriptor descriptor = txCharacteristic.getDescriptor(CCCD_UUID);
                        if (descriptor != null) { descriptor.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE); gatt.writeDescriptor(descriptor); }
                        runOnUiThread(() -> { txtStatus.setText("CONNECTED (READY!)"); txtStatus.setTextColor(Color.GREEN); });
                    }
                }
            }
        }
    };

    @SuppressLint("MissingPermission")
    private void sendDataToESP32() {
        if (isClassicMode) {
            if (bluetoothGatt != null && rxCharacteristic != null) {
                rxCharacteristic.setValue(lastCommand.getBytes());
                bluetoothGatt.writeCharacteristic(rxCharacteristic);
            }
        } else {
            if (bluetoothGatt != null && rxCharacteristic != null) {
                String value = throttle + "," + steering;
                rxCharacteristic.setValue(value.getBytes());
                bluetoothGatt.writeCharacteristic(rxCharacteristic);
            }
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
            ActivityCompat.requestPermissions(this, new String[]{ Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT }, 1);
        } else {
            ActivityCompat.requestPermissions(this, new String[]{ Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION }, 1);
        }
    }

    static class DeviceAdapter extends RecyclerView.Adapter<DeviceAdapter.ViewHolder> {
        private List<BluetoothDevice> devices;
        private OnItemClickListener listener;
        public interface OnItemClickListener { void onItemClick(BluetoothDevice device); }
        public DeviceAdapter(List<BluetoothDevice> devices, OnItemClickListener listener) { this.devices = devices; this.listener = listener; }
        @NonNull @Override public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_device, parent, false);
            return new ViewHolder(view);
        }
        @Override @SuppressLint("MissingPermission") public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            BluetoothDevice device = devices.get(position);
            String name = device.getName();
            Context context = holder.itemView.getContext();
            if (name != null && name.length() > 0) { holder.txtName.setText(name); holder.txtName.setTextColor(ContextCompat.getColor(context, R.color.text_primary)); }
            else { holder.txtName.setText("Unknown Device"); holder.txtName.setTextColor(Color.GRAY); }
            holder.txtMac.setText(device.getAddress());
            holder.txtType.setText(device.getType() == BluetoothDevice.DEVICE_TYPE_LE ? "BLE" : "BT");
            holder.itemView.setOnClickListener(v -> listener.onItemClick(device));
        }
        @Override public int getItemCount() { return devices.size(); }
        class ViewHolder extends RecyclerView.ViewHolder {
            TextView txtName, txtMac, txtType;
            ViewHolder(View itemView) { super(itemView); txtName = itemView.findViewById(R.id.deviceName); txtMac = itemView.findViewById(R.id.deviceMac); txtType = itemView.findViewById(R.id.deviceType); }
        }
    }

    static class MappingAdapter extends ArrayAdapter<MappingItem> {
        public MappingAdapter(Context context, List<MappingItem> items) { super(context, 0, items); }
        @NonNull @Override public View getView(int position, View convertView, @NonNull ViewGroup parent) {
            if (convertView == null) convertView = LayoutInflater.from(getContext()).inflate(R.layout.item_mapping, parent, false);
            MappingItem item = getItem(position);
            TextView txtLabel = convertView.findViewById(R.id.txtMapLabel);
            TextView txtValue = convertView.findViewById(R.id.txtMapValue);
            if (item != null) {
                txtLabel.setText(item.label);
                if (item.isCommandMode) {
                    txtValue.setText("Cmd: " + item.currentKeyName);
                } else if (item.keyId.equals("RESET")) {
                    txtValue.setText("");
                } else {
                    txtValue.setText(item.currentKeyName);
                }

                if (item.keyId.equals("RESET")) { txtLabel.setTextColor(Color.RED); txtLabel.setGravity(android.view.Gravity.CENTER); }
                else { txtLabel.setTextColor(ContextCompat.getColor(getContext(), R.color.text_primary)); txtLabel.setGravity(android.view.Gravity.START); }
            }
            return convertView;
        }
    }

    static class MappingItem {
        String label, currentKeyName, keyId;
        boolean isAxis, isCommandMode;
        MappingItem(String label, String currentKeyName, String keyId, boolean isAxis, boolean isCommandMode) {
            this.label = label; this.currentKeyName = currentKeyName; this.keyId = keyId;
            this.isAxis = isAxis; this.isCommandMode = isCommandMode;
        }
    }
}