# 🏎️ RC Drift ESP32 - VeloLux Edition

Proyek modifikasi mobil RC Drift skala 1:10 menjadi pintar menggunakan ESP32 dan dikendalikan lewat smartphone Android melalui Bluetooth Low Energy (BLE). Mendukung kontrol analog yang halus dan penggunaan Gamepad (Rexus Daxa Asteria) via USB OTG.

## 🌟 Fitur Utama
- **BLE Connection**: Koneksi modern, hemat baterai, dan rendah latency.
- **Analog Control**: Gas dan setir yang presisi (bisa pelan/kencang).
- **Haptic Feedback**: Getaran pada smartphone saat menekan tombol kontrol.
- **Gamepad Mapping**: Main pakai stik Rexus Daxa Asteria dengan tombol yang bisa diatur (Mapping).
- **Dual Mode UI**: Mendukung tampilan Night Mode dan Day Mode.

## 🛠️ Daftar Komponen (Hardware)
- ESP32 DevKit V1
- Motor Driver L298N (Besar)
- Sasis RC Drift 1:10 (4WD dengan 2 motor DC)
- Baterai 9.6V (Rekomendasi Li-ion 18650 x2 atau x3)
- Kabel OTG (Untuk Gamepad ke HP)

## 🔌 Skema Rangkaian (Wiring)

### 1. Jalur Power
- Baterai (+) -> Terminal 12V L298N.
- Baterai (-) -> Terminal GND L298N.
- GND L298N -> Pin GND ESP32 (Wajib terhubung/Common Ground).
- 5V L298N -> Pin VIN ESP32 (Untuk menyalakan board).

### 2. Jalur Kontrol (L298N ke ESP32)
*Cabut Jumper ENA dan ENB pada modul L298N.*

| Pin L298N | Pin ESP32 | Fungsi |
|-----------|-----------|--------|
| ENA       | GPIO 13   | Kecepatan Motor A (PWM) |
| IN1       | GPIO 12   | Arah Motor A (Maju) |
| IN2       | GPIO 14   | Arah Motor A (Mundur) |
| ENB       | GPIO 25   | Kecepatan Motor B (PWM) |
| IN3       | GPIO 26   | Arah Motor B (Kiri) |
| IN4       | GPIO 27   | Arah Motor B (Kanan) |

## 📡 Konfigurasi Bluetooth (UUID)
Pastikan UUID pada kodingan ESP32 dan Android sesuai:
- **Service UUID**: `e1821f7b-a4cb-4a1a-9940-229568cbfb66`
- **RX Characteristic**: `dcab7712-68c4-4083-8856-93ef18642369` (Write)
- **TX Characteristic**: `5c20bd0f-856b-4375-bd25-d58b15b81928` (Notify)

## 🚀 Cara Instalasi

### 1. ESP32 (Arduino IDE)
1. Install board manager ESP32.
2. Upload file `RCESP.ino`.
3. Pastikan Baudrate Serial Monitor diset ke `115200`.

### 2. Android (Android Studio)
1. Pastikan izin `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`, dan `ACCESS_FINE_LOCATION` diberikan.
2. Build dan install APK ke smartphone.

### 3. Cara Pairing
1. Hidupkan mobil (LED ESP32 akan kedip pelan).
2. Buka aplikasi, masuk ke **Settings** -> **Open Device Scanner**.
3. Scan dan pilih **"RCESP_REP"**.
4. Jika sukses, status berubah jadi **CONNECTED (READY!)**.

## 📱 Kompatibilitas Android
Aplikasi ini mendukung perangkat Android dengan spesifikasi:
- **Minimum SDK**: 28 (Android 9.0 Pie)
- **Konektivitas**: Izin Bluetooth & Lokasi (GPS)

## 📦 Aplikasi Contoh (Ready-to-Use)
Jika Anda tidak ingin melakukan build dari source code, Anda dapat mengunduh aplikasi yang sudah jadi:
- **[Download RCESP Sample App (APK)](Android/RCESP/app-release.apk)** *(Pastikan file sudah tersedia di direktori tersebut)*

## ⚠️ Troubleshooting
- **Tidak Menemukan Device**: Pastikan GPS/Lokasi dan Bluetooth pada HP sudah aktif sebelum melakukan scan.
- **Konek tapi Gak Jalan**: Cek apakah jumper ENA/ENB sudah dilepas dan kabel GND sudah terhubung bersama.
- **Aplikasi Crash**: Cek perizinan (Permissions) di pengaturan aplikasi HP kamu.
- **Versi Terlalu Rendah**: Pastikan Android Anda versi 9.0 (SDK 28) atau di atasnya.

---
Dibuat oleh **Zhogia** untuk User - Project RCESP 2025
