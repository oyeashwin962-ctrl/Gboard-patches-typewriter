package dev.jason.gboardpatches.extension.typewriter;

import android.content.Context;
import android.content.SharedPreferences;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

/**
 * Preferences for the Typewriter Effect feature.
 *
 * <p>Sound and animation default to on (the user explicitly selected this patch);
 * the experimental microphone glow overlay defaults to off because Gboard already
 * ships its own voice-typing glow animation, which this feature must not disturb.
 */
public final class GboardTypewriterSettings {
    public static final String PREF_KEY_SOUND_ENABLED = "pref_typewriter_sound_enabled";
    public static final String PREF_KEY_ANIMATION_ENABLED = "pref_typewriter_animation_enabled";
    public static final String PREF_KEY_VOLUME = "pref_typewriter_volume";
    public static final String PREF_KEY_MIC_GLOW_ENABLED = "pref_typewriter_mic_glow_enabled";

    public static final boolean DEFAULT_SOUND_ENABLED = true;
    public static final boolean DEFAULT_ANIMATION_ENABLED = true;
    public static final int DEFAULT_VOLUME = 70;
    public static final boolean DEFAULT_MIC_GLOW_ENABLED = false;

    private GboardTypewriterSettings() {
    }

    public static boolean readSoundEnabled(Context context) {
        return readBoolean(context, PREF_KEY_SOUND_ENABLED, DEFAULT_SOUND_ENABLED);
    }

    public static boolean readAnimationEnabled(Context context) {
        return readBoolean(context, PREF_KEY_ANIMATION_ENABLED, DEFAULT_ANIMATION_ENABLED);
    }

    public static boolean readMicGlowEnabled(Context context) {
        return readBoolean(context, PREF_KEY_MIC_GLOW_ENABLED, DEFAULT_MIC_GLOW_ENABLED);
    }

    public static int readVolume(Context context) {
        SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
        if (preferences == null) {
            return DEFAULT_VOLUME;
        }
        Object raw = preferences.getAll().get(PREF_KEY_VOLUME);
        int value = DEFAULT_VOLUME;
        if (raw instanceof Number number) {
            value = number.intValue();
        } else if (raw instanceof String text) {
            try {
                value = Integer.parseInt(text);
            } catch (NumberFormatException ignored) {
                value = DEFAULT_VOLUME;
            }
        }
        return Math.max(0, Math.min(100, value));
    }

    public static boolean writeSoundEnabled(Context context, boolean enabled) {
        return writeBoolean(context, PREF_KEY_SOUND_ENABLED, enabled);
    }

    public static boolean writeAnimationEnabled(Context context, boolean enabled) {
        return writeBoolean(context, PREF_KEY_ANIMATION_ENABLED, enabled);
    }

    public static boolean writeMicGlowEnabled(Context context, boolean enabled) {
        return writeBoolean(context, PREF_KEY_MIC_GLOW_ENABLED, enabled);
    }

    public static boolean writeVolume(Context context, int volume) {
        if (context == null) {
            return false;
        }
        SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
        if (preferences == null) {
            return false;
        }
        try {
            return preferences.edit()
                    .putInt(PREF_KEY_VOLUME, Math.max(0, Math.min(100, volume)))
                    .commit();
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    private static boolean readBoolean(Context context, String key, boolean fallback) {
        SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
        if (preferences == null) {
            return fallback;
        }
        Object raw = preferences.getAll().get(key);
        if (raw instanceof Boolean value) {
            return value;
        }
        if (raw instanceof String value) {
            if ("true".equalsIgnoreCase(value)) {
                return true;
            }
            if ("false".equalsIgnoreCase(value)) {
                return false;
            }
        }
        return fallback;
    }

    private static boolean writeBoolean(Context context, String key, boolean enabled) {
        if (context == null) {
            return false;
        }
        SharedPreferences preferences = GboardPatchesSettings.preferencesOrNull(context);
        if (preferences == null) {
            return false;
        }
        try {
            return preferences.edit().putBoolean(key, enabled).commit();
        } catch (RuntimeException unavailable) {
            return false;
        }
    }
}
