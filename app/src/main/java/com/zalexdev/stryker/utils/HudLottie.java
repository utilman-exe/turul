package com.zalexdev.stryker.utils;

import android.view.View;
import android.view.ViewGroup;

import com.airbnb.lottie.LottieAnimationView;
import com.airbnb.lottie.LottieProperty;
import com.airbnb.lottie.SimpleColorFilter;
import com.airbnb.lottie.model.KeyPath;
import com.airbnb.lottie.value.LottieValueCallback;

/**
 * Operator HUD: force every Lottie illustration to the monochrome shell palette.
 * The ctOS look keeps colour for status/severity signals only; decorative
 * animations (empty states, loaders, onboarding art) render in dim grey.
 */
public final class HudLottie {

    private static final int MONO = 0xFFB8B8B8; // hud_text_dim

    private HudLottie() {}

    /** Tint a single Lottie view mono. */
    public static void mono(LottieAnimationView view) {
        if (view == null) return;
        view.addValueCallback(
                new KeyPath("**"),
                LottieProperty.COLOR_FILTER,
                new LottieValueCallback<>(new SimpleColorFilter(MONO)));
    }

    /** Walk a view tree and tint every Lottie descendant mono. */
    public static void monoAll(View root) {
        if (root == null) return;
        if (root instanceof LottieAnimationView) {
            mono((LottieAnimationView) root);
            return;
        }
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                monoAll(g.getChildAt(i));
            }
        }
    }
}
