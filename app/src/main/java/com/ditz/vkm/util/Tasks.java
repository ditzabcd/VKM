package com.ditz.vkm.util;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Single background worker for root I/O; results are posted to the main thread. */
public final class Tasks {

    private static final ExecutorService POOL =
            Executors.newSingleThreadExecutor(r -> new Thread(r, "vkm-io"));
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Tasks() {
    }

    public static void io(Runnable task) {
        POOL.execute(task);
    }

    public static void main(Runnable task) {
        MAIN.post(task);
    }
}
