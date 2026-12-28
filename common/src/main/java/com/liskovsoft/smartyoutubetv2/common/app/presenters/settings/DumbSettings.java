package com.liskovsoft.smartyoutubetv2.common.app.presenters.settings;

import android.content.Context;

import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.DumbSettingsView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.common.utils.AppDialogUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * DumbTube: data for the two-pane settings screen.<br/>
 * The options are still built by the classic settings presenters (all the pref logic is reused):
 * their output is captured and regrouped into new sections. Rare options go to "Advanced".
 */
public class DumbSettings {
    public static final int SECTION_PLAYBACK = 0;
    public static final int SECTION_APPEARANCE = 1;
    public static final int SECTION_GENERAL = 2;
    public static final int SECTION_SUBTITLES = 3;
    public static final int SECTION_CONTENT = 4;
    public static final int SECTION_ACCOUNT = 5;
    public static final int SECTION_ADVANCED = 6;
    public static final int SECTION_ABOUT = 7;

    private static final int FILTER_ALL = 0;
    private static final int FILTER_MAIN = 1;
    private static final int FILTER_ADVANCED = 2;

    private static int sRequestedSection;
    private static final Map<String, Runnable> sOnFinish = new LinkedHashMap<>();

    public static class Section {
        public final int id;
        public final int titleResId;
        public final int iconResId;

        Section(int id, int titleResId, int iconResId) {
            this.id = id;
            this.titleResId = titleResId;
            this.iconResId = iconResId;
        }
    }

    public static class Group {
        public final CharSequence title;
        public final List<OptionCategory> categories;

        Group(CharSequence title, List<OptionCategory> categories) {
            this.title = title;
            this.categories = categories;
        }
    }

    private interface Source {
        void show(Context context);
    }

    private static final List<Section> SECTIONS = Collections.unmodifiableList(Arrays.asList(
            new Section(SECTION_PLAYBACK, R.string.dumb_settings_playback, R.drawable.settings_player),
            new Section(SECTION_APPEARANCE, R.string.dumb_settings_appearance, R.drawable.settings_main_ui),
            new Section(SECTION_GENERAL, R.string.dumb_settings_general, R.drawable.settings_app),
            new Section(SECTION_SUBTITLES, R.string.dumb_settings_subtitles, R.drawable.settings_subtitles),
            new Section(SECTION_CONTENT, R.string.dumb_settings_content, R.drawable.settings_block),
            new Section(SECTION_ACCOUNT, R.string.dumb_settings_account, R.drawable.settings_account),
            new Section(SECTION_ADVANCED, R.string.dumb_settings_advanced, R.drawable.settings_app),
            new Section(SECTION_ABOUT, R.string.dumb_settings_about, R.drawable.settings_about)
    ));

    // Categories that stay in the main sections. Everything else from the same presenter goes to "Advanced".
    private static final Set<Integer> PLAYER_MAIN_IDS = new HashSet<>(Arrays.asList(
            AppDialogUtil.VIDEO_PRESETS_ID,
            AppDialogUtil.VIDEO_BUFFER_ID,
            AppDialogUtil.AUDIO_LANGUAGE_ID,
            AppDialogUtil.PLAYER_REPEAT_ID
    ));
    private static final int[] PLAYER_MAIN_TITLES = {R.string.video_speed};
    private static final Set<Integer> GENERAL_MAIN_IDS = new HashSet<>(Collections.singletonList(
            AppDialogUtil.BACKGROUND_PLAYBACK_ID
    ));
    private static final int[] GENERAL_MAIN_TITLES = {
            R.string.boot_to_section, R.string.side_panel_sections, R.string.hide_unwanted_content, R.string.header_history
    };
    // SponsorBlock: fine tuning goes to "Advanced"
    private static final int[] SPONSORBLOCK_ADVANCED_TITLES = {
            R.string.sponsor_color_markers, R.string.ignore_short_segments, R.string.player_other
    };
    // Never shown: web links that can't be opened on a TV, multi-account options (one Google account)
    private static final int[] HIDDEN_TITLES = {
            R.string.content_block_status, R.string.about_sponsorblock, R.string.dearrow_status, R.string.about_dearrow,
            R.string.multi_profiles, R.string.select_account_on_boot
    };
    private static final int[] UI_MAIN_TITLES = {
            R.string.color_scheme, R.string.card_preview, R.string.cards_style, R.string.scale_ui, R.string.video_grid_scale
    };

    public static List<Section> getSections() {
        return SECTIONS;
    }

    /**
     * Open the settings screen on the given section
     */
    public static void open(Context context, int sectionId) {
        sRequestedSection = sectionId;
        ViewManager.instance(context).startView(DumbSettingsView.class);
    }

    public static int getRequestedSection() {
        return sRequestedSection;
    }

