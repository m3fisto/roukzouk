#!/usr/bin/env python3
"""
Διαβάζει τα buzzers από τα GPIO του Raspberry Pi και στέλνει πλήκτρα
(μέσω εικονικού πληκτρολογίου uinput) στο παιχνίδι, ανεξάρτητα από το ποιο
παράθυρο έχει focus.

Καλωδίωση: κάθε κουμπί ανάμεσα στο GPIO pin και σε GND (εσωτερικό pull-up).
  BCM 17 (pin 11) -> A  (κόκκινη)
  BCM 27 (pin 13) -> L  (μπλε)
  BCM 22 (pin 15) -> G  (πράσινη)
  BCM 23 (pin 16) -> Y  (κίτρινη)
  Προαιρετικά: BCM 24 (pin 18) -> SPACE (reset buzzers)
GND: pin 9, 14, 20, 25 κ.λπ.

Τρέχει ως root (service) γιατί χρειάζεται πρόσβαση στο /dev/uinput.
"""
import signal
import time

from evdev import UInput, ecodes as e
from gpiozero import Button

# BCM pin -> πλήκτρο
PINS = {
    17: e.KEY_A,      # Κόκκινη
    27: e.KEY_L,      # Μπλε
    22: e.KEY_G,      # Πράσινη
    23: e.KEY_Y,      # Κίτρινη
    24: e.KEY_SPACE,  # Reset (προαιρετικό)
}
BOUNCE_TIME = 0.03  # δευτερόλεπτα

ui = UInput({e.EV_KEY: list(PINS.values())}, name="xmas-buzzers")


def tap(key):
    ui.write(e.EV_KEY, key, 1)
    ui.syn()
    time.sleep(0.02)
    ui.write(e.EV_KEY, key, 0)
    ui.syn()


buttons = []
for pin, key in PINS.items():
    b = Button(pin, pull_up=True, bounce_time=BOUNCE_TIME)
    b.when_pressed = lambda k=key: tap(k)
    buttons.append(b)

print("Buzzers έτοιμα:", {p: e.KEY[k] for p, k in PINS.items()}, flush=True)
signal.pause()
