package com.liskovsoft.smartyoutubetv2.tv.ui.dumbsettings;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.DumbSettings;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.DumbSettings.Group;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.DumbSettings.Section;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.dumbsettings.DumbRowAdapter.Row;

import java.util.ArrayList;
import java.util.List;

/**
 * DumbTube: two-pane settings. Sections on the left, options on the right.<br/>
 * Lists (radio/checkbox) open inside the right pane. The option logic comes from the classic presenters
 * (see {@link DumbSettings}): after every change the section is rebuilt from them, so values are always fresh.
 */
public class DumbSettingsActivity extends LeanbackActivity {
    private static final long SECTION_SWITCH_DELAY_MS = 120;

    private RecyclerView mSectionsView;
    private RecyclerView mOptionsView;
    private TextView mPageTitle;
    private final DumbRowAdapter mSectionsAdapter = new DumbRowAdapter();
    private final DumbRowAdapter mOptionsAdapter = new DumbRowAdapter();
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private List<Section> mSections;
    private int mCurrentSection = -1;
    private List<Group> mGroups = new ArrayList<>();
    /**
     * Key of the list opened in the right pane, null when the section itself is shown
     */
    private String mOpenedCategoryKey;
    private String mFocusKeyAfterClose;
    private boolean mIsFirstResume = true;
    private int mPendingSection = -1;
    private final Runnable mSwitchSection = () -> {
        // Only when the user is really on that section (focus may pass over the list while views are rebuilt)
        if (mPendingSection >= 0 && mPendingSection != mCurrentSection
                && mSectionsView.hasFocus() && getFocusedPosition(mSectionsView) == mPendingSection) {
            showSection(mPendingSection);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dumb_settings);

        mSectionsView = findViewById(R.id.dumb_sections);
        mOptionsView = findViewById(R.id.dumb_options);
        mPageTitle = findViewById(R.id.dumb_page_title);

        mSectionsView.setLayoutManager(new LinearLayoutManager(this));
        mSectionsView.setAdapter(mSectionsAdapter);
        mSectionsView.setItemAnimator(null);
        mOptionsView.setLayoutManager(new LinearLayoutManager(this));
        mOptionsView.setAdapter(mOptionsAdapter);
        mOptionsView.setItemAnimator(null);

        mSections = DumbSettings.getSections();
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < mSections.size(); i++) {
            final int index = i;
            Section section = mSections.get(i);
            rows.add(Row.section(getString(section.titleResId), section.iconResId,
                    this::focusOptions,
                    () -> {
                        mPendingSection = index;
                        mHandler.removeCallbacks(mSwitchSection);
                        mHandler.postDelayed(mSwitchSection, SECTION_SWITCH_DELAY_MS);
                    }));
        }
        mSectionsAdapter.setRows(rows);