    /**
     * Build the content of a section. Must be called on the main thread.
     */
    public static List<Group> load(Context context, int sectionId) {
        List<Group> groups = new ArrayList<>();

        switch (sectionId) {
            case SECTION_PLAYBACK:
                add(groups, context, "player", c -> PlayerSettingsPresenter.instance(c).show(), FILTER_MAIN);
                add(groups, context, "afr", c -> AutoFrameRateSettingsPresenter.instance(c).show(), FILTER_ALL);
                break;
            case SECTION_APPEARANCE:
                add(groups, context, "ui", c -> MainUISettingsPresenter.instance(c).show(), FILTER_MAIN);
                break;
            case SECTION_GENERAL:
                add(groups, context, "general", c -> GeneralSettingsPresenter.instance(c).show(), FILTER_MAIN);
                add(groups, context, "language", c -> LanguageSettingsPresenter.instance(c).show(), FILTER_ALL);
                break;
            case SECTION_SUBTITLES:
                add(groups, context, "subtitles", c -> SubtitleSettingsPresenter.instance(c).show(), FILTER_ALL);
                break;
            case SECTION_CONTENT:
                add(groups, context, "sponsorblock", c -> SponsorBlockSettingsPresenter.instance(c).show(), FILTER_MAIN);
                add(groups, context, "dearrow", c -> DeArrowSettingsPresenter.instance(c).show(), FILTER_ALL);
                break;
            case SECTION_ACCOUNT:
                add(groups, context, "account", c -> AccountSettingsPresenter.instance(c).show(), FILTER_ALL);
                add(groups, context, "backup", c -> BackupSettingsPresenter.instance(c).show(), FILTER_ALL);
                break;
            case SECTION_ADVANCED:
                add(groups, context, "player", c -> PlayerSettingsPresenter.instance(c).show(), FILTER_ADVANCED);
                add(groups, context, "ui", c -> MainUISettingsPresenter.instance(c).show(), FILTER_ADVANCED);
                add(groups, context, "general", c -> GeneralSettingsPresenter.instance(c).show(), FILTER_ADVANCED);
                add(groups, context, "sponsorblock", c -> SponsorBlockSettingsPresenter.instance(c).show(), FILTER_ADVANCED);
                add(groups, context, "search", c -> SearchSettingsPresenter.instance(c).show(), FILTER_ALL);
                break;
            case SECTION_ABOUT:
                add(groups, context, "about", c -> AboutSettingsPresenter.instance(c).show(), FILTER_ALL);
                break;
        }

        return groups;
    }

    /**
     * Run the 'on close' actions of the presenters (apply changes, restart if needed...)
     */
    public static void runOnFinish() {
        List<Runnable> actions = new ArrayList<>(sOnFinish.values());
        sOnFinish.clear();

        for (Runnable action : actions) {
            try {
                action.run();
            } catch (Exception e) {
                // one failing action must not block the others
            }
        }
    }

    /**
     * Key used to find the same category again after a refresh
     */
    public static String getKey(OptionCategory category) {
        return category.type + ":" + getTitle(category);
    }

    public static CharSequence getTitle(OptionCategory category) {
        if (category.title != null) {
            return category.title;
        }

        if (category.options != null && !category.options.isEmpty()) {
            return category.options.get(0).getTitle();
        }

        return "";
    }

    private static void add(List<Group> groups, Context context, String key, Source source, int filter) {
        AppDialogPresenter presenter = AppDialogPresenter.instance(context);
        final Group[] result = new Group[1];

        presenter.startCapture((title, categories, onFinish) -> {
            if (onFinish != null) {
                sOnFinish.put(key, onFinish);
            }
            result[0] = new Group(title, filter(context, key, categories, filter));
        });

        try {
            source.show(context);
        } catch (Exception e) {
            // A broken presenter must not take down the whole settings screen: skip its group
            result[0] = null;
        } finally {
            // the presenter didn't call showDialog() synchronously: don't hijack the next real dialog
            presenter.cancelCapture();
        }

        if (result[0] != null && !result[0].categories.isEmpty()) {
            groups.add(result[0]);
        }
    }

    private static List<OptionCategory> filter(Context context, String key, List<OptionCategory> categories, int filter) {
        List<OptionCategory> result = new ArrayList<>();

        for (OptionCategory category : categories) {
            if (!isSupported(category) || matchesTitle(context, category, HIDDEN_TITLES)) {
                continue;
            }

            if (filter == FILTER_ALL) {
                result.add(category);
                continue;
            }

            boolean isMain = isMain(context, key, category);

            if ((filter == FILTER_MAIN) == isMain) {
                result.add(category);
            }
        }

        return result;
    }

    private static boolean isSupported(OptionCategory category) {
        return category.options != null && !category.options.isEmpty()
                && category.type != OptionCategory.TYPE_CHAT && category.type != OptionCategory.TYPE_COMMENTS;
    }

    private static boolean isMain(Context context, String key, OptionCategory category) {
        switch (key) {
            case "player":
                return PLAYER_MAIN_IDS.contains(category.id) || matchesTitle(context, category, PLAYER_MAIN_TITLES);
            case "general":
                return GENERAL_MAIN_IDS.contains(category.id) || matchesTitle(context, category, GENERAL_MAIN_TITLES);
            case "ui":
                return matchesTitle(context, category, UI_MAIN_TITLES);
            case "sponsorblock":
                return !matchesTitle(context, category, SPONSORBLOCK_ADVANCED_TITLES);
            default:
                return true;
        }
    }

    private static boolean matchesTitle(Context context, OptionCategory category, int[] titleResIds) {
        String title = String.valueOf(getTitle(category));

        for (int resId : titleResIds) {
            if (title.equals(context.getString(resId))) {
                return true;
            }
        }

        return false;
    }
}
