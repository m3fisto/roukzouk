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
bool waitingForPlayerRelease = true;

const unsigned long debounceMs = 30;
const int playerButtonCount = 5;

enum ButtonIndex {
  team1Index, team2Index, team3Index, team4Index, team5Index,
  resetIndex, wrongIndex, nextIndex, enterIndex, buttonCount
};

struct DebouncedButton {
  int pin;
  int rawState;
  int stableState;
  unsigned long lastChange;
  bool pressed;

  DebouncedButton(int inputPin)
    : pin(inputPin), rawState(HIGH), stableState(HIGH),
      lastChange(0), pressed(false) {}

  void update(unsigned long now) {
    pressed = false;
    const int reading = digitalRead(pin);
    if (reading != rawState) {
      rawState = reading;
      lastChange = now;
    }
    if (now - lastChange >= debounceMs && stableState != rawState) {
      stableState = rawState;
      pressed = stableState == LOW;
    }
  }

  bool isReleased(unsigned long now) const {
    return rawState == HIGH && stableState == HIGH &&
           now - lastChange >= debounceMs;
  }
};

DebouncedButton buttons[] = {
  buttonTeam1, buttonTeam2, buttonTeam3, buttonTeam4, buttonTeam5,
  buttonReset, buttonX, buttonNext, buttonEnter
};
const char playerKeys[] = {'a', 'l', 'g', 'y', 'b'};

void setup() {
  Serial.begin(115200);

  // Initialize Pins
  for (int i = 0; i < buttonCount; ++i) {
    pinMode(buttons[i].pin, INPUT_PULLUP);
  }

  Serial.println("Starting BLE Keyboard...");
  bleKeyboard.begin();
}

void loop() {
  const unsigned long now = millis();
  for (int i = 0; i < buttonCount; ++i) {
    buttons[i].update(now);
  }

  if (bleKeyboard.isConnected()) {
    if (!wasConnected) {
      Serial.println("BLE Connected! Ready for game.");
      wasConnected = true;
      waitingForPlayerRelease = true;
      return;
    }

    if (buttons[resetIndex].pressed) {
      isLocked = false;
      waitingForPlayerRelease = true;
      bleKeyboard.write(' ');
      Serial.println("Reset pressed -> Sent 'Space'");
    }

    if (buttons[wrongIndex].pressed) {
      isLocked = false;
      waitingForPlayerRelease = true;
      bleKeyboard.write('x');
      Serial.println("X button pressed -> Sent 'x' and reset buzzer lock");
    }

    // Next question button, independent of buzzer lock.
    if (buttons[nextIndex].pressed) {
      bleKeyboard.write(KEY_RIGHT_ARROW);
      Serial.println("Next question pressed -> Sent Right Arrow");
    }

    // Enter button, independent of buzzer lock.
    if (buttons[enterIndex].pressed) {
      bleKeyboard.write(KEY_RETURN);
      Serial.println("Enter button pressed -> Sent Enter");
    }

    // Discard player edges until every input has been stably released.
    if (waitingForPlayerRelease) {
      bool allReleased = true;
      for (int i = 0; i < playerButtonCount; ++i) {
        if (!buttons[i].isReleased(now)) {
          allReleased = false;
        }
      }
      waitingForPlayerRelease = !allReleased;
      return;
    }

    if (!isLocked) {
      for (int i = 0; i < playerButtonCount; ++i) {
        if (buttons[i].pressed) {
          isLocked = true;
          bleKeyboard.write(playerKeys[i]);
          Serial.print("Team ");
          Serial.print(i + 1);
          Serial.print(" pressed -> Sent '");
          Serial.print(playerKeys[i]);
          Serial.println("'");
          break;
        }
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