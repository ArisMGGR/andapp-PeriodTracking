package com.arismggr.periodtracking.ui;

import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.arismggr.periodtracking.data.AppStore;

/** Base for screens that show personal data: covers them with the lock screen when the lock is on. */
public abstract class LockableActivity extends AppCompatActivity {
    private final Runnable settingsListener = this::protectRecentsPreview;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        enableDarkEdgeToEdge(this);
        Appearance.applyTheme(this);
        super.onCreate(savedInstanceState);
    }

    @Override
    protected void onStart() {
        super.onStart();
        AppStore.get(this).addListener(settingsListener);
        protectRecentsPreview();
    }

    @Override
    protected void onStop() {
        super.onStop();
        AppStore.get(this).removeListener(settingsListener);
    }

    /** While the lock is on, keeps this screen out of the preview on Android's Recents screen. */
    private void protectRecentsPreview() {
        boolean lock = AppStore.get(this).settings().lockEnabled;
        if (Build.VERSION.SDK_INT >= 33) {
            setRecentsScreenshotEnabled(!lock);
        } else if (lock) { // older versions can only do it by blocking screenshots as well
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    static void enableDarkEdgeToEdge(AppCompatActivity activity) {
        EdgeToEdge.enable(activity,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (AppLock.needsUnlock(this)) {
            startActivity(new Intent(this, LockActivity.class).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
        }
    }
}
