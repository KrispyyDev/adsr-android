package com.krispydev.adsr;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Build;
import android.os.SystemClock;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.Window;
import android.widget.Chronometer;
import android.widget.FrameLayout;
import android.os.Bundle;
import android.os.IBinder;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private static final String[] SIZES = {"Native", "1080p", "720p", "480p"};
    private static final int[] SHORT_SIDES = {0, 1080, 720, 480};
    private static final String[] RATES = {"4 Mbps", "8 Mbps", "16 Mbps"};
    private static final int[] BIT_RATES = {4000000, 8000000, 16000000};
    private static final String[] LIMITS = {"No limit", "30 sec", "1 min", "3 min", "5 min", "10 min"};
    private static final int[] SECONDS = {0, 30, 60, 180, 300, 600};

    private Spinner size, rate, limit;
    private boolean stopRequested;
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            refresh();
            button.postDelayed(this, 1000);
        }
    };
    private IRecorder recorder;
    private View button;
    private Chronometer timer;
    private final GradientDrawable shape = new GradientDrawable();
    private TextView status;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            recorder = IRecorder.Stub.asInterface(binder);
            if (stopRequested) {
                stopRequested = false;
                try { recorder.stop(); } catch (Exception ignored) { }
            }
            refresh();
        }
        @Override
        public void onServiceDisconnected(ComponentName name) {
            recorder = null;
            status.setText("Recorder service disconnected");
        }
    };

    private final Shizuku.OnBinderReceivedListener onBinder = this::connect;
    private final Shizuku.OnRequestPermissionResultListener onPermission = (code, result) -> connect();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(32), dp(32), dp(32), dp(32));

        TextView title = new TextView(this);
        title.setText("ADSR");
        title.setTextSize(28);
        title.setLetterSpacing(0.3f);

        timer = new Chronometer(this);
        timer.setTextSize(48);
        timer.setPadding(0, dp(48), 0, dp(32));

        FrameLayout ring = new FrameLayout(this);
        GradientDrawable outline = new GradientDrawable();
        outline.setShape(GradientDrawable.OVAL);
        outline.setStroke(dp(4), 0xFF888888);
        ring.setBackground(outline);
        button = new View(this);
        shape.setColor(0xFFE53935);
        button.setBackground(shape);
        ring.addView(button);
        setButton(false);
        ring.setContentDescription("Record");
        ring.setOnClickListener(v -> toggle());

        status = new TextView(this);
        status.setGravity(Gravity.CENTER);
        status.setTextSize(16);
        status.setPadding(0, dp(32), 0, 0);
        status.setText("Start Shizuku, then tap the button");

        root.addView(title, -2, -2);
        root.addView(timer, -2, -2);
        root.addView(ring, dp(104), dp(104));
        root.addView(status, -2, -2);
        size = option(root, "Size", "size", SIZES, 0);
        rate = option(root, "Quality", "rate", RATES, 1);
        limit = option(root, "Time limit", "limit", LIMITS, 0);
        setContentView(root);
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("rec", "Recording", NotificationManager.IMPORTANCE_LOW));
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 2);
        }
        stopRequested = getIntent().getBooleanExtra("stop", false);
        Shizuku.addRequestPermissionResultListener(onPermission);
        Shizuku.addBinderReceivedListenerSticky(onBinder);
    }

    private void connect() {
        if (!Shizuku.pingBinder()) {
            status.setText("Shizuku is not running");
            return;
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            if (Shizuku.shouldShowRequestPermissionRationale()) {
                status.setText("Allow ADSR inside the Shizuku app");
            } else {
                Shizuku.requestPermission(1);
            }
            return;
        }
        Shizuku.bindUserService(new Shizuku.UserServiceArgs(
                new ComponentName(getPackageName(), RecorderService.class.getName()))
                .daemon(true).processNameSuffix("recorder").version(3), connection);
    }

    private void toggle() {
        if (recorder == null) {
            connect();
            return;
        }
        try {
            if (recorder.startedAt() != 0) {
                recorder.stop();
            } else {
                int[] dims = dimensions(SHORT_SIDES[size.getSelectedItemPosition()]);
                int seconds = SECONDS[limit.getSelectedItemPosition()];
                recorder.start(dims[0], dims[1],
                        BIT_RATES[rate.getSelectedItemPosition()], seconds);
                notifyRecording(seconds);
            }
            refresh();
        } catch (Exception e) {
            status.setText("Error: " + e.getMessage());
        }
    }

    private void refresh() {
        if (recorder == null) return;
        try {
            long start = recorder.startedAt();
            if (start != 0) {
                timer.setBase(start);
                timer.start();
            } else {
                timer.stop();
            }
            setButton(start != 0);
            size.setEnabled(start == 0);
            rate.setEnabled(start == 0);
            limit.setEnabled(start == 0);
            if (start == 0) {
                timer.setBase(SystemClock.elapsedRealtime());
                getSystemService(NotificationManager.class).cancel(1);
            }
            String error = recorder.lastError();
            if (!error.isEmpty()) status.setText(error);
            else status.setText(start != 0 ? "Recording" : "Ready \u00b7 Movies/ADSR");
        } catch (Exception e) {
            status.setText("Error: " + e.getMessage());
        }
    }

    private Spinner option(LinearLayout root, String label, String key,
                           String[] values, int fallback) {
        SharedPreferences prefs = getPreferences(MODE_PRIVATE);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(12), 0, 0);
        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(16);
        Spinner spinner = new Spinner(this);
        spinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, values));
        spinner.setSelection(prefs.getInt(key, fallback));
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> a, View v, int i, long id) {
                prefs.edit().putInt(key, i).apply();
            }
            @Override public void onNothingSelected(AdapterView<?> a) { }
        });
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(spinner, dp(140), dp(48));
        root.addView(row, -1, -2);
        return spinner;
    }

    /** Scales the screen so its short side matches; 0x0 means native. */
    private int[] dimensions(int shortSide) {
        Rect screen = getWindowManager().getMaximumWindowMetrics().getBounds();
        int min = Math.min(screen.width(), screen.height());
        if (shortSide == 0 || shortSide >= min) return new int[] {0, 0};
        float scale = (float) shortSide / min;
        return new int[] {
            Math.round(screen.width() * scale) & ~7,
            Math.round(screen.height() * scale) & ~7
        };
    }

    private void notifyRecording(int seconds) {
        int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), flags);
        PendingIntent stop = PendingIntent.getActivity(this, 1,
                new Intent(this, MainActivity.class).putExtra("stop", true), flags);
        Notification.Builder n = new Notification.Builder(this, "rec")
                .setSmallIcon(android.R.drawable.presence_video_online)
                .setContentTitle("ADSR is recording")
                .setContentIntent(open)
                .setOngoing(true)
                .setUsesChronometer(true)
                .addAction(new Notification.Action.Builder(null, "Stop", stop).build());
        if (seconds > 0) n.setTimeoutAfter(seconds * 1000L);
        getSystemService(NotificationManager.class).notify(1, n.build());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (!intent.getBooleanExtra("stop", false)) return;
        if (recorder == null) {
            stopRequested = true;
            connect();
            return;
        }
        try {
            recorder.stop();
        } catch (Exception e) {
            status.setText("Error: " + e.getMessage());
        }
        refresh();
    }

    @Override
    protected void onPause() {
        button.removeCallbacks(ticker);
        super.onPause();
    }

    /** Circle when idle, rounded square while recording. */
    private void setButton(boolean recording) {
        int size = dp(recording ? 40 : 80);
        shape.setCornerRadius(dp(recording ? 8 : 40));
        button.setLayoutParams(new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onResume() {
        super.onResume();
        button.post(ticker);
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(onBinder);
        Shizuku.removeRequestPermissionResultListener(onPermission);
        super.onDestroy();
    }
}
