package dev.jason.gboardpatches.extension.typewriter;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;

import java.util.Random;

import dev.jason.gboardpatches.extension.settings.GboardPatchesSettings;

/**
 * Typewriter Effect runtime.
 *
 * <p>Hooked as a passive observer at the start of
 * {@code InputView.dispatchTouchEvent(MotionEvent)}: it never consumes, rewrites,
 * or delays the event, so Gboard's own key handling, voice typing (microphone)
 * UI and its purple glow wave animation run exactly as before.
 *
 * <p>Touches in the top toolbar strip (where the microphone button lives) are
 * ignored for sound/animation, so tapping the mic never plays a clack and never
 * animates the toolbar. An optional, default-off overlay can draw a purple glow
 * wave along the top edge when the mic area is tapped, for builds where
 * Gboard's own glow animation is missing; it is purely decorative, does not
 * intercept touches, and removes itself.
 *
 * <p>Animation limitation: Gboard draws most keys on a shared canvas rather
 * than as individual child views. When the touched child view is a single key
 * it is pressed like a typewriter key lever (quick dip + spring back); when the
 * keys are canvas-drawn the whole keyboard surface dips subtly instead. True
 * per-key animation is not reachable through the available patch points.
 */
public final class GboardTypewriterRuntime {
    private static final long SETTINGS_CACHE_MS = 500L;
    private static final long MIN_SOUND_INTERVAL_MS = 28L;
    private static final float TOOLBAR_STRIP_DP = 56f;
    private static final float MIC_AREA_WIDTH_FRACTION = 0.22f;

    private static final Random RANDOM = new Random();

    private static SoundPool soundPool;
    private static int[] clackIds;
    private static int spaceId;
    private static int enterId;
    private static boolean soundsLoaded;
    private static boolean soundDisabled;
    private static boolean effectDisabled;

    private static long lastSettingsReadMs = -SETTINGS_CACHE_MS;
    private static boolean cachedSoundEnabled;
    private static boolean cachedAnimationEnabled;
    private static boolean cachedMicGlowEnabled;
    private static boolean cachedGlassEnabled = true;
    private static int cachedTheme = GboardTypewriterSettings.DEFAULT_THEME;
    private static View glassShineView;
    private static GradientDrawable glassDrawable;
    private static int glassDrawableTheme = -1;
    private static int glassDrawableSize;
    private static int cachedVolume = GboardTypewriterSettings.DEFAULT_VOLUME;
    private static long lastSoundMs;

    private GboardTypewriterRuntime() {
    }

    /** Passive observer entry point injected by the bytecode patch. */
    public static void onTouch(View inputView, MotionEvent event) {
        // Absolute safety net: this observer runs inside Gboard's touch
        // dispatch. Nothing here may ever crash the keyboard; any failure
        // disables the effect for the rest of the process instead.
        if (effectDisabled) {
            return;
        }
        try {
            onTouchInternal(inputView, event);
        } catch (Throwable failure) {
            effectDisabled = true;
        }
    }

    private static void onTouchInternal(View inputView, MotionEvent event) {
        if (inputView == null || event == null) {
            return;
        }
        int action = event.getActionMasked();
        if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_POINTER_DOWN) {
            return;
        }
        Context context = inputView.getContext();
        if (context == null || !GboardPatchesSettings.isUserUnlocked(context)) {
            return;
        }
        refreshSettings(context);
        if (!cachedSoundEnabled && !cachedAnimationEnabled && !cachedMicGlowEnabled
                && !cachedGlassEnabled) {
            return;
        }

        int pointerIndex = event.getActionIndex();
        float x = event.getX(pointerIndex);
        float y = event.getY(pointerIndex);
        float density = inputView.getResources().getDisplayMetrics().density;
        boolean inToolbarStrip = y < TOOLBAR_STRIP_DP * density;

        if (inToolbarStrip) {
            // Microphone / toolbar area: never clack, never animate. Optionally
            // show the decorative purple glow wave along the top edge.
            if (cachedMicGlowEnabled
                    && x > inputView.getWidth() * (1f - MIC_AREA_WIDTH_FRACTION)) {
                showMicGlowWave(inputView, density);
            }
            return;
        }

