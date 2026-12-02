# Raspberry Pi 3B – Kiosk + GPIO buzzers

## Εγκατάσταση
1. Raspberry Pi OS (με desktop), repo στο `/home/xmas-project/roukzouk`.
2. `sudo bash /home/xmas-project/roukzouk/raspberry_pi/install.sh`
3. `sudo reboot`

Στο boot: autologin στο desktop → Chromium kiosk στο `http://localhost:8000/index.html`.
(Σερβίρεται από τοπικό server ώστε το localStorage/αποθήκευση σκορ να είναι σταθερό.)

## Καλωδίωση buzzers (κουμπί μεταξύ GPIO και GND)
| Ομάδα    | Πλήκτρο | BCM | Φυσικό pin |
|----------|---------|-----|-----------|
| Κόκκινη  | A       | 17  | 11 |
| Μπλε     | L       | 27  | 13 |
| Πράσινη  | G       | 22  | 15 |
| Κίτρινη  | Y       | 23  | 16 |
| Reset (προαιρετικό) | Space | 24 | 18 |

GND: pin 9, 14, 20, 25. Δεν χρειάζονται αντιστάσεις (εσωτερικό pull-up).
Αλλαγή pins: επεξεργασία του `PINS` στο `buzzer_gpio.py`, μετά `sudo systemctl restart xmas-buzzers`.

## Χρήσιμα
- Logs: `journalctl -u xmas-buzzers -f`, `journalctl -u xmas-web -f`
- Έξοδος από kiosk: `Alt+F4` ή `Ctrl+W`· SSH: `pkill chromium`
- Δοκιμή χωρίς GPIO: τα A/L/G/Y/Space δουλεύουν και από πληκτρολόγιο.
- Αν το Pi δεν έχει Chromium kiosk αυτόματα (Wayland/X11 διαφορές), ελέγξτε ότι υπάρχει
  `~/.config/labwc/autostart` ή `~/.config/autostart/xmas-kiosk.desktop`.
- Ήχος: ορίστε έξοδο (HDMI/jack) από `raspi-config` → System → Audio.
- Το αποθηκευμένο σκορ είναι στο profile του Chromium. Κουμπί «Νέο Παιχνίδι» το σβήνει.

## Σημειώσεις
- Emoji/icons: η εγκατάσταση τώρα προσθέτει `fonts-noto-color-emoji`, `fonts-noto-core` και `fontconfig`.
- Αν το Chromium παραμένει αργό: κλείστε περιττές εφαρμογές, χρησιμοποιήστε 1920×1080 ή χαμηλότερη ανάλυση και ενεργοποιήστε 64-bit Raspberry Pi OS αν υποστηρίζεται από το μοντέλο σας.
- Τα 60 άτομα χιονιού περιορίστηκαν σε 30 στο παιχνίδι «Άκου τι είπαν τα Ξωτικά» για χαμηλότερη φόρτιση του Pi 3.
