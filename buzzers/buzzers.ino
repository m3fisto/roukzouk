#include <BleKeyboard.h>

// --- Pin Definitions for ESP32-C3 ---
const int buttonTeam1 = 0; // A
const int buttonTeam2 = 1; // L
const int buttonTeam3 = 4; // G
const int buttonTeam4 = 5; // Y
const int buttonTeam5 = 10; // B
const int buttonReset = 3;
const int buttonX = 2; // X
const int buttonNext = 6; //arrow right
const int buttonEnter = 7; // Enter

// --- Bluetooth Keyboard Setup ---
BleKeyboard bleKeyboard("Buzzer", "Santa", 100);

bool isLocked = false;
bool wasConnected = false;

void setup() {
  Serial.begin(115200);

  // Initialize Pins
  pinMode(buttonTeam1, INPUT_PULLUP);
  pinMode(buttonTeam2, INPUT_PULLUP);
  pinMode(buttonTeam3, INPUT_PULLUP);
  pinMode(buttonTeam4, INPUT_PULLUP);
  pinMode(buttonTeam5, INPUT_PULLUP);
  pinMode(buttonReset, INPUT_PULLUP);
  pinMode(buttonX, INPUT_PULLUP);
  pinMode(buttonNext, INPUT_PULLUP);
  pinMode(buttonEnter, INPUT_PULLUP);

  Serial.println("Starting BLE Keyboard...");
  bleKeyboard.begin();
}

void loop() {
  if (bleKeyboard.isConnected()) {
    if (!wasConnected) {
      Serial.println("BLE Connected! Ready for game.");
      wasConnected = true;
    }

    // --- Physical X: Wrong answer ---
    if (digitalRead(buttonX) == LOW) {
      if (isLocked) {
        isLocked = false;
      }
      bleKeyboard.write('x');
      Serial.println("X button pressed -> Sent 'x' and reset buzzer lock");
      delay(300);
    }

    // Next question button, independent of buzzer lock.
    if (digitalRead(buttonNext) == LOW) {
      bleKeyboard.write(KEY_RIGHT_ARROW);
      Serial.println("Next question pressed -> Sent Right Arrow");
      delay(350); // Debounce
    }

    // Enter button, independent of buzzer lock.
    if (digitalRead(buttonEnter) == LOW) {
      bleKeyboard.write(KEY_RETURN);
      Serial.println("Enter button pressed -> Sent Enter");
      delay(350); // Debounce
    }

    // PHASE 1: System is free. Wait for a team to press.
    if (!isLocked) {
      if (digitalRead(buttonTeam1) == LOW) {
        isLocked = true;
        bleKeyboard.write('a');
        Serial.println("Team 1 pressed -> Sent 'a'");
        delay(300); // Debounce
      }
      else if (digitalRead(buttonTeam2) == LOW) {
        isLocked = true;
        bleKeyboard.write('l');
        Serial.println("Team 2 pressed -> Sent 'l'");
        delay(300); // Debounce
      }
      else if (digitalRead(buttonTeam3) == LOW) {
        isLocked = true;
        bleKeyboard.write('g');
        Serial.println("Team 3 pressed -> Sent 'g'");
        delay(300); // Debounce
      }
      else if (digitalRead(buttonTeam4) == LOW) {
        isLocked = true;
        bleKeyboard.write('y');
        Serial.println("Team 4 pressed -> Sent 'y'");
        delay(300); // Debounce
      }
      else if (digitalRead(buttonTeam5) == LOW) {
        isLocked = true;
        bleKeyboard.write('b');
        Serial.println("Team 5 pressed -> Sent 'b'");
        delay(300); // Debounce
      }
    }

    // PHASE 2: System is locked. Wait for the host to reset.
    else {
      if (digitalRead(buttonReset) == LOW) {
        isLocked = false;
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