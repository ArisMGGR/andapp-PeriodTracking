package com.arismggr.periodtracking.ui;

import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.arismggr.periodtracking.R;
import com.arismggr.periodtracking.data.AppStore;

/** Covers the app until the user unlocks with their fingerprint or the phone's PIN / pattern. */
public class LockActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        LockableActivity.enableDarkEdgeToEdge(this);
        Appearance.applyTheme(this);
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
        if (!AppLock.canLock(this)) {
            // The phone no longer has a screen lock, so the prompt cannot work: turn the lock off and say why.
            AppStore.get(this).updateSettings(s -> s.lockEnabled = false);
            Toast.makeText(this, R.string.lock_turned_off, Toast.LENGTH_LONG).show();
            close();
            return;
        }
        AppLock.authenticate(this, this::close);
    }

    @SuppressWarnings("deprecation")
    private void close() {
        finish();
        overridePendingTransition(0, 0);
    }
}
