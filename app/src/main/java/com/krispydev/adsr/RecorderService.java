package com.krispydev.adsr;

import android.os.SystemClock;
import java.io.*;
import java.util.*;

/** Runs in a Shizuku process with shell privileges. */
public class RecorderService extends IRecorder.Stub {
    private volatile boolean running;
    private volatile String error = "";
    private Thread worker;
    private long startedAt;
    private int pid = -1;

    @Override
    public synchronized void start(int width, int height, int bitRate, int limit) {
        if (worker != null && worker.isAlive()) return;
        running = true;
        error = "";
        startedAt = SystemClock.elapsedRealtime();
        worker = new Thread(() -> loop(width, height, bitRate, limit));
        worker.start();
    }

    private void loop(int width, int height, int bitRate, int limit) {
        File dir = new File("/storage/emulated/0/Movies/ADSR");
        dir.mkdirs();
        long session = System.currentTimeMillis();
        for (int part = 1; running; part++) {
            long seconds = 180;
            if (limit > 0) {
                long left = limit * 1000L - (SystemClock.elapsedRealtime() - startedAt);
                if (left < 1000) break;
                seconds = Math.min(180, (left + 999) / 1000);
            }
            List<String> cmd = new ArrayList<>(Arrays.asList("sh", "-c",
                    "echo $$; exec /system/bin/screenrecord \"$@\"", "sh",
                    "--time-limit", String.valueOf(seconds),
                    "--bit-rate", String.valueOf(bitRate)));
            if (width > 0) {
                cmd.add("--size");
                cmd.add(width + "x" + height);
            }
            cmd.add(new File(dir, session + "_" + part + ".mp4").getPath());
            try {
                Process p;
                BufferedReader r;
                synchronized (this) {
                    if (!running) break;
                    p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
                    r = new BufferedReader(new InputStreamReader(p.getInputStream()));
                    pid = Integer.parseInt(r.readLine().trim());
                }
                String line, last = "";
                while ((line = r.readLine()) != null) last = line;
                int code = p.waitFor();
                synchronized (this) { pid = -1; }
                if (code != 0 && running) {
                    error = "screenrecord failed: " + last;
                    break;
                }
            } catch (Exception e) {
                error = "Error: " + e.getMessage();
                break;
            }
        }
        running = false;
    }

    @Override
    public void stop() {
        Thread t;
        synchronized (this) {
            running = false;
            // SIGINT lets screenrecord finish writing the MP4.
            if (pid > 0) android.os.Process.sendSignal(pid, 2);
            t = worker;
        }
        try {
            if (t != null) t.join(10000);
        } catch (InterruptedException ignored) { }
    }

    @Override
    public synchronized long startedAt() {
        return worker != null && worker.isAlive() ? startedAt : 0;
    }

    @Override
    public String lastError() {
        return error;
    }

    @Override
    public void destroy() {
        stop();
        System.exit(0);
    }
}
