#include <BleKeyboard.h>

// ESP32-C3 BLE keyboard with 10 buttons. Each press sends one key.
// Which team buzzed first is decided by the game page, not here.

const unsigned long debounceMs = 30;

struct KeyButton {
  int pin;
  uint8_t key;
  const char *label;
  int rawState;
  int stableState;
  unsigned long lastChange;

  KeyButton(int inputPin, uint8_t sentKey, const char *name)
    : pin(inputPin), key(sentKey), label(name),
      rawState(HIGH), stableState(HIGH), lastChange(0) {}

  // True once per debounced press (HIGH -> LOW, INPUT_PULLUP).
  bool pressed(unsigned long now) {
    const int reading = digitalRead(pin);
    if (reading != rawState) {
      rawState = reading;
      lastChange = now;
    }
    if (now - lastChange >= debounceMs && stableState != rawState) {
      stableState = rawState;
      return stableState == LOW;
    }
    return false;
  }
};

KeyButton buttons[] = {
  // Teams
  KeyButton(0, 'a', "Team 1 -> 'a'"),
  KeyButton(1, 'l', "Team 2 -> 'l'"),
  KeyButton(4, 'g', "Team 3 -> 'g'"),
  KeyButton(5, 'y', "Team 4 -> 'y'"),
  KeyButton(10, 'b', "Team 5 -> 'b'"),
  KeyButton(20, 'p', "Team 6 -> 'p'"), // RX pin: needs "USB CDC On Boot: Enabled"
  // Presenter
  KeyButton(2, 'x', "Wrong -> 'x'"),
  KeyButton(7, KEY_RETURN, "Start/Pause -> Enter"),
  KeyButton(6, KEY_RIGHT_ARROW, "Next -> Right Arrow"),
  KeyButton(3, ' ', "Reset -> Space"),
};
const int buttonCount = sizeof(buttons) / sizeof(buttons[0]);

BleKeyboard bleKeyboard("Buzzer", "Santa", 100);
bool wasConnected = false;

// Repeated while not connected, so Serial Monitor shows the board is alive
// even if it was opened after boot (USB CDC drops early output).
const unsigned long statusIntervalMs = 3000;
unsigned long lastStatus = 0;

void setup() {
  Serial.begin(115200);
  for (int i = 0; i < buttonCount; ++i) {
    pinMode(buttons[i].pin, INPUT_PULLUP);
  }
  Serial.println("Starting BLE Keyboard...");
  bleKeyboard.begin();
}

void loop() {
  const unsigned long now = millis();
  const bool connected = bleKeyboard.isConnected();

  if (connected != wasConnected) {
    wasConnected = connected;
    Serial.println(connected ? "BLE Connected!" : "BLE Disconnected. Waiting for pairing...");
  }

  if (!connected && now - lastStatus >= statusIntervalMs) {
    lastStatus = now;
    Serial.println("Not connected - advertising as \"Buzzer\"");
  }

  for (int i = 0; i < buttonCount; ++i) {
    if (buttons[i].pressed(now) && connected) {
      bleKeyboard.write(buttons[i].key);
      Serial.println(buttons[i].label);
    }
  }
}
