package com.sevenity.rcesp;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class SetupActivity extends AppCompatActivity {

    private SharedPreferences sharedPreferences;
    private static final String PREF_NAME = "RCDriftPrefs";
    private static final String KEY_BT_MODE = "BluetoothMode"; // BLE or CLASSIC
    private static final String KEY_SETUP_DONE = "SetupDone";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_setup);

        sharedPreferences = getSharedPreferences(PREF_NAME, MODE_PRIVATE);

        // ID ini HARUS SAMA dengan yang ada di activity_setup.xml
        LinearLayout cardBle = findViewById(R.id.cardBle);
        LinearLayout cardClassic = findViewById(R.id.cardClassic);
        Button btnFinish = findViewById(R.id.btnFinishSetup);
        TextView txtSelectionHint = findViewById(R.id.txtSelectionHint);

        final String[] selectedMode = {""};

        cardBle.setOnClickListener(v -> {
            selectedMode[0] = "BLE";

            // Visual Feedback: BLE Selected
            cardBle.setBackgroundResource(R.drawable.bg_card_selected);
            cardClassic.setBackgroundResource(R.drawable.bg_card_default);

            btnFinish.setVisibility(View.VISIBLE);
            txtSelectionHint.setText("Mode terpilih: Bluetooth Low Energy (BLE)");
            txtSelectionHint.setTextColor(getColor(R.color.teal_700));
        });

        cardClassic.setOnClickListener(v -> {
            selectedMode[0] = "CLASSIC";

            // Visual Feedback: Classic Selected
            cardClassic.setBackgroundResource(R.drawable.bg_card_selected);
            cardBle.setBackgroundResource(R.drawable.bg_card_default);

            btnFinish.setVisibility(View.VISIBLE);
            txtSelectionHint.setText("Mode terpilih: Bluetooth Classic (HC-05/06)");
            txtSelectionHint.setTextColor(getColor(R.color.teal_700));
        });

        btnFinish.setOnClickListener(v -> {
            // Simpan Pilihan User
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putString(KEY_BT_MODE, selectedMode[0]);
            editor.putBoolean(KEY_SETUP_DONE, true);
            editor.apply();

            // Pindah ke MainActivity (Landscape)
            Intent intent = new Intent(SetupActivity.this, MainActivity.class);
            startActivity(intent);
            finish(); // Tutup SetupActivity agar tidak bisa kembali kesini dengan tombol Back
        });
    }
}