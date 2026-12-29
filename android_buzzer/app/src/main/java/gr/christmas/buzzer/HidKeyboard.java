package gr.christmas.buzzer;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHidDevice;
import android.bluetooth.BluetoothHidDeviceAppQosSettings;
import android.bluetooth.BluetoothHidDeviceAppSdpSettings;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;

/**
 * Makes the phone a Bluetooth keyboard (HID Device profile, Android 9+).
 * The computer sees the same keys as the ESP32 buzzers, so the games need no changes.
 * All callbacks run on the main thread. Callers must hold BLUETOOTH_CONNECT (Android 12+).
 */
@SuppressLint("MissingPermission")
final class HidKeyboard {

    interface Listener {
        void onStatusChanged(String status, boolean connected);
    }

    // HID usage IDs (USB HID Usage Tables, Keyboard page).
    static final int KEY_A = 0x04;
    static final int KEY_B = 0x05;
    static final int KEY_G = 0x0A;
    static final int KEY_L = 0x0F;
    static final int KEY_P = 0x13;
    static final int KEY_X = 0x1B;
    static final int KEY_Y = 0x1C;
    static final int KEY_ENTER = 0x28;
    static final int KEY_SPACE = 0x2C;
    static final int KEY_RIGHT_ARROW = 0x4F;

    private static final int REPORT_ID = 1;
    private static final int KEY_RELEASE_DELAY_MS = 30;
    private static final String PREF_LAST_HOST = "last_host";

    // Standard keyboard input report: modifiers, reserved, 6 key slots.
    private static final byte[] REPORT_DESCRIPTOR = {
            0x05, 0x01,             // Usage Page (Generic Desktop)
            0x09, 0x06,             // Usage (Keyboard)
            (byte) 0xA1, 0x01,      // Collection (Application)
            (byte) 0x85, REPORT_ID, //   Report ID
            0x05, 0x07,             //   Usage Page (Keyboard/Keypad)
            0x19, (byte) 0xE0,      //   Usage Minimum (Left Control)
            0x29, (byte) 0xE7,      //   Usage Maximum (Right GUI)
            0x15, 0x00,             //   Logical Minimum (0)
            0x25, 0x01,             //   Logical Maximum (1)
            0x75, 0x01,             //   Report Size (1)
            (byte) 0x95, 0x08,      //   Report Count (8)
            (byte) 0x81, 0x02,      //   Input (Data, Variable, Absolute) - modifiers
            (byte) 0x95, 0x01,      //   Report Count (1)
            0x75, 0x08,             //   Report Size (8)
            (byte) 0x81, 0x01,      //   Input (Constant) - reserved
            (byte) 0x95, 0x06,      //   Report Count (6)
            0x75, 0x08,             //   Report Size (8)
            0x15, 0x00,             //   Logical Minimum (0)
            0x25, 0x65,             //   Logical Maximum (101)
            0x05, 0x07,             //   Usage Page (Keyboard/Keypad)
            0x19, 0x00,             //   Usage Minimum (0)
            0x29, 0x65,             //   Usage Maximum (101)
            (byte) 0x81, 0x00,      //   Input (Data, Array) - pressed keys
            (byte) 0xC0             // End Collection
    };

    private final Context context;
    private final Listener listener;
    private final BluetoothAdapter adapter;
    private final SharedPreferences prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private BluetoothHidDevice hid;
    private BluetoothDevice host;
    private boolean registered;

    HidKeyboard(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        BluetoothManager manager = this.context.getSystemService(BluetoothManager.class);
        this.adapter = manager == null ? null : manager.getAdapter();
        this.prefs = this.context.getSharedPreferences("hid", Context.MODE_PRIVATE);
    }

    BluetoothAdapter getAdapter() {
        return adapter;
    }

    boolean isConnected() {
        return host != null;
    }

    void start() {
        if (adapter == null) {
            status("Η συσκευή δεν έχει Bluetooth.", false);
            return;
        }
        if (hid != null) return;
        if (!adapter.getProfileProxy(context, serviceListener, BluetoothProfile.HID_DEVICE)) {
            status("Το κινητό δεν υποστηρίζει λειτουργία Bluetooth πληκτρολογίου.", false);
        } else {
            status("Ενεργοποίηση Bluetooth πληκτρολογίου…", false);
        }
    }

