package com.tsevaj.musicapp.utils;

import android.os.Handler;
import android.os.Looper;

import com.tsevaj.musicapp.fragments.interfaces.HasProgressBar;

/**
 * Calls {@link HasProgressBar#updateProgress()} periodically on the main thread while started.
 * Views must only be touched from the main thread, which the old background thread did not respect.
 */
public class ProgressUpdater {
    private static final long INTERVAL_MS = 200;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final HasProgressBar target;
    private boolean running;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            target.updateProgress();
            handler.postDelayed(this, INTERVAL_MS);
        }
    };

    public ProgressUpdater(HasProgressBar target) {
        this.target = target;
    }

    public void start() {
        if (running) return;
        running = true;
        handler.post(tick);
    }

    public void stop() {
        running = false;
        handler.removeCallbacks(tick);
    }
}
