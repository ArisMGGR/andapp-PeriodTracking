package com.arismggr.periodtracking.ui;

import androidx.annotation.LayoutRes;
import androidx.fragment.app.Fragment;

import com.arismggr.periodtracking.data.AppStore;

/** A tab that redraws itself whenever the app's data changes while it is visible. */
abstract class StoreFragment extends Fragment {
    private final Runnable listener = this::refreshIfVisible;

    StoreFragment(@LayoutRes int layout) {
        super(layout);
    }

    protected AppStore store() {
        return AppStore.get(requireContext());
    }

    /** Fills the views from the current data. */
    protected abstract void refresh();

    private void refreshIfVisible() {
        if (getView() != null && !isHidden()) refresh();
    }

    @Override
    public void onStart() {
        super.onStart();
        store().addListener(listener);
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshIfVisible(); // also picks up a new date after midnight
    }

    @Override
    public void onStop() {
        super.onStop();
        store().removeListener(listener);
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) refreshIfVisible();
    }
}