    void stop() {
        handler.removeCallbacksAndMessages(null);
        if (hid != null) {
            try {
                hid.unregisterApp();
            } catch (SecurityException ignored) {
                // Permission revoked; the system drops the registration with the process.
            }
            adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid);
        }
        hid = null;
        host = null;
        registered = false;
    }

    /** Paired devices, for choosing which computer to connect to. */
    List<BluetoothDevice> pairedDevices() {
        List<BluetoothDevice> list = new ArrayList<>();
        if (adapter != null) {
            try {
                list.addAll(adapter.getBondedDevices());
            } catch (SecurityException ignored) {
                // Without permission there is nothing to list.
            }
        }
        return list;
    }

    void connect(BluetoothDevice device) {
        if (hid == null || !registered) {
            status("Το Bluetooth πληκτρολόγιο δεν είναι έτοιμο ακόμα.", false);
            return;
        }
        if (host != null && !host.equals(device)) hid.disconnect(host);
        status("Σύνδεση με " + name(device) + "…", false);
        if (!hid.connect(device)) status("Αποτυχία σύνδεσης με " + name(device) + ".", false);
    }

    /** Sends one key press + release. Returns false if no computer is connected. */
    boolean tap(int usage) {
        final BluetoothHidDevice device = hid;
        final BluetoothDevice target = host;
        if (device == null || target == null) return false;
        byte[] down = new byte[8];
        down[2] = (byte) usage;
        try {
            if (!device.sendReport(target, REPORT_ID, down)) return false;
        } catch (SecurityException e) {
            return false;
        }
        handler.postDelayed(() -> {
            try {
                device.sendReport(target, REPORT_ID, new byte[8]);
            } catch (SecurityException ignored) {
                // Nothing else to do; the host times the key out.
            }
        }, KEY_RELEASE_DELAY_MS);
        return true;
    }

    String name(BluetoothDevice device) {
        String name = null;
        try {
            name = device.getName();
        } catch (SecurityException ignored) {
            // Fall back to the address.
        }
        return name != null ? name : device.getAddress();
    }

    private void status(String text, boolean connected) {
        listener.onStatusChanged(text, connected);
    }

    private void waiting() {
        status("Περιμένει σύνδεση: πάτα «Σύνδεση» και διάλεξε τον υπολογιστή.", false);
    }

    private void reconnectLastHost() {
        String address = prefs.getString(PREF_LAST_HOST, null);
        if (address != null) {
            for (BluetoothDevice device : pairedDevices()) {
                if (device.getAddress().equals(address)) {
                    connect(device);
                    return;
                }
            }
        }
        waiting();
    }

    private final BluetoothProfile.ServiceListener serviceListener = new BluetoothProfile.ServiceListener() {
        @Override
        public void onServiceConnected(int profile, BluetoothProfile proxy) {
            hid = (BluetoothHidDevice) proxy;
            BluetoothHidDeviceAppSdpSettings sdp = new BluetoothHidDeviceAppSdpSettings(
                    "Buzzer", "Christmas game buzzer", "Santa",
                    BluetoothHidDevice.SUBCLASS1_KEYBOARD, REPORT_DESCRIPTOR);
            BluetoothHidDeviceAppQosSettings qos = new BluetoothHidDeviceAppQosSettings(
                    BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT, 800, 9, 0, 11250,
                    BluetoothHidDeviceAppQosSettings.MAX);
            try {
                if (!hid.registerApp(sdp, null, qos, context.getMainExecutor(), callback)) {
                    status("Δεν ενεργοποιήθηκε το Bluetooth πληκτρολόγιο.", false);
                }
            } catch (SecurityException e) {
                status("Λείπει η άδεια Bluetooth.", false);
            }
        }

        @Override
        public void onServiceDisconnected(int profile) {
            hid = null;
            host = null;
            registered = false;
            status("Το Bluetooth σταμάτησε.", false);
        }
    };

    private final BluetoothHidDevice.Callback callback = new BluetoothHidDevice.Callback() {
        @Override
        public void onAppStatusChanged(BluetoothDevice pluggedDevice, boolean isRegistered) {
            registered = isRegistered;
            if (!isRegistered) {
                host = null;
                status("Το Bluetooth πληκτρολόγιο απενεργοποιήθηκε (μήπως το χρησιμοποιεί άλλη εφαρμογή;).", false);
            } else if (pluggedDevice != null) {
                connect(pluggedDevice);
            } else {
                reconnectLastHost();
            }
        }

        @Override
        public void onConnectionStateChanged(BluetoothDevice device, int state) {
            if (state == BluetoothProfile.STATE_CONNECTED) {
                host = device;
                prefs.edit().putString(PREF_LAST_HOST, device.getAddress()).apply();
                status("Συνδεδεμένο με " + name(device), true);
            } else if (state == BluetoothProfile.STATE_CONNECTING) {
                status("Σύνδεση με " + name(device) + "…", false);
            } else if (state == BluetoothProfile.STATE_DISCONNECTED && (host == null || host.equals(device))) {
                host = null;
                waiting();
            }
        }

        @Override
        public void onGetReport(BluetoothDevice device, byte type, byte id, int bufferSize) {
            BluetoothHidDevice proxy = hid;
            if (proxy == null) return;
            try {
                if (type == BluetoothHidDevice.REPORT_TYPE_INPUT) {
                    proxy.replyReport(device, type, (byte) REPORT_ID, new byte[8]);
                } else {
                    proxy.reportError(device, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ);
                }
            } catch (SecurityException ignored) {
                // Host gets no answer and retries or ignores it.
            }
        }
    };
}
