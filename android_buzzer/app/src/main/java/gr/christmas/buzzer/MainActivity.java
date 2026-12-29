package gr.christmas.buzzer;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;

import java.util.List;

/**
 * One phone = one buzzer. The role is either a team (1-6, keys a/l/g/y/b/p)
 * or the presenter (x, Enter, Right Arrow, Space), matching buzzers.ino.
 */
@SuppressLint("MissingPermission")
public class MainActivity extends Activity implements HidKeyboard.Listener {

    private static final int REQ_PERMISSIONS = 1;
    private static final int REQ_ENABLE_BT = 2;
    private static final String PREF_ROLE = "role";
    private static final int ROLE_NONE = -1;
    private static final int ROLE_PRESENTER = 0;

    private static final int BG = 0xFF0B251B;
    private static final int GOLD = 0xFFFFD700;
    private static final int DARK_TEXT = 0xFF1A1A1A;
    // Same team colors and buzzer keys as the games.
    private static final int[] TEAM_COLORS = {0xFFE63946, 0xFF457B9D, 0xFF2E9E4F, 0xFFE0B400, 0xFF8B5CF6, 0xFFEA580C};
    private static final String[] TEAM_LETTERS = {"A", "L", "G", "Y", "B", "P"};
    private static final int[] TEAM_KEYS = {
            HidKeyboard.KEY_A, HidKeyboard.KEY_L, HidKeyboard.KEY_G,
            HidKeyboard.KEY_Y, HidKeyboard.KEY_B, HidKeyboard.KEY_P};
    private static final int YELLOW_TEAM = 4;

    private HidKeyboard keyboard;
    private SharedPreferences prefs;
    private Vibrator vibrator;
    private LinearLayout statusBar;
    private TextView statusView;
    private FrameLayout content;
    private int role;

