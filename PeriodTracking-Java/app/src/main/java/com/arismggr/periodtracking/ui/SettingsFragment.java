package com.arismggr.periodtracking.ui;

import android.Manifest;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.arismggr.periodtracking.R;
import com.arismggr.periodtracking.data.AppStore;
import com.arismggr.periodtracking.data.Backup;
import com.arismggr.periodtracking.data.Dates;
import com.arismggr.periodtracking.data.Settings;
import com.arismggr.periodtracking.data.TagKind;
import com.arismggr.periodtracking.service.Reminders;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

public class SettingsFragment extends StoreFragment {
    private static final String TAG = "Settings";
    /** Backups are small; anything far bigger is not one of ours. */
    private static final int MAX_BACKUP_BYTES = 20 * 1024 * 1024;

    private View root;
    private boolean notificationsDenied;

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                notificationsDenied = !granted;
                // Granted: reminders on. Refused: off (after an import or delete-all they may have been turned on).
                store().updateSettings(s -> s.reminderEnabled = granted);
                refresh();
            });

    private final ActivityResultLauncher<String> exportLauncher =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri != null) writeBackup(uri);
            });

    private final ActivityResultLauncher<String[]> importLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) readBackup(uri);
            });

    public SettingsFragment() {
        super(R.layout.fragment_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        root = view;
        stepper(R.id.days_minus, -1, true);
        stepper(R.id.days_plus, 1, true);
        stepper(R.id.hour_minus, -1, false);
        stepper(R.id.hour_plus, 1, false);
        Ui.onSubmit(view.findViewById(R.id.custom_symptom_input), label -> store().addCustomTag(TagKind.SYMPTOM, label));
        Ui.onSubmit(view.findViewById(R.id.custom_mood_input), label -> store().addCustomTag(TagKind.MOOD, label));
        view.findViewById(R.id.export_button).setOnClickListener(v ->
                exportLauncher.launch("period-tracking-backup-" + Dates.todayKey() + ".json"));
        view.findViewById(R.id.import_button).setOnClickListener(v -> confirmImport());
        view.findViewById(R.id.delete_all_button).setOnClickListener(v -> confirmDeleteAll());
        refresh();
    }

    private void stepper(int buttonId, int delta, boolean days) {
        root.findViewById(buttonId).setOnClickListener(v -> store().updateSettings(s -> {
            if (days) s.reminderDaysBefore = Math.max(0, Math.min(7, s.reminderDaysBefore + delta));
            else s.reminderHour = Math.max(0, Math.min(23, s.reminderHour + delta));
        }));
    }

    @Override
    protected void refresh() {
        Settings s = store().settings();

        MaterialSwitch reminder = root.findViewById(R.id.reminder_switch);
        reminder.setOnCheckedChangeListener(null);
        reminder.setChecked(s.reminderEnabled);
        reminder.setOnCheckedChangeListener((b, on) -> toggleReminder(on));
        root.findViewById(R.id.notifications_denied).setVisibility(notificationsDenied ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.reminder_options).setVisibility(s.reminderEnabled ? View.VISIBLE : View.GONE);
        ((TextView) root.findViewById(R.id.days_value)).setText(String.valueOf(s.reminderDaysBefore));
        ((TextView) root.findViewById(R.id.hour_value)).setText(String.format(java.util.Locale.ROOT, "%02d:00", s.reminderHour));
        root.findViewById(R.id.days_minus).setEnabled(s.reminderDaysBefore > 0);
        root.findViewById(R.id.days_plus).setEnabled(s.reminderDaysBefore < 7);
        root.findViewById(R.id.hour_minus).setEnabled(s.reminderHour > 0);
        root.findViewById(R.id.hour_plus).setEnabled(s.reminderHour < 23);

        MaterialSwitch lock = root.findViewById(R.id.lock_switch);
        lock.setOnCheckedChangeListener(null);
        lock.setChecked(s.lockEnabled);
        lock.setOnCheckedChangeListener((b, on) -> toggleLock(on));

        ChipGroup languages = root.findViewById(R.id.language_group);
        languages.removeAllViews();
        String[][] options = {
                {Settings.LANGUAGE_SYSTEM, getString(R.string.language_system)},
                {Settings.LANGUAGE_EN, getString(R.string.language_en)},
                {Settings.LANGUAGE_EL, getString(R.string.language_el)},
        };
        for (String[] option : options) {
            Chip chip = Ui.choiceChip(languages, option[1], option[0].equals(s.language));
            chip.setOnClickListener(v -> setLanguage(option[0]));
            languages.addView(chip);
        }

        renderAppearance(s);
        renderCustomTags(R.id.custom_symptom_group, TagKind.SYMPTOM, s);
        renderCustomTags(R.id.custom_mood_group, TagKind.MOOD, s);
    }

    // ----- Appearance -----

    private void renderAppearance(Settings s) {
        float density = getResources().getDisplayMetrics().density;
        int icon = Math.round(20 * density);
        Appearance.Palette palette = Appearance.palette(s.markerColor);

        ChipGroup characters = root.findViewById(R.id.character_group);
        characters.removeAllViews();
        for (String id : Settings.CHARACTERS) {
            Appearance.Character character = Appearance.character(id);
            boolean locked = "black_cat".equals(id) && !s.catUnlocked;
            Chip chip = Ui.choiceChip(characters, lockLabel(getString(character.name), locked), id.equals(s.character));
            if (character.picture != 0) {
                chip.setChipIconResource(character.picture);
                chip.setChipIconSize(28 * density);
                chip.setChipIconTint(null);
                chip.setChipIconVisible(true);
            }
            chip.setOnClickListener(v -> {
                if (locked) {
                    refresh(); // keep the old pick checked until the password is right
                    askPassword(Settings.CAT_PASSWORD, () -> store().updateSettings(x -> {
                        x.catUnlocked = true;
                        x.character = id;
                    }));
                } else {
                    pick(x -> x.character = id);
                }
            });
            characters.addView(chip);
        }

        ChipGroup colors = root.findViewById(R.id.color_group);
        colors.removeAllViews();
        for (String id : Settings.MARKER_COLORS) {
            boolean selected = id.equals(s.markerColor);
            Chip chip = Ui.choiceChip(colors, getString(Appearance.colorName(id)), selected);
            chip.setChipIcon(new MarkerDrawable("circle", selected ? Color.WHITE : Appearance.palette(id).medium, icon));
            if (selected) {
                chip.setChipBackgroundColor(ColorStateList.valueOf(Appearance.palette(id).medium));
                chip.setChipStrokeColor(ColorStateList.valueOf(Appearance.palette(id).medium));
            }
            chip.setChipIconTint(null);
            chip.setChipIconVisible(true);
            chip.setOnClickListener(v -> setMarkerColor(id));
            colors.addView(chip);
        }

        ChipGroup shapes = root.findViewById(R.id.shape_group);
        shapes.removeAllViews();
        for (String id : Settings.MARKER_SHAPES) {
            boolean selected = id.equals(s.markerShape);
            boolean locked = "heart".equals(id) && !s.heartUnlocked;
            Chip chip = Ui.choiceChip(shapes, lockLabel(getString(Appearance.shapeName(id)), locked), selected);
            chip.setChipIcon(new MarkerDrawable(id, selected ? Color.WHITE : palette.medium, icon));
            if (selected) {
                chip.setChipBackgroundColor(ColorStateList.valueOf(palette.medium));
                chip.setChipStrokeColor(ColorStateList.valueOf(palette.medium));
            }
            chip.setChipIconTint(null);
            chip.setChipIconVisible(true);
            chip.setOnClickListener(v -> {
                if (locked) {
                    refresh();
                    askPassword(Settings.HEART_PASSWORD, () -> store().updateSettings(x -> {
                        x.heartUnlocked = true;
                        x.markerShape = id;
                    }));
                } else {
                    pick(x -> x.markerShape = id);
                }
            });
            shapes.addView(chip);
        }
    }

    /** Saves a chip's pick and redraws the chips: tapping the one already picked would otherwise uncheck it. */
    private void pick(AppStore.SettingsEditor editor) {
        store().updateSettings(editor);
        refresh();
    }

    private static String lockLabel(String name, boolean locked) {
        return locked ? name + " 🔒" : name;
    }

    /**
     * Asks for an unlock password; runs {@code onUnlocked} once it is right, or straight away if
     * this build has no password set.
     */
    private void askPassword(String password, Runnable onUnlocked) {
        if (password.isEmpty()) {
            onUnlocked.run();
            return;
        }
        EditText input = new EditText(requireContext());
        input.setSingleLine(true); // before the input type: it would undo the password dots
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setHint(R.string.unlock_hint);
        FrameLayout box = new FrameLayout(requireContext());
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 3, pad, 0);
        box.addView(input);
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.unlock_title)
                .setMessage(R.string.unlock_message)
                .setView(box)
                .setPositiveButton(R.string.unlock, null)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        Runnable check = () -> {
            if (Settings.passwordMatches(input.getText().toString(), password)) {
                dialog.dismiss();
                onUnlocked.run();
            } else {
                input.setError(getString(R.string.unlock_wrong));
                input.selectAll();
            }
        };
        input.setOnEditorActionListener((v, actionId, event) -> {
            check.run();
            return true;
        });
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> check.run());
            input.requestFocus();
        });
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        dialog.show();
    }

    /** The colour is the whole app's accent, so the screen is rebuilt in the new theme. */
    private void setMarkerColor(String id) {
        if (id.equals(store().settings().markerColor)) {
            refresh(); // the tap unchecked the chip
            return;
        }
        store().updateSettings(x -> x.markerColor = id);
        requireActivity().recreate();
    }

    private void renderCustomTags(int groupId, TagKind kind, Settings s) {
        ChipGroup group = root.findViewById(groupId);
        group.removeAllViews();
        for (Settings.CustomTag tag : s.customTags(kind)) {
            Chip chip = Ui.removableChip(group, tag.label);
            chip.setCloseIconContentDescription(getString(R.string.delete) + " " + tag.label);
            View.OnClickListener remove = v -> new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.delete)
                    .setMessage(getString(R.string.delete_tag_confirm, tag.label))
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.delete, (d, w) -> store().removeCustomTag(kind, tag.id))
                    .show();
            chip.setOnClickListener(remove);
            chip.setOnCloseIconClickListener(remove);
            group.addView(chip);
        }
    }

    // ----- Reminders -----

    private void toggleReminder(boolean on) {
        if (on) {
            Context c = requireContext();
            if (Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(c)) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
                refresh(); // the switch stays off until permission is granted
                return;
            }
            if (!Reminders.canNotify(c)) {
                notificationsDenied = true;
                refresh();
                return;
            }
            notificationsDenied = false;
        }
        store().updateSettings(s -> s.reminderEnabled = on);
        refresh();
    }

    /**
     * Import and delete-all replace the settings, which can turn reminders back on: ask for the
     * notification permission as at launch, and turn reminders off if it is not allowed.
     */
    private void recheckReminder() {
        Context c = requireContext();
        if (!store().settings().reminderEnabled || Reminders.canNotify(c)) return;
        if (Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            notificationsDenied = true;
            store().updateSettings(s -> s.reminderEnabled = false);
        }
    }

    // ----- Lock -----

    private void toggleLock(boolean on) {
        if (!on) {
            store().updateSettings(s -> s.lockEnabled = false);
            return;
        }
        refresh(); // the switch stays off until the user has unlocked once
        if (!AppLock.canLock(requireContext())) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.security)
                    .setMessage(R.string.lock_unavailable)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        // Confirm the user can actually unlock before turning the lock on.
        AppLock.authenticate(this, () -> store().updateSettings(s -> s.lockEnabled = true));
    }

    // ----- Language -----

    private void setLanguage(String language) {
        pick(s -> s.language = language);
        LocaleHelper.apply(language); // recreates the screen in the new language
    }

    // ----- Backup -----

    private void message(int title, String text) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setMessage(text)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void writeBackup(Uri uri) {
        String json = Backup.serialize(store().entries(), store().settings(), Instant.now());
        try (OutputStream out = requireContext().getContentResolver().openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("No output stream");
            out.write(json.getBytes(StandardCharsets.UTF_8));
            Toast.makeText(requireContext(), R.string.export_done, Toast.LENGTH_SHORT).show();
        } catch (IOException | SecurityException e) {
            Log.e(TAG, "Export failed", e);
            message(R.string.backup, getString(R.string.export_failed));
        }
    }

    private void confirmImport() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.import_data)
                .setMessage(R.string.import_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.import_data, (d, w) ->
                        importLauncher.launch(new String[]{"application/json", "text/plain", "application/octet-stream"}))
                .show();
    }

    private void readBackup(Uri uri) {
        Backup.Data data;
        try {
            data = Backup.parse(readText(uri));
        } catch (Backup.BackupException e) {
            message(R.string.backup, getString("newerVersion".equals(e.reason) ? R.string.import_newer : R.string.import_failed));
            return;
        } catch (IOException | SecurityException e) {
            Log.e(TAG, "Import failed", e);
            message(R.string.backup, getString(R.string.import_failed));
            return;
        }
        // Keep this phone's lock setting: a backup from another phone shouldn't lock or unlock this one.
        data.settings.lockEnabled = store().settings().lockEnabled;
        String oldLanguage = store().settings().language;
        String oldColor = store().settings().markerColor;
        store().replaceAll(data.entries, data.settings);
        recheckReminder();

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.backup)
                .setMessage(getResources().getQuantityString(R.plurals.import_done, data.entries.size(), data.entries.size()))
                .setPositiveButton(android.R.string.ok, null)
                .setOnDismissListener(d -> {
                    if (!oldLanguage.equals(data.settings.language)) LocaleHelper.apply(data.settings.language);
                    else if (!oldColor.equals(data.settings.markerColor)) requireActivity().recreate();
                })
                .show();
    }

    private String readText(Uri uri) throws IOException {
        try (InputStream in = requireContext().getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("No input stream");
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) != -1) {
                buffer.write(chunk, 0, n);
                if (buffer.size() > MAX_BACKUP_BYTES) throw new IOException("File too large");
            }
            return buffer.toString(StandardCharsets.UTF_8.name());
        }
    }

    private void confirmDeleteAll() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_all)
                .setMessage(R.string.delete_all_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    String oldLanguage = store().settings().language;
                    String oldColor = store().settings().markerColor;
                    store().deleteAll();
                    recheckReminder();
                    if (!Settings.LANGUAGE_SYSTEM.equals(oldLanguage)) LocaleHelper.apply(Settings.LANGUAGE_SYSTEM);
                    else if (!oldColor.equals(store().settings().markerColor)) requireActivity().recreate();
                })
                .show();
    }
}
