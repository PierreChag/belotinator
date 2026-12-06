package com.poulpinou.belotinator;

import android.app.Application;

import androidx.annotation.NonNull;

import com.poulpinou.belotinator.core.Storage;

public class BelotinatorApp extends Application {

    private static BelotinatorApp instance;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        // Initialised here (and not in an Activity) so that the storage is always ready,
        // even when Android restores the app directly on a screen after a process death.
        Storage.init(this.getFilesDir());
    }

    @NonNull
    public static BelotinatorApp get() {
        return instance;
    }
}