        openRequestedSection();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Already open (singleTask): jump to the section picked in the sidebar
        openRequestedSection();
    }

    private void openRequestedSection() {
        int requested = 0;
        for (int i = 0; i < mSections.size(); i++) {
            if (mSections.get(i).id == DumbSettings.getRequestedSection()) {
                requested = i;
                break;
            }
        }

        showSection(requested);
        focusRow(mSectionsView, mSectionsAdapter, requested);
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Back from a classic dialog opened by a button (speed, sign in, backup...): values may be changed
        if (!mIsFirstResume) {
            refresh();
        }
        mIsFirstResume = false;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT && mOptionsView.hasFocus()) {
            if (mOpenedCategoryKey != null) {
                closeList();
            } else {
                focusRow(mSectionsView, mSectionsAdapter, mCurrentSection);
            }
            return true;
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && mSectionsView.hasFocus()) {
            focusOptions();
            return true;
        }

        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        if (mOpenedCategoryKey != null) {
            closeList();
            return;
        }

        if (mOptionsView.hasFocus()) {
            focusRow(mSectionsView, mSectionsAdapter, mCurrentSection);
            return;
        }

        super.onBackPressed();
    }

    @Override
    public void finish() {
        DumbSettings.runOnFinish();
        super.finish();
    }

    @Override
    protected void onDestroy() {
        // FIX: closed without finish() (e.g. finishReally() from the view manager): apply the changes anyway.
        // runOnFinish() is idempotent.
        if (isFinishing()) {
            DumbSettings.runOnFinish();
        }
        mHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void showSection(int index) {
        mCurrentSection = index;
        mOpenedCategoryKey = null;
        mSectionsAdapter.setActivated(index);
        mGroups = DumbSettings.load(this, mSections.get(index).id);
        mPageTitle.setText(mSections.get(index).titleResId);
        renderSection();
        mOptionsView.scrollToPosition(0);
    }

    private void refresh() {
        if (mCurrentSection < 0) {
            return;
        }

        int focused = getFocusedPosition(mOptionsView);
        mGroups = DumbSettings.load(this, mSections.get(mCurrentSection).id);

        if (mOpenedCategoryKey != null) {
            OptionCategory category = findCategory(mOpenedCategoryKey);
            if (category != null) {
                renderList(category);
            } else {
                mOpenedCategoryKey = null;
                renderSection();
            }
        } else {
            renderSection();
        }

        if (focused >= 0) {
            focusRow(mOptionsView, mOptionsAdapter, focused);
        }
    }

    private void renderSection() {
        mPageTitle.setText(mSections.get(mCurrentSection).titleResId);
        List<Row> rows = new ArrayList<>();
        int focusPosition = -1;

        for (Group group : mGroups) {
            if (mGroups.size() > 1 && group.title != null) {
                rows.add(Row.header(group.title));
            }

            for (OptionCategory category : group.categories) {
                String key = DumbSettings.getKey(category);
                if (key.equals(mFocusKeyAfterClose)) {
                    focusPosition = rows.size();
                }
                rows.add(createCategoryRow(category));
            }
        }

        if (rows.isEmpty()) {
            rows.add(Row.header(getString(R.string.dumb_empty_section)));
        }

        mOptionsAdapter.setRows(rows);

        if (focusPosition >= 0) {
            mFocusKeyAfterClose = null;
            focusRow(mOptionsView, mOptionsAdapter, focusPosition);
        }
    }

    private Row createCategoryRow(OptionCategory category) {
        CharSequence title = DumbSettings.getTitle(category);
        List<OptionItem> options = category.options;

        switch (category.type) {
            case OptionCategory.TYPE_SINGLE_SWITCH: {
                OptionItem item = options.get(0);
                return Row.item(title, item.getDescription(), getString(item.isSelected() ? R.string.dumb_on : R.string.dumb_off), () -> {
                    item.onSelect(!item.isSelected());
                    refresh();
                });
            }
            case OptionCategory.TYPE_SINGLE_BUTTON: {
                OptionItem item = options.get(0);
                return Row.item(title, item.getDescription(), "›", () -> {
                    item.onSelect(true);
                    refresh();
                });
            }
            case OptionCategory.TYPE_RADIO_LIST: {
                CharSequence value = null;
                for (OptionItem item : options) {
                    if (item.isSelected()) {
                        value = item.getTitle();
                        break;
                    }
                }
                return Row.item(title, null, value, () -> openList(category));
            }
            case OptionCategory.TYPE_CHECKBOX_LIST: {
                int checked = 0;
                for (OptionItem item : options) {
                    if (item.isSelected()) {
                        checked++;
                    }
                }
                return Row.item(title, null, getString(R.string.dumb_checked_count, checked, options.size()), () -> openList(category));
            }
            default: // string list, long text
                return Row.item(title, null, "›", () -> openList(category));
        }
    }

    private void openList(OptionCategory category) {
        mOpenedCategoryKey = DumbSettings.getKey(category);
        renderList(category);
        mOptionsView.scrollToPosition(0);
        focusRow(mOptionsView, mOptionsAdapter, firstSelectedPosition(category));
    }

    private void closeList() {
        mFocusKeyAfterClose = mOpenedCategoryKey;
        mOpenedCategoryKey = null;
        renderSection();
    }

    private void renderList(OptionCategory category) {
        mPageTitle.setText(DumbSettings.getTitle(category));
        List<Row> rows = new ArrayList<>();

        for (OptionItem item : category.options) {
            switch (category.type) {
                case OptionCategory.TYPE_RADIO_LIST:
                    rows.add(Row.item(item.getTitle(), item.getDescription(), item.isSelected() ? "●" : null, () -> {
                        if (!item.isSelected()) {
                            item.onSelect(true);
                        }
                        // single choice: back to the section, like the TV system settings
                        mFocusKeyAfterClose = mOpenedCategoryKey;
                        mOpenedCategoryKey = null;
                        refreshSection();
                    }));
                    break;
                case OptionCategory.TYPE_CHECKBOX_LIST:
                    rows.add(Row.item(item.getTitle(), item.getDescription(), item.isSelected() ? "✓" : null, () -> {
                        toggleChecked(item);
                        refresh();
                    }));
                    break;
                default:
                    rows.add(Row.item(item.getTitle(), item.getDescription(), null, () -> {
                        item.onSelect(true);
                        refresh();
                    }));
                    break;
            }
        }

        mOptionsAdapter.setRows(rows);
    }

    private void refreshSection() {
        mGroups = DumbSettings.load(this, mSections.get(mCurrentSection).id);
        renderSection();
    }

    /**
     * Same rules as the classic dialog (AppPreferenceManager): required items and radio groups inside checkbox lists
     */
    private void toggleChecked(OptionItem item) {
        boolean select = !item.isSelected();

        if (select) {
            OptionItem[] required = item.getRequired();
            if (required != null) {
                for (OptionItem requiredItem : required) {
                    if (!requiredItem.isSelected()) {
                        MessageHelpers.showMessage(this, getString(R.string.require_checked, requiredItem.getTitle()));
                    }
                }
            }

            OptionItem[] radio = item.getRadio();
            if (radio != null) {
                for (OptionItem radioItem : radio) {
                    radioItem.onSelect(false);
                }
            }
        }

        item.onSelect(select);
    }

    private OptionCategory findCategory(String key) {
        for (Group group : mGroups) {
            for (OptionCategory category : group.categories) {
                if (DumbSettings.getKey(category).equals(key)) {
                    return category;
                }
            }
        }

        return null;
    }

    private static int firstSelectedPosition(OptionCategory category) {
        for (int i = 0; i < category.options.size(); i++) {
            if (category.options.get(i).isSelected()) {
                return i;
            }
        }

        return 0;
    }

    private void focusOptions() {
        focusRow(mOptionsView, mOptionsAdapter, 0);
    }

    private static int getFocusedPosition(RecyclerView recyclerView) {
        View focused = recyclerView.getFocusedChild();
        return focused != null ? recyclerView.getChildAdapterPosition(focused) : -1;
    }

    private static void focusRow(RecyclerView recyclerView, DumbRowAdapter adapter, int position) {
        int target = adapter.findFocusable(position);

        if (target < 0) {
            return;
        }

        recyclerView.scrollToPosition(target);
        recyclerView.post(() -> {
            RecyclerView.ViewHolder holder = recyclerView.findViewHolderForAdapterPosition(target);
            if (holder != null) {
                holder.itemView.requestFocus();
            }
        });
    }
}
