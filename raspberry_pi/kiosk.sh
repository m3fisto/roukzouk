#!/bin/bash
# Ανοίγει το παιχνίδι σε Chromium kiosk (full screen).
URL="http://localhost:8000/index.html"

# Περίμενε να σηκωθεί ο τοπικός web server
for i in $(seq 1 60); do
    curl -s -o /dev/null "$URL" && break
    sleep 1
done

# Απενεργοποίηση screensaver / sleep (X11)
if [ -n "$DISPLAY" ]; then
    xset s off 2>/dev/null
    xset -dpms 2>/dev/null
    xset s noblank 2>/dev/null
    unclutter -idle 1 -root 2>/dev/null &
fi

BROWSER=chromium-browser
command -v chromium >/dev/null 2>&1 && BROWSER=chromium

exec "$BROWSER" \
    --kiosk "$URL" \
    --enable-gpu-rasterization --ignore-gpu-blocklist --use-gl=egl \
    --disable-background-networking --disable-component-update --disable-sync \
    --noerrdialogs --disable-infobars --disable-session-crashed-bubble \
    --disable-translate --no-first-run --check-for-update-interval=31536000 \
    --autoplay-policy=no-user-gesture-required \
    --password-store=basic
