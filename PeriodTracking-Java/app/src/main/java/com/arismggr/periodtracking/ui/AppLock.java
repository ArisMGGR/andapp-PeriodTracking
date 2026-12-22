package com.arismggr.periodtracking.ui;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.os.Bundle;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import com.arismggr.periodtracking.R;
import com.arismggr.periodtracking.data.AppStore;

/**
 * The optional fingerprint / PIN lock. It uses the phone's own screen lock (fingerprint, face,
 * PIN, pattern or password). The app locks at launch and again after being in the background
 * for {@link #RELOCK_AFTER_MS}, so a quick trip to the file picker does not lock it.
 */
public final class AppLock {
    static final int AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL;
    private static final long RELOCK_AFTER_MS = 60 * 1000;

    private static boolean unlocked;
    private static int startedActivities;
    private static long backgroundSince = -1;
    private static int timesReopened;

    private AppLock() {}

    /** Tracks when the whole app goes to the background and comes back. */
    public static void register(Application app) {
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityStarted(@NonNull Activity activity) {
                if (startedActivities++ == 0 && backgroundSince >= 0) {
                    if (SystemClock.elapsedRealtime() - backgroundSince >= RELOCK_AFTER_MS) unlocked = false;
                    backgroundSince = -1;
                    timesReopened++;
                }
            }

            @Override
            public void onActivityStopped(@NonNull Activity activity) {
                if (--startedActivities == 0 && !activity.isChangingConfigurations()) {
                    backgroundSince = SystemClock.elapsedRealtime();
                }
            }

            @Override
            public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle state) {}

            @Override
            public void onActivityResumed(@NonNull Activity activity) {}

            @Override
            public void onActivityPaused(@NonNull Activity activity) {}

            @Override
            public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle state) {}

            @Override
            public void onActivityDestroyed(@NonNull Activity activity) {}
        });
    }

    /** How often the app has come back from the background since it was started. */
    static int timesReopened() {
        return timesReopened;
    }

    static boolean needsUnlock(Context context) {
        return !unlocked && AppStore.get(context).settings().lockEnabled;
    }

    static void markUnlocked() {
        unlocked = true;
    }

    /** True if the phone has a fingerprint, face unlock, PIN, pattern or password set up. */
    static boolean canLock(Context context) {
        return BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS;
    }

    private static BiometricPrompt.PromptInfo promptInfo(Context context) {
        return new BiometricPrompt.PromptInfo.Builder()
                .setTitle(context.getString(R.string.lock_prompt))
                .setAllowedAuthenticators(AUTHENTICATORS)
                .build();
    }

    private static BiometricPrompt.AuthenticationCallback callback(Runnable onSuccess) {
        return new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                markUnlocked();
                onSuccess.run();
            }
        };
    }

    /** Shows the system unlock prompt and runs {@code onSuccess} if the user unlocks. */
    static void authenticate(FragmentActivity activity, Runnable onSuccess) {
        new BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback(onSuccess))
                .authenticate(promptInfo(activity));
    }

    static void authenticate(Fragment fragment, Runnable onSuccess) {
        new BiometricPrompt(fragment, ContextCompat.getMainExecutor(fragment.requireContext()), callback(onSuccess))
                .authenticate(promptInfo(fragment.requireContext()));
    }
}
