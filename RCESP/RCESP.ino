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
 * * Copyright (c) 2025 Zhogia
 * * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 * * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 * * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 * ---------------------------------------------------------
 */

#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <BLE2902.h> 

const int LED_PIN = 2; 

const int ENA = 13; 
const int IN1 = 12; 
const int IN2 = 14; 

const int ENB = 25; 
const int IN3 = 26; 
const int IN4 = 27; 

//UUID (SAMA PERSIS DENGAN ANDROID)
#define SERVICE_UUID           "e1821f7b-a4cb-4a1a-9940-229568cbfb66"
#define RX_CHARACTERISTIC_UUID "dcab7712-68c4-4083-8856-93ef18642369" //HP Nulis ke sini (Write)
#define TX_CHARACTERISTIC_UUID "5c20bd0f-856b-4375-bd25-d58b15b81928" //ESP32 Lapor ke HP (Notify)

BLEServer* pServer = NULL;
BLECharacteristic* pTxCharacteristic = NULL;
bool deviceConnected = false;
bool oldDeviceConnected = false;

int throttle = 0;
int steering = 0;

unsigned long lastBlinkTime = 0;
unsigned long lastDataTime = 0;
int ledState = LOW;
const int BLINK_SLOW = 500; 
const int BLINK_FAST = 50;  

const int freq = 30000;
const int pwmChannelA = 0;
const int pwmChannelB = 1;
const int resolution = 8;

void gerakkanMobil(int gas, int belok);
void stopCar();

class MyServerCallbacks: public BLEServerCallbacks {
    void onConnect(BLEServer* pServer) {
      deviceConnected = true;
      Serial.println("Hape Konek Bos! Siap Gasss!");
    };

    void onDisconnect(BLEServer* pServer) {
      deviceConnected = false;
      Serial.println("Yah, putus... Nunggu koneksi lagi.");
      stopCar(); 
    }
};

class MyCallbacks: public BLECharacteristicCallbacks {
    void onWrite(BLECharacteristic *pCharacteristic) {
      String rxValue = pCharacteristic->getValue().c_str(); 

      if (rxValue.length() > 0) {
        lastDataTime = millis(); 
        
        int commaIndex = rxValue.indexOf(',');
        
        if (commaIndex != -1) {
          String throttleStr = rxValue.substring(0, commaIndex);
          String steeringStr = rxValue.substring(commaIndex + 1);
          
          throttle = throttleStr.toInt();
          steering = steeringStr.toInt();
          
          gerakkanMobil(throttle, steering);
        }
      }
    }
};

void setup() {
  Serial.begin(115200);

  pinMode(LED_PIN, OUTPUT);
  pinMode(IN1, OUTPUT); pinMode(IN2, OUTPUT);
  pinMode(IN3, OUTPUT); pinMode(IN4, OUTPUT);

  ledcAttachChannel(ENA, freq, resolution, pwmChannelA); 
  ledcAttachChannel(ENB, freq, resolution, pwmChannelB);

  BLEDevice::init("RCESP_REP"); 
  pServer = BLEDevice::createServer();
  pServer->setCallbacks(new MyServerCallbacks());

  BLEService *pService = pServer->createService(SERVICE_UUID);

  pTxCharacteristic = pService->createCharacteristic(
                        TX_CHARACTERISTIC_UUID,
                        BLECharacteristic::PROPERTY_NOTIFY
                      );
  pTxCharacteristic->addDescriptor(new BLE2902());

  BLECharacteristic *pRxCharacteristic = pService->createCharacteristic(
                                           RX_CHARACTERISTIC_UUID,
                                           BLECharacteristic::PROPERTY_WRITE | BLECharacteristic::PROPERTY_WRITE_NR
                                         );
  pRxCharacteristic->setCallbacks(new MyCallbacks());

  pService->start();
  
  BLEAdvertising *pAdvertising = BLEDevice::getAdvertising();
  pAdvertising->addServiceUUID(SERVICE_UUID);
  pAdvertising->setScanResponse(true);
  pAdvertising->setMinPreferred(0x06); 
  pAdvertising->setMinPreferred(0x12);
  BLEDevice::startAdvertising();
  
}

void loop() {
  unsigned long currentMillis = millis();

  if (!deviceConnected) {
    if (currentMillis - lastBlinkTime >= BLINK_SLOW) {
      lastBlinkTime = currentMillis;
      ledState = (ledState == LOW) ? HIGH : LOW;
      digitalWrite(LED_PIN, ledState);
    }
  } else {
    if (currentMillis - lastDataTime < 200) {
      if (currentMillis - lastBlinkTime >= BLINK_FAST) {
        lastBlinkTime = currentMillis;
        ledState = (ledState == LOW) ? HIGH : LOW;
        digitalWrite(LED_PIN, ledState);
      }
    } else {
      digitalWrite(LED_PIN, HIGH);
    }
  }

  if (!deviceConnected && oldDeviceConnected) {
      delay(500); 
      pServer->startAdvertising(); 
      Serial.println("Mulai advertising lagi...");
      oldDeviceConnected = deviceConnected;
  }
  if (deviceConnected && !oldDeviceConnected) {
      oldDeviceConnected = deviceConnected;
  }
}

void gerakkanMobil(int gas, int belok) {
  if (gas > 0) {
    digitalWrite(IN1, HIGH); digitalWrite(IN2, LOW);
  } else if (gas < 0) {
    digitalWrite(IN1, LOW); digitalWrite(IN2, HIGH);
    gas = gas * -1; 
  } else {
    digitalWrite(IN1, LOW); digitalWrite(IN2, LOW);
  }
  if (gas > 255) gas = 255;
  ledcWrite(ENA, gas);

  if (belok > 0) {
    digitalWrite(IN3, HIGH); digitalWrite(IN4, LOW);
  } else if (belok < 0) {
    digitalWrite(IN3, LOW); digitalWrite(IN4, HIGH);
    belok = belok * -1; 
  } else {
    digitalWrite(IN3, LOW); digitalWrite(IN4, LOW);
  }
  if (belok > 255) belok = 255;
  ledcWrite(ENB, belok);
}

void stopCar() {
  digitalWrite(IN1, LOW); digitalWrite(IN2, LOW);
  digitalWrite(IN3, LOW); digitalWrite(IN4, LOW);
  ledcWrite(ENA, 0); ledcWrite(ENB, 0);
}