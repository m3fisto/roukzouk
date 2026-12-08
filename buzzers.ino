#include <BleKeyboard.h>

// --- Pin Definitions for ESP32-C3 ---
const int buttonTeam1 = 0; // A
const int buttonTeam2 = 1; // L
const int buttonTeam3 = 4; // G
const int buttonTeam4 = 5; // Y
const int buttonReset = 3;
const int buttonX = 2; // X

const int ledTeam1 = 6;
const int ledTeam2 = 7;
const int ledTeam3 = 8;
const int ledTeam4 = 10;

// --- Bluetooth Keyboard Setup ---
BleKeyboard bleKeyboard("Christmas Buzzer", "Santa", 100);

bool isLocked = false;
bool wasConnected = false;

void setup() {
  Serial.begin(115200);

  // Initialize Pins
  pinMode(buttonTeam1, INPUT_PULLUP);
  pinMode(buttonTeam2, INPUT_PULLUP);
  pinMode(buttonTeam3, INPUT_PULLUP);
  pinMode(buttonTeam4, INPUT_PULLUP);
  pinMode(buttonReset, INPUT_PULLUP);
  pinMode(buttonX, INPUT_PULLUP);

  pinMode(ledTeam1, OUTPUT);
  pinMode(ledTeam2, OUTPUT);
  pinMode(ledTeam3, OUTPUT);
  pinMode(ledTeam4, OUTPUT);

  digitalWrite(ledTeam1, LOW);
  digitalWrite(ledTeam2, LOW);
  digitalWrite(ledTeam3, LOW);
  digitalWrite(ledTeam4, LOW);

  Serial.println("Starting BLE Keyboard...");
  bleKeyboard.begin();
}

void loop() {
  if (bleKeyboard.isConnected()) {
    if (!wasConnected) {
      Serial.println("BLE Connected! Ready for game.");
      wasConnected = true;
    }

    // The X button works outside the team buzzer lock state.
    if (digitalRead(buttonX) == LOW) {
      bleKeyboard.write('x');
      Serial.println("X button pressed -> Sent 'x'");
      delay(300); // Debounce
    }

    // PHASE 1: System is free. Wait for a team to press.
    if (!isLocked) {
      if (digitalRead(buttonTeam1) == LOW) {
        isLocked = true;
        digitalWrite(ledTeam1, HIGH);
        bleKeyboard.write('a');
        Serial.println("Team 1 pressed -> Sent 'a'");
        delay(300); // Debounce
      }
      else if (digitalRead(buttonTeam2) == LOW) {
        isLocked = true;
        digitalWrite(ledTeam2, HIGH);
        bleKeyboard.write('l');
        Serial.println("Team 2 pressed -> Sent 'l'");
        delay(300); // Debounce
      }
      else if (digitalRead(buttonTeam3) == LOW) {
        isLocked = true;
        digitalWrite(ledTeam3, HIGH);
        bleKeyboard.write('g');
        Serial.println("Team 3 pressed -> Sent 'g'");
        delay(300); // Debounce
      }
      else if (digitalRead(buttonTeam4) == LOW) {
        isLocked = true;
        digitalWrite(ledTeam4, HIGH);
        bleKeyboard.write('y');
        Serial.println("Team 4 pressed -> Sent 'y'");
        delay(300); // Debounce
      }
    }

    // PHASE 2: System is locked. Wait for the host to reset.
    else {
      if (digitalRead(buttonReset) == LOW) {
        isLocked = false;
        digitalWrite(ledTeam1, LOW);
        digitalWrite(ledTeam2, LOW);
        digitalWrite(ledTeam3, LOW);
        digitalWrite(ledTeam4, LOW);
        bleKeyboard.write(' '); // Send Space to reset the HTML game
        Serial.println("Reset pressed -> Sent 'Space'");
        delay(300); // Debounce
      }
    }
  }
  else {
    if (wasConnected) {
      Serial.println("BLE Disconnected. Waiting for pairing...");
      wasConnected = false;
    }
  }
}