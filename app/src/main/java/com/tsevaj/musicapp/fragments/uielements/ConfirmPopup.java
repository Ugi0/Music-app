package com.tsevaj.musicapp.fragments.uielements;

import android.app.AlertDialog;
import android.content.Context;

import com.tsevaj.musicapp.R;

/**
 * Yes/no confirmation dialog. The context must be an activity, not the application context.
 */
public class ConfirmPopup {
    private final AlertDialog.Builder alert;

    public ConfirmPopup(Context activityContext, String title, String message, Runnable callback) {
        alert = new AlertDialog.Builder(activityContext)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(R.string.yes, (dialog, which) -> {
                    callback.run();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.no, (dialog, which) -> dialog.dismiss());
    }

    public void show() {
        alert.show();
    }
}
