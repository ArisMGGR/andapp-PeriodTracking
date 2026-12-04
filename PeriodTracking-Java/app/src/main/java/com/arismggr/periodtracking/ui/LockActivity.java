package com.arismggr.periodtracking.ui;

import android.os.Bundle;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.arismggr.periodtracking.R;

/** Covers the app until the user unlocks with their fingerprint or the phone's PIN / pattern. */
public class LockActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        LockableActivity.enableDarkEdgeToEdge(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lock);
        Ui.applyInsets(findViewById(R.id.root));
        findViewById(R.id.unlock_button).setOnClickListener(v -> unlock());

        // Back leaves the app instead of revealing the locked screen behind.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                moveTaskToBack(true);
            }
        });

        // Prompt right away.
        if (savedInstanceState == null) unlock();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!AppLock.needsUnlock(this)) close(); // the lock was turned off or already unlocked
    }

    private void unlock() {
        AppLock.authenticate(this, this::close);
    }

    @SuppressWarnings("deprecation")
    private void close() {
        finish();
        overridePendingTransition(0, 0);
    }
}