    private final BroadcastReceiver bluetoothStateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR);
            if (state == BluetoothAdapter.STATE_ON) {
                keyboard.stop();
                startBluetooth();
            } else if (state == BluetoothAdapter.STATE_OFF) {
                keyboard.stop();
                onStatusChanged("Το Bluetooth είναι κλειστό.", false);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("app", MODE_PRIVATE);
        role = prefs.getInt(PREF_ROLE, ROLE_NONE);
        vibrator = getSystemService(Vibrator.class);
        keyboard = new HidKeyboard(this, this);

        setContentView(buildRoot());
        showRole();
        registerReceiver(bluetoothStateReceiver, new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED));
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::keepRunningInBackground);
        }
        startBluetooth();
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(bluetoothStateReceiver);
        keyboard.stop();
        super.onDestroy();
    }

    // Back would close the app and drop the connection mid-game; just hide it instead.
    // Android 13+ uses the OnBackInvokedCallback registered in onCreate (enableOnBackInvokedCallback=true).
    @Override
    @SuppressWarnings("deprecation")
    @SuppressLint("GestureBackNavigation")
    public void onBackPressed() {
        keepRunningInBackground();
    }

    private void keepRunningInBackground() {
        moveTaskToBack(true);
    }

    @Override
    public void onStatusChanged(String status, boolean connected) {
        statusView.setText((connected ? "✅ " : "⚠️ ") + status);
        statusBar.setBackgroundColor(connected ? 0xFF15803D : 0xFF7F1D1D);
    }

    // --- Bluetooth setup ---

    private String[] requiredPermissions() {
        if (Build.VERSION.SDK_INT >= 31) {
            return new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE};
        }
        return new String[0];
    }

    private boolean hasPermissions() {
        for (String permission : requiredPermissions()) {
            if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    private void startBluetooth() {
        if (!hasPermissions()) {
            requestPermissions(requiredPermissions(), REQ_PERMISSIONS);
            return;
        }
        BluetoothAdapter adapter = keyboard.getAdapter();
        if (adapter == null) {
            onStatusChanged("Η συσκευή δεν έχει Bluetooth.", false);
        } else if (!adapter.isEnabled()) {
            onStatusChanged("Το Bluetooth είναι κλειστό.", false);
            startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), REQ_ENABLE_BT);
        } else {
            keyboard.start();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_PERMISSIONS) return;
        if (hasPermissions()) {
            startBluetooth();
        } else {
            onStatusChanged("Χρειάζεται η άδεια «Συσκευές κοντά» (Bluetooth). Πάτα «Σύνδεση» για να ξαναζητηθεί.", false);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_ENABLE_BT && resultCode != RESULT_OK) {
            onStatusChanged("Άνοιξε το Bluetooth για να λειτουργήσει το buzzer.", false);
        }
        // When Bluetooth turns on, bluetoothStateReceiver starts the keyboard.
    }

    private void showConnectDialog() {
        if (!hasPermissions()) {
            startBluetooth();
            return;
        }
        List<BluetoothDevice> devices = keyboard.pairedDevices();
        String[] items = new String[devices.size() + 1];
        items[0] = "📡 Νέα σύζευξη (το κινητό γίνεται ορατό για 2 λεπτά)";
        for (int i = 0; i < devices.size(); i++) {
            items[i + 1] = "💻 " + keyboard.name(devices.get(i));
        }
        new AlertDialog.Builder(this)
                .setTitle("Σύνδεση με υπολογιστή")
                .setItems(items, (dialog, which) -> {
                    if (which == 0) makeDiscoverable();
                    else keyboard.connect(devices.get(which - 1));
                })
                .setNegativeButton("Άκυρο", null)
                .show();
    }

    private void makeDiscoverable() {
        startActivity(new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120));
        BluetoothAdapter adapter = keyboard.getAdapter();
        String phoneName = adapter != null ? adapter.getName() : "το κινητό";
        new AlertDialog.Builder(this)
                .setTitle("Νέα σύζευξη")
                .setMessage("Στον υπολογιστή άνοιξε τις ρυθμίσεις Bluetooth και κάνε σύζευξη με «"
                        + phoneName + "». Μόλις γίνει, το buzzer συνδέεται μόνο του σαν πληκτρολόγιο.")
                .setPositiveButton("OK", null)
                .show();
    }

    // --- UI ---

    @SuppressWarnings("deprecation")
    private View buildRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        if (Build.VERSION.SDK_INT >= 30) {
            // Draw behind the system bars (Android 15+ always does) and pad by their size.
            if (Build.VERSION.SDK_INT < 35) getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        }

        statusBar = new LinearLayout(this);
        statusBar.setOrientation(LinearLayout.HORIZONTAL);
        statusBar.setGravity(Gravity.CENTER_VERTICAL);
        statusBar.setPadding(dp(10), dp(6), dp(6), dp(6));
        statusView = new TextView(this);
        statusView.setTextColor(0xFFFFFFFF);
        statusView.setTextSize(15);
        statusBar.addView(statusView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statusBar.addView(smallButton("Σύνδεση", v -> showConnectDialog()));
        statusBar.addView(smallButton("Ρόλος", v -> setRole(ROLE_NONE)));
        root.addView(statusBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        onStatusChanged("Εκκίνηση…", false);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    private void setRole(int newRole) {
        role = newRole;
        prefs.edit().putInt(PREF_ROLE, role).apply();
        showRole();
    }

    private void showRole() {
        content.removeAllViews();
        View view;
        if (role == ROLE_PRESENTER) view = buildPresenter();
        else if (role >= 1 && role <= TEAM_KEYS.length) view = buildTeam(role);
        else view = buildRolePicker();
        content.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private View buildRolePicker() {
        LinearLayout box = column();
        TextView title = new TextView(this);
        title.setText("🎄 Διάλεξε ρόλο 🎄");
        title.setTextColor(GOLD);
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        box.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        for (int row = 0; row < 3; row++) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 2; col++) {
                final int team = row * 2 + col + 1;
                TextView pick = pad("ΟΜΑΔΑ " + team + "\nBuzzer " + TEAM_LETTERS[team - 1], teamColor(team), teamText(team), 22);
                pick.setOnClickListener(v -> setRole(team));
                line.addView(pick, weighted(true));
            }
            box.addView(line, weighted(false));
        }
        TextView presenter = pad("🎤 Παρουσιαστής\nX · Enter · → · Space", 0xFF374151, 0xFFFFFFFF, 22);
        presenter.setOnClickListener(v -> setRole(ROLE_PRESENTER));
        box.addView(presenter, weighted(false));
        return box;
    }

    private View buildTeam(int team) {
        LinearLayout box = column();
        View buzzer = keyPad("ΟΜΑΔΑ " + team + "\n(" + TEAM_LETTERS[team - 1] + ")",
                teamColor(team), teamText(team), 46, TEAM_KEYS[team - 1]);
        box.addView(buzzer, weighted(false));
        return box;
    }

    private View buildPresenter() {
        LinearLayout box = column();
        LinearLayout top = new LinearLayout(this);
        top.addView(keyPad("❌\nΛάθος (X)", 0xFFB91C1C, 0xFFFFFFFF, 24, HidKeyboard.KEY_X), weighted(true));
        top.addView(keyPad("⏯\nΈναρξη / Παύση\n(Enter)", 0xFF15803D, 0xFFFFFFFF, 24, HidKeyboard.KEY_ENTER), weighted(true));
        LinearLayout bottom = new LinearLayout(this);
        bottom.addView(keyPad("➡\nΕπόμενη (→)", 0xFF1D4ED8, 0xFFFFFFFF, 24, HidKeyboard.KEY_RIGHT_ARROW), weighted(true));
        bottom.addView(keyPad("🔓\nReset buzzers\n(Space)", 0xFF6B7280, 0xFFFFFFFF, 24, HidKeyboard.KEY_SPACE), weighted(true));
        box.addView(top, weighted(false));
        box.addView(bottom, weighted(false));
        return box;
    }

    /** A pad that sends its key on touch-down, so a press counts as early as a physical buzzer. */
    @SuppressLint("ClickableViewAccessibility")
    private View keyPad(String label, int color, int textColor, int textSp, int usage) {
        TextView pad = pad(label, color, textColor, textSp);
        pad.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.setAlpha(0.6f);
                    v.setScaleX(0.97f);
                    v.setScaleY(0.97f);
                    send(usage);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.setAlpha(1f);
                    v.setScaleX(1f);
                    v.setScaleY(1f);
                    return true;
                default:
                    return true;
            }
        });
        return pad;
    }

    private void send(int usage) {
        if (keyboard.tap(usage)) {
            vibrate(35);
        } else {
            vibrate(150);
            Toast.makeText(this, "Δεν υπάρχει σύνδεση με υπολογιστή. Πάτα «Σύνδεση».", Toast.LENGTH_SHORT).show();
        }
    }

    private void vibrate(long ms) {
        if (vibrator != null && vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        }
    }

    private TextView pad(String label, int color, int textColor, int textSp) {
        TextView pad = new TextView(this);
        pad.setText(label);
        pad.setTextColor(textColor);
        pad.setTextSize(textSp);
        pad.setTypeface(Typeface.DEFAULT_BOLD);
        pad.setGravity(Gravity.CENTER);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(28));
        shape.setStroke(dp(4), GOLD);
        pad.setBackground(shape);
        return pad;
    }

    private Button smallButton(String label, View.OnClickListener onClick) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(onClick);
        return button;
    }

    private LinearLayout column() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(8), dp(8), dp(8));
        return box;
    }

    /** Equal share of the parent's width (horizontal) or height (vertical), with a gap. */
    private LinearLayout.LayoutParams weighted(boolean horizontal) {
        LinearLayout.LayoutParams params = horizontal
                ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        params.setMargins(dp(6), dp(6), dp(6), dp(6));
        return params;
    }

    private static int teamColor(int team) {
        return TEAM_COLORS[team - 1];
    }

    private static int teamText(int team) {
        return team == YELLOW_TEAM ? DARK_TEXT : 0xFFFFFFFF;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
