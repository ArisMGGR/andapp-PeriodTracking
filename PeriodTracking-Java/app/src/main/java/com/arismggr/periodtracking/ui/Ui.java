package com.arismggr.periodtracking.ui;

import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.arismggr.periodtracking.R;
import com.google.android.material.chip.Chip;

/** Small helpers shared by the screens. */
final class Ui {
    private Ui() {}

    /** Pads the root view so content stays clear of the status bar, navigation bar and keyboard. */
    static void applyInsets(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return WindowInsetsCompat.CONSUMED;
        });
    }

    /** A selectable chip (red when selected). */
    static Chip choiceChip(ViewGroup parent, String label, boolean checked) {
        Chip chip = (Chip) LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chip, parent, false);
        chip.setText(label);
        chip.setChecked(checked);
        return chip;
    }

    /** A chip with a close (x) icon. */
    static Chip removableChip(ViewGroup parent, String label) {
        Chip chip = (Chip) LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chip_input, parent, false);
        chip.setText(label);
        return chip;
    }

    interface TextSubmitted {
        void submit(String text);
    }

    /** Calls {@code onSubmit} with the trimmed text when the user presses Done or leaves the field, then clears it. */
    static void onSubmit(EditText input, TextSubmitted onSubmit) {
        Runnable submit = () -> {
            String text = input.getText().toString().trim();
            input.setText("");
            if (!text.isEmpty()) onSubmit.submit(text);
        };
        input.setOnEditorActionListener((v, actionId, event) -> {
            boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_DONE || enter) {
                submit.run();
                return true;
            }
            return false;
        });
        input.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) submit.run();
        });
    }
}
