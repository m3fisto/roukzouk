#!/bin/bash
# Εγκατάσταση: sudo bash /home/xmas-project/roukzouk/raspberry_pi/install.sh
# Προϋποθέτει Raspberry Pi OS με desktop και το repo στο /home/xmas-project/roukzouk.
set -e

if [ "$EUID" -ne 0 ]; then echo "Τρέξε με sudo"; exit 1; fi

PROJECT_DIR="/home/xmas-project/roukzouk"
RUN_USER="${SUDO_USER:-pi}"
RUN_HOME=$(getent passwd "$RUN_USER" | cut -d: -f6)

echo "== Πακέτα =="
apt-get update
apt-get install -y python3-gpiozero python3-evdev python3-lgpio unclutter curl
apt-get install -y fonts-noto-core fonts-noto-cjk fonts-noto-color-emoji fontconfig
fc-cache -fv >/dev/null
apt-get install -y chromium-browser || apt-get install -y chromium

echo "== uinput =="
echo uinput > /etc/modules-load.d/uinput.conf
modprobe uinput || true

chmod +x "$PROJECT_DIR/raspberry_pi/kiosk.sh" "$PROJECT_DIR/raspberry_pi/buzzer_gpio.py"

echo "== systemd services =="
sed "s|__USER__|$RUN_USER|g" "$PROJECT_DIR/raspberry_pi/xmas-web.service" > /etc/systemd/system/xmas-web.service
cp "$PROJECT_DIR/raspberry_pi/xmas-buzzers.service" /etc/systemd/system/xmas-buzzers.service
systemctl daemon-reload
systemctl enable --now xmas-web.service xmas-buzzers.service

echo "== Kiosk autostart (X11/LXDE) =="
mkdir -p "$RUN_HOME/.config/autostart"
cat > "$RUN_HOME/.config/autostart/xmas-kiosk.desktop" <<EOF
[Desktop Entry]
Type=Application
Name=Xmas Kiosk
Exec=$PROJECT_DIR/raspberry_pi/kiosk.sh
EOF

echo "== Kiosk autostart (Wayland/labwc) =="
mkdir -p "$RUN_HOME/.config/labwc"
AUTOSTART="$RUN_HOME/.config/labwc/autostart"
touch "$AUTOSTART"
grep -q "xmas-project/roukzouk/raspberry_pi/kiosk.sh" "$AUTOSTART" || echo "$PROJECT_DIR/raspberry_pi/kiosk.sh &" >> "$AUTOSTART"

chown -R "$RUN_USER":"$RUN_USER" "$RUN_HOME/.config"

echo "== Desktop autologin =="
raspi-config nonint do_boot_behaviour B4 || echo "(Όρισε χειροκίνητα: raspi-config -> System -> Boot -> Desktop Autologin)"

echo
echo "Έτοιμο. Κάνε reboot: sudo reboot"
