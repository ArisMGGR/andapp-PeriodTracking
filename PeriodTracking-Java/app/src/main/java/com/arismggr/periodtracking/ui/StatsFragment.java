package com.arismggr.periodtracking.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.arismggr.periodtracking.R;
import com.arismggr.periodtracking.data.DayEntry;
import com.arismggr.periodtracking.data.Prediction;
import com.arismggr.periodtracking.data.Settings;
import com.arismggr.periodtracking.data.TagKind;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class StatsFragment extends StoreFragment {
    private static final int HISTORY_ROWS = 12;
    private static final int TOP_SYMPTOMS = 5;

    private View root;

    public StatsFragment() {
        super(R.layout.fragment_stats);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        root = view;
        refresh();
    }

    private TextView text(int id) {
        return root.findViewById(id);
    }

    @Override
    protected void refresh() {
        Prediction p = store().prediction();
        Settings settings = store().settings();

        text(R.id.next_period_value).setText(p.nextStart != null ? Labels.date(requireContext(), p.nextStart) : "—");
        text(R.id.avg_cycle_value).setText(getResources().getQuantityString(R.plurals.days, p.avgCycle, p.avgCycle));
        text(R.id.avg_period_value).setText(getResources().getQuantityString(R.plurals.days, p.avgPeriod, p.avgPeriod));
        text(R.id.periods_logged_value).setText(String.valueOf(p.periods.size()));
        root.findViewById(R.id.defaults_note).setVisibility(p.usingDefaults ? View.VISIBLE : View.GONE);

        LayoutInflater inflater = LayoutInflater.from(requireContext());

        // Cycle history, newest first. cycleLengths[i - 1] is the cycle that ended when periods[i] started.
        LinearLayout history = root.findViewById(R.id.history_list);
        history.removeAllViews();
        int shown = Math.min(HISTORY_ROWS, p.periods.size() - 1);
        int longest = 1;
        for (int k = 0; k < shown; k++) longest = Math.max(longest, p.cycleLengths.get(p.cycleLengths.size() - 1 - k));
        for (int k = 0; k < shown; k++) {
            int i = p.periods.size() - 1 - k;
            Prediction.Period period = p.periods.get(i);
            int cycle = p.cycleLengths.get(i - 1);
            View row = inflater.inflate(R.layout.item_history, history, false);
            ((TextView) row.findViewById(R.id.history_date)).setText(getString(R.string.started, Labels.date(requireContext(), period.start)));
            float fraction = Math.min(1f, cycle / (float) longest);
            setWeight(row.findViewById(R.id.history_bar), fraction);
            setWeight(row.findViewById(R.id.history_rest), 1f - fraction);
            String detail = getResources().getQuantityString(R.plurals.cycle_length, cycle, cycle) + " · "
                    + getResources().getQuantityString(R.plurals.period_length, period.length, period.length);
            ((TextView) row.findViewById(R.id.history_detail)).setText(detail);
            history.addView(row);
        }
        if (shown <= 0) history.addView(muted(getString(R.string.history_empty)));

        // Most common symptoms
        Map<String, Integer> counts = new HashMap<>();
        for (DayEntry e : store().entries().values()) {
            for (String s : e.symptoms) counts.merge(s, 1, Integer::sum);
        }
        List<Map.Entry<String, Integer>> top = new ArrayList<>(counts.entrySet());
        top.sort((a, b) -> b.getValue() - a.getValue());
        LinearLayout symptoms = root.findViewById(R.id.symptom_list);
        symptoms.removeAllViews();
        for (Map.Entry<String, Integer> entry : top.subList(0, Math.min(TOP_SYMPTOMS, top.size()))) {
            View row = inflater.inflate(R.layout.item_symptom_count, symptoms, false);
            ((TextView) row.findViewById(R.id.symptom_name)).setText(Labels.tag(requireContext(), settings, TagKind.SYMPTOM, entry.getKey()));
            ((TextView) row.findViewById(R.id.symptom_count)).setText(String.valueOf(entry.getValue()));
            symptoms.addView(row);
        }
        if (top.isEmpty()) symptoms.addView(muted(getString(R.string.none_yet)));
    }

    private static void setWeight(View v, float weight) {
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) v.getLayoutParams();
        lp.weight = weight;
        v.setLayoutParams(lp);
    }

    private TextView muted(String message) {
        TextView t = new TextView(requireContext());
        t.setTextAppearance(R.style.Widget_PeriodTracking_Muted);
        t.setText(message);
        return t;
    }
}