        if (cachedSoundEnabled) {
            playKeySound(context, inputView, x, y);
        }
        if (cachedAnimationEnabled) {
            animateKeyPress(inputView, x, y, density);
        }
        if (cachedGlassEnabled) {
            showGlassShine(inputView, x, y, density);
        }
    }

    // ------------------------------------------------------------------ sound

    private static void playKeySound(Context context, View inputView, float x, float y) {
        if (soundDisabled) {
            return;
        }
        try {
            playKeySoundInternal(context, inputView, x, y);
        } catch (Throwable failure) {
            // Sound is decorative: disable it permanently, keep typing.
            soundDisabled = true;
        }
    }

    private static void playKeySoundInternal(Context context, View inputView, float x, float y) {
        long now = SystemClock.elapsedRealtime();
        if (now - lastSoundMs < MIN_SOUND_INTERVAL_MS) {
            return;
        }
        AudioManager audioManager =
                (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null
                && audioManager.getRingerMode() == AudioManager.RINGER_MODE_SILENT) {
            return;
        }
        ensureSoundPool(context);
        if (soundPool == null || !soundsLoaded) {
            return;
        }
        lastSoundMs = now;
        float volume = cachedVolume / 100f;
        int soundId = pickSoundId(inputView, x, y);
        if (soundId != 0) {
            float rate = 0.96f + RANDOM.nextFloat() * 0.08f;
            soundPool.play(soundId, volume, volume, 1, 0, rate);
        }
    }

    /**
     * Bottom-row centre plays the spacebar thock and bottom-row far right the
     * enter clack + margin bell; every other key cycles the clack variants.
     * Position is a heuristic because the observer does not know which logical
     * key was pressed.
     */
    private static int pickSoundId(View inputView, float x, float y) {
        int width = inputView.getWidth();
        int height = inputView.getHeight();
        if (width > 0 && height > 0 && y > height * 0.82f) {
            float xFraction = x / width;
            if (xFraction > 0.88f) {
                return enterId;
            }
            if (xFraction > 0.30f && xFraction < 0.70f) {
                return spaceId;
            }
        }
        if (clackIds == null || clackIds.length == 0) {
            return 0;
        }
        return clackIds[RANDOM.nextInt(clackIds.length)];
    }

    private static synchronized void ensureSoundPool(Context context) {
        if (soundPool != null || soundDisabled) {
            return;
        }
        try {
            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            SoundPool pool = new SoundPool.Builder()
                    .setMaxStreams(6)
                    .setAudioAttributes(attributes)
                    .build();
            Context appContext = context.getApplicationContext();
            if (appContext == null) {
                appContext = context;
            }
            // Resolve raw resources by name at runtime. Compiled extension
            // R ids are not guaranteed to match the ids assigned when the
            // resources are merged into the patched Gboard APK, and loading
            // a stale id throws Resources.NotFoundException inside touch
            // dispatch, which crashes the keyboard.
            int[] loadedClacks = new int[4];
            for (int i = 0; i < loadedClacks.length; i++) {
                loadedClacks[i] = loadRawByName(pool, appContext,
                        "gboard_patches_typewriter_clack_" + (i + 1));
            }
            int loadedSpace = loadRawByName(pool, appContext,
                    "gboard_patches_typewriter_space");
            int loadedEnter = loadRawByName(pool, appContext,
                    "gboard_patches_typewriter_enter");
            pool.setOnLoadCompleteListener((p, sampleId, status) -> {
                if (status == 0) {
                    soundsLoaded = true;
                }
            });
            clackIds = loadedClacks;
            spaceId = loadedSpace;
            enterId = loadedEnter;
            soundPool = pool;
        } catch (Throwable failure) {
            soundDisabled = true;
            soundPool = null;
            clackIds = null;
            soundsLoaded = false;
        }
    }

    private static int loadRawByName(SoundPool pool, Context context, String name) {
        int resId = context.getResources().getIdentifier(
                name, "raw", context.getPackageName());
        if (resId == 0) {
            // Resource missing from the patched APK: no sound, no crash.
            throw new IllegalStateException("Missing raw resource " + name);
        }
        int soundId = pool.load(context, resId, 1);
        if (soundId == 0) {
            throw new IllegalStateException("SoundPool refused " + name);
        }
        return soundId;
    }

    // -------------------------------------------------------------- animation

    private static void animateKeyPress(View inputView, float x, float y, float density) {
        try {
            animateKeyPressInternal(inputView, x, y, density);
        } catch (Throwable ignored) {
            // Animation is decorative; never let it break typing.
            try {
                inputView.animate().cancel();
                inputView.setTranslationY(0f);
            } catch (Throwable ignoredAgain) {
            }
        }
    }

    private static void animateKeyPressInternal(View inputView, float x, float y, float density) {
        View target = deepestChildAt(inputView, x, y);
        if (target == null || target == inputView
                || target.getWidth() > inputView.getWidth() * 0.6f) {
            // Canvas-drawn keys: dip the whole keyboard surface like a
            // typewriter carriage settling, then spring back.
            inputView.animate().cancel();
            inputView.setTranslationY(0f);
            inputView.animate()
                    .translationY(1.6f * density)
                    .setDuration(38L)
                    .setInterpolator(new DecelerateInterpolator(1.6f))
                    .withEndAction(() -> inputView.animate()
                            .translationY(0f)
                            .setDuration(190L)
                            .setInterpolator(SPRING)
                            .start())
                    .start();
            return;
        }
        // A real key view: press it down like a typewriter key lever.
        target.animate().cancel();
        target.setScaleX(1f);
        target.setScaleY(1f);
        target.setTranslationY(0f);
        target.animate()
                .scaleX(0.92f)
                .scaleY(0.88f)
                .translationY(2.4f * density)
                .setDuration(38L)
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .withEndAction(() -> target.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .translationY(0f)
                        .setDuration(220L)
                        .setInterpolator(SPRING)
                        .start())
                .start();
    }

    private static View deepestChildAt(View root, float x, float y) {
        if (!(root instanceof ViewGroup group)) {
            return root;
        }
        for (int i = group.getChildCount() - 1; i >= 0; i--) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) {
                continue;
            }
            float childX = x - child.getLeft();
            float childY = y - child.getTop();
            if (childX >= 0 && childY >= 0
                    && childX < child.getWidth() && childY < child.getHeight()) {
                return deepestChildAt(child, childX, childY);
            }
        }
        return root;
    }

    /**
     * iPhone-like damped spring: quick settle with one soft overshoot,
     * no wobble. Pure math on the animation thread, zero allocation.
     */
    private static final Interpolator SPRING = input -> {
        double t = input;
        double decay = Math.exp(-6.5 * t);
        return (float) (1.0 - decay * Math.cos(10.5 * t));
    };

    // ---------------------------------------------------------- glass shine

    /**
     * Glass effect: a soft radial shine blooms at the touched key and fades,
     * like light catching a glass keycap. One reused overlay view, never
     * intercepts touches, tinted by the selected look theme.
     */
    private static void showGlassShine(View inputView, float x, float y, float density) {
        try {
            showGlassShineInternal(inputView, x, y, density);
        } catch (Throwable ignored) {
            // Decorative overlay only; typing must never break.
            try {
                if (glassShineView != null && glassShineView.getParent() instanceof ViewGroup p) {
                    p.removeView(glassShineView);
                }
            } catch (Throwable ignoredAgain) {
            }
            glassShineView = null;
        }
    }

    private static void showGlassShineInternal(View inputView, float x, float y, float density) {
        if (!(inputView instanceof ViewGroup group) || inputView.getWidth() == 0) {
            return;
        }
        int size = Math.round(74f * density);
        View shine = glassShineView;
        if (shine == null || shine.getContext() != inputView.getContext()) {
            shine = new View(inputView.getContext());
            shine.setClickable(false);
            shine.setFocusable(false);
            glassShineView = shine;
        }
        // Reuse one drawable: allocating per tap (emoji bar, fast typing)
        // causes GC jank. Rebuild only when theme or size changes.
        if (glassDrawable == null || glassDrawableTheme != cachedTheme
                || glassDrawableSize != size) {
            int tint = glassTintForTheme(cachedTheme);
            GradientDrawable background = new GradientDrawable();
            background.setShape(GradientDrawable.OVAL);
            background.setGradientType(GradientDrawable.RADIAL_GRADIENT);
            background.setGradientRadius(size / 2f);
            background.setColors(new int[]{
                    Color.argb(120, Color.red(tint), Color.green(tint), Color.blue(tint)),
                    Color.argb(45, Color.red(tint), Color.green(tint), Color.blue(tint)),
                    Color.TRANSPARENT,
            });
            glassDrawable = background;
            glassDrawableTheme = cachedTheme;
            glassDrawableSize = size;
        }
        if (shine.getBackground() != glassDrawable) {
            shine.setBackground(glassDrawable);
        }
        shine.animate().cancel();
        if (shine.getParent() != group) {
            if (shine.getParent() instanceof ViewGroup oldParent) {
                oldParent.removeView(shine);
            }
            group.addView(shine, new FrameLayout.LayoutParams(size, size));
        } else {
            ViewGroup.LayoutParams lp = shine.getLayoutParams();
            if (lp == null || lp.width != size) {
                shine.setLayoutParams(new FrameLayout.LayoutParams(size, size));
            }
        }
        shine.setTranslationX(x - size / 2f);
        shine.setTranslationY(y - size / 2f);
        shine.setScaleX(0.55f);
        shine.setScaleY(0.55f);
        shine.setAlpha(1f);
        shine.animate()
                .scaleX(1.25f)
                .scaleY(1.25f)
                .alpha(0f)
                .setDuration(230L)
                .setInterpolator(new DecelerateInterpolator(1.8f))
                .start();
    }

    private static int glassTintForTheme(int theme) {
        return switch (theme) {
            case GboardTypewriterSettings.THEME_DARK_GLASS -> Color.rgb(170, 200, 255);
            case GboardTypewriterSettings.THEME_VINTAGE_CREAM -> Color.rgb(255, 214, 150);
            case GboardTypewriterSettings.THEME_IPHONE_LIGHT -> Color.rgb(255, 255, 255);
            default -> Color.rgb(235, 240, 255); // Clack Silver
        };
    }

    // ------------------------------------------------------------- mic glow

    /**
     * Decorative purple glow wave along the keyboard's top edge, mirroring the
     * look of Gboard's voice-typing glow. Default off; only for builds where
     * the built-in animation is missing. Never intercepts touches.
     */
    private static void showMicGlowWave(View inputView, float density) {
        try {
            showMicGlowWaveInternal(inputView, density);
        } catch (Throwable ignored) {
            // Decorative overlay only.
        }
    }

    private static void showMicGlowWaveInternal(View inputView, float density) {
        if (!(inputView instanceof ViewGroup group) || inputView.getWidth() == 0) {
            return;
        }
        View glow = new View(inputView.getContext());
        GradientDrawable background = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{
                        Color.TRANSPARENT,
                        Color.argb(140, 150, 90, 255),
                        Color.argb(230, 190, 130, 255),
                        Color.argb(140, 150, 90, 255),
                        Color.TRANSPARENT,
                });
        glow.setBackground(background);
        glow.setClickable(false);
        glow.setFocusable(false);
        int height = Math.max(2, Math.round(5f * density));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, height);
        glow.setLayoutParams(params);
        glow.setAlpha(0f);
        glow.setScaleX(0.35f);
        group.addView(glow);
        glow.animate()
                .alpha(1f)
                .scaleX(1f)
                .setDuration(260L)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> glow.animate()
                        .alpha(0f)
                        .setDuration(520L)
                        .withEndAction(() -> group.removeView(glow))
                        .start())
                .start();
    }

    // --------------------------------------------------------------- settings

    private static void refreshSettings(Context context) {
        long now = SystemClock.elapsedRealtime();
        if (now - lastSettingsReadMs < SETTINGS_CACHE_MS) {
            return;
        }
        lastSettingsReadMs = now;
        try {
            cachedSoundEnabled = GboardTypewriterSettings.readSoundEnabled(context);
            cachedAnimationEnabled = GboardTypewriterSettings.readAnimationEnabled(context);
            cachedMicGlowEnabled = GboardTypewriterSettings.readMicGlowEnabled(context);
            cachedVolume = GboardTypewriterSettings.readVolume(context);
            cachedGlassEnabled = GboardTypewriterSettings.readGlassEnabled(context);
            cachedTheme = GboardTypewriterSettings.readTheme(context);
        } catch (Throwable failure) {
            // Keep previous cached values; defaults are safe.
        }
    }
}
