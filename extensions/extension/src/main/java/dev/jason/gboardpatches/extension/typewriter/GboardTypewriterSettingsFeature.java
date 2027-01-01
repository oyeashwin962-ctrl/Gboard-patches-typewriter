package dev.jason.gboardpatches.extension.typewriter;

import android.content.Context;
import android.util.Log;

import java.util.Arrays;
import java.util.Collections;

import dev.jason.gboardpatches.extension.R;
import dev.jason.gboardpatches.extension.settings.GboardPatchesFeatureAvailability;
import dev.jason.gboardpatches.extension.settings.GboardPatchesSettingsContract;
import dev.jason.gboardpatches.extension.settings.GboardSettingsText;

public final class GboardTypewriterSettingsFeature
        implements GboardPatchesSettingsContract.Feature {
    private static final String TAG = "GboardPatches";

    private final String title;
    private final String summary;
    private final String badge;
    private final String section;
    private final String soundTitle;
    private final String soundSummary;
    private final String animationTitle;
    private final String animationSummary;
    private final String volumeTitle;
    private final String volumeSummary;
    private final String micGlowTitle;
    private final String micGlowSummary;
    private final String glassTitle;
    private final String glassSummary;
    private final String themeTitle;
    private final String themeSummary;

    public GboardTypewriterSettingsFeature(Context context) {
        title = text(context, R.string.gboard_patches_typewriter_title);
        summary = text(context, R.string.gboard_patches_typewriter_summary);
        badge = text(context, R.string.gboard_patches_header_badge);
        section = text(context, R.string.gboard_patches_typewriter_section);
        soundTitle = text(context, R.string.gboard_patches_typewriter_sound_title);
        soundSummary = text(context, R.string.gboard_patches_typewriter_sound_summary);
        animationTitle = text(context, R.string.gboard_patches_typewriter_animation_title);
        animationSummary = text(context, R.string.gboard_patches_typewriter_animation_summary);
        volumeTitle = text(context, R.string.gboard_patches_typewriter_volume_title);
        volumeSummary = text(context, R.string.gboard_patches_typewriter_volume_summary);
        micGlowTitle = text(context, R.string.gboard_patches_typewriter_mic_glow_title);
        micGlowSummary = text(context, R.string.gboard_patches_typewriter_mic_glow_summary);
        glassTitle = text(context, R.string.gboard_patches_typewriter_glass_title);
        glassSummary = text(context, R.string.gboard_patches_typewriter_glass_summary);
        themeTitle = text(context, R.string.gboard_patches_typewriter_theme_title);
        themeSummary = text(context, R.string.gboard_patches_typewriter_theme_summary);
    }

    @Override
    public String getEntryTitle() {
        return title;
    }

    @Override
    public String getEntrySummary() {
        return summary;
    }

    @Override
    public boolean isAvailable(Context context) {
        return GboardPatchesFeatureAvailability.hasFeature(
                context, GboardPatchesFeatureAvailability.FEATURE_TYPEWRITER);
    }

    @Override
    public GboardPatchesSettingsContract.Screen buildScreen(
            GboardPatchesSettingsContract.FeatureHost host) {
        try {
            if (host == null || host.getContext() == null) {
                return errorScreen();
            }
            Context context = host.getContext();
            return new GboardPatchesSettingsContract.Screen(
                    title,
                    badge,
                    title,
                    summary,
                    Collections.emptyList(),
                    Collections.singletonList(new GboardPatchesSettingsContract.Section(
                            section,
                            Arrays.asList(
                                    new GboardPatchesSettingsContract.ToggleRow(
                                            soundTitle,
                                            soundSummary,
                                            true,
                                            GboardTypewriterSettings.readSoundEnabled(context),
                                            value -> GboardTypewriterSettings
                                                    .writeSoundEnabled(context, value)),
                                    new GboardPatchesSettingsContract.ToggleRow(
                                            animationTitle,
                                            animationSummary,
                                            true,
                                            GboardTypewriterSettings.readAnimationEnabled(context),
                                            value -> GboardTypewriterSettings
                                                    .writeAnimationEnabled(context, value)),
                                    new GboardPatchesSettingsContract.SliderRow(
                                            volumeTitle,
                                            volumeSummary,
                                            0,
                                            100,
                                            5,
                                            GboardTypewriterSettings.readVolume(context),
                                            true,
                                            value -> value + "%",
                                            value -> GboardTypewriterSettings
                                                    .writeVolume(context, value)),
                                    new GboardPatchesSettingsContract.ToggleRow(
                                            glassTitle,
                                            glassSummary,
                                            true,
                                            GboardTypewriterSettings.readGlassEnabled(context),
                                            value -> GboardTypewriterSettings
                                                    .writeGlassEnabled(context, value)),
                                    new GboardPatchesSettingsContract.SelectorRow(
                                            themeTitle,
                                            themeSummary,
                                            GboardTypewriterSettings.THEME_NAMES[
                                                    GboardTypewriterSettings.readTheme(context)],
                                            true,
                                            () -> GboardTypewriterSettings.writeTheme(context,
                                                    (GboardTypewriterSettings.readTheme(context) + 1)
                                                            % GboardTypewriterSettings.THEME_COUNT)),
                                    new GboardPatchesSettingsContract.ToggleRow(
                                            micGlowTitle,
                                            micGlowSummary,
                                            true,
                                            GboardTypewriterSettings.readMicGlowEnabled(context),
                                            value -> GboardTypewriterSettings
                                                    .writeMicGlowEnabled(context, value))))));
        } catch (Throwable failure) {
            Log.w(TAG, "Failed to render typewriter settings", failure);
            return errorScreen();
        }
    }

    private GboardPatchesSettingsContract.Screen errorScreen() {
        return new GboardPatchesSettingsContract.Screen(
                title,
                badge,
                title,
                summary,
                Collections.singletonList(new GboardPatchesSettingsContract.StatusBlock(
                        title,
                        summary,
                        GboardPatchesSettingsContract.StatusTone.WARNING)),
                Collections.emptyList());
    }

    private static String text(Context context, int resourceId) {
        return GboardSettingsText.get(context, resourceId);
    }
}
