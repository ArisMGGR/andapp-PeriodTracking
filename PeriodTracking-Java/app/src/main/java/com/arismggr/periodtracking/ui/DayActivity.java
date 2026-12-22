package com.arismggr.periodtracking.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;

import androidx.annotation.Nullable;

import com.arismggr.periodtracking.R;
import com.arismggr.periodtracking.data.AppStore;
import com.arismggr.periodtracking.data.Dates;
import com.arismggr.periodtracking.data.DayEntry;
import com.arismggr.periodtracking.data.Settings;
import com.arismggr.periodtracking.data.TagKind;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Everything logged for one day. Every change is saved right away; there is no Save button. */
public class DayActivity extends LockableActivity {
    public static final String EXTRA_DATE = "date";

    private AppStore store;
    private String date;
    private DayEntry entry;

    private MaterialSwitch periodSwitch;
    private View flowSection;
    private ChipGroup flowGroup;
    private ChipGroup symptomGroup;
    private ChipGroup moodGroup;
    private EditText noteInput;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        date = getIntent().getStringExtra(EXTRA_DATE);
        if (!Dates.isDateKey(date)) {
            finish();
            return;
        }
        store = AppStore.get(this);
        entry = store.entry(date);

        setContentView(R.layout.activity_day);
        Ui.applyInsets(findViewById(R.id.root));
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(Labels.dayTitle(this, date));
        toolbar.setNavigationOnClickListener(v -> finish());

        periodSwitch = findViewById(R.id.period_switch);
        flowSection = findViewById(R.id.flow_section);
        flowGroup = findViewById(R.id.flow_group);
        symptomGroup = findViewById(R.id.symptom_group);
        moodGroup = findViewById(R.id.mood_group);
        noteInput = findViewById(R.id.note_input);

        Ui.onSubmit(findViewById(R.id.symptom_input), label -> addAndSelect(TagKind.SYMPTOM, label));
        Ui.onSubmit(findViewById(R.id.mood_input), label -> addAndSelect(TagKind.MOOD, label));
        noteInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                entry.note = s.toString(); // saved when leaving the screen
            }
        });
        findViewById(R.id.clear_button).setOnClickListener(v -> confirmClear());

        render();
    }

    @Override
    protected void onPause() {
        super.onPause();
        // A tag still being typed is submitted when its field loses focus, which leaving the screen does not do.
        View focused = getCurrentFocus();
        if (isFinishing() && focused != null) focused.clearFocus();
        if (entry != null) store.saveEntry(entry);
    }

    private void save() {
        store.saveEntry(entry);
    }

    private void render() {
        periodSwitch.setOnCheckedChangeListener(null);
        periodSwitch.setChecked(entry.period);
        periodSwitch.setOnCheckedChangeListener((b, on) -> {
            entry.period = on;
            entry.flow = on ? (entry.flow != null ? entry.flow : DayEntry.FLOW_MEDIUM) : null;
            save();
            renderFlow();
        });
        renderFlow();
        renderTags(TagKind.SYMPTOM);
        renderTags(TagKind.MOOD);
        if (!noteInput.getText().toString().equals(entry.note)) noteInput.setText(entry.note);
    }

    private void renderFlow() {
        flowSection.setVisibility(entry.period ? View.VISIBLE : View.GONE);
        flowGroup.removeAllViews();
        for (String flow : DayEntry.FLOWS) {
            Chip chip = Ui.choiceChip(flowGroup, Labels.flow(this, flow), flow.equals(entry.flow));
            chip.setOnClickListener(v -> {
                entry.flow = flow;
                save();
                renderFlow();
            });
            flowGroup.addView(chip);
        }
    }

    private List<String> selected(TagKind kind) {
        return kind == TagKind.SYMPTOM ? entry.symptoms : entry.moods;
    }

    private void renderTags(TagKind kind) {
        ChipGroup group = kind == TagKind.SYMPTOM ? symptomGroup : moodGroup;
        Settings settings = store.settings();
        List<String> ids = new ArrayList<>(Arrays.asList(kind.builtIn()));
        for (Settings.CustomTag tag : settings.customTags(kind)) ids.add(tag.id);

        group.removeAllViews();
        for (String id : ids) {
            Chip chip = Ui.choiceChip(group, Labels.tag(this, settings, kind, id), selected(kind).contains(id));
            chip.setOnClickListener(v -> {
                List<String> list = selected(kind);
                if (list.contains(id)) list.remove(id);
                else list.add(id);
                chip.setChecked(list.contains(id));
                save();
            });
            group.addView(chip);
        }
    }

    /** Creates a custom tag (or reuses one with the same name) and selects it for this day. */
    private void addAndSelect(TagKind kind, String label) {
        String id = store.addCustomTag(kind, label);
        if (id == null) return;
        if (!selected(kind).contains(id)) selected(kind).add(id);
        save();
        renderTags(kind);
    }

    private void confirmClear() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.clear_day)
                .setMessage(R.string.clear_day_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.remove, (d, w) -> {
                    entry = new DayEntry(date);
                    store.clearEntry(date);
                    render();
                })
                .show();
    }
}
