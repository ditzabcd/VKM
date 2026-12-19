package com.ditz.vkm.monitor;

import android.os.Handler;
import android.os.Looper;

/**
 * Lifecycle bound ticker. Started in onStart and stopped in onStop, so nothing
 * runs while a screen is hidden or the app is in the background.
 */
public final class Ticker {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final long intervalMs;
    private final Runnable task;
    private boolean running;

    public Ticker(long intervalMs, Runnable task) {
        this.intervalMs = Math.max(500L, intervalMs);
        this.task = task;
    }

    public void start() {
        if (running) {
            return;
        }
        running = true;
        handler.postDelayed(tick, intervalMs);
    }

    public void stop() {
        running = false;
        handler.removeCallbacks(tick);
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) {
                return;
            }
            task.run();
            handler.postDelayed(this, intervalMs);
        }
    };
}
