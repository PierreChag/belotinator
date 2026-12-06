package com.poulpinou.belotinator.fragments;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.poulpinou.belotinator.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Card-themed animations, made with the four suits of the logo (the trump icons) and the logo itself:
 * <ul>
 *     <li>a curtain of suits that falls on the screen, shows the logo, then rises (new game);</li>
 *     <li>an explosion of suits with the logo popping in the middle (start of a game, victory).</li>
 * </ul>
 * The animations are drawn in a view added on top of the whole window, and removed at the end.
 * Nothing is played when the animations are disabled on the phone.
 */
public final class SuitEffects {

    private static final int[] SUITS = {R.drawable.trump_spade, R.drawable.trump_heart, R.drawable.trump_diamond, R.drawable.trump_club};
    private static boolean curtainPlaying;

    private SuitEffects() {}

    private static boolean animationsEnabled() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled();
    }

    private static boolean isNightMode(@NonNull Context context) {
        return (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /**
     * @return the 4 suits; clubs and spades are tinted with the given colour (null keeps them black).
     */
    @NonNull
    private static Drawable[] suits(@NonNull Context context, @Nullable Integer blackSuitsTint) {
        Drawable[] drawables = new Drawable[SUITS.length];
        for (int i = 0; i < SUITS.length; i++) {
            Drawable drawable = ContextCompat.getDrawable(context, SUITS[i]).mutate();
            boolean black = SUITS[i] == R.drawable.trump_spade || SUITS[i] == R.drawable.trump_club;
            if (black && blackSuitsTint != null) {
                drawable.setColorFilter(new PorterDuffColorFilter(blackSuitsTint, PorterDuff.Mode.SRC_IN));
            }
            drawables[i] = drawable;
        }
        return drawables;
    }

    private static ViewGroup windowRoot(@NonNull Activity activity) {
        return (ViewGroup) activity.getWindow().getDecorView();
    }

    // =====================================================================================
    // Curtain
    // =====================================================================================

    /**
     * Drops a curtain of suits on the screen, shows the logo, calls {@code onCovered} (typically to
     * change the screen behind the curtain), then rises.
     */
    public static void playCurtain(@NonNull Activity activity, @NonNull Runnable onCovered) {
        if (!animationsEnabled()) {
            onCovered.run();
            return;
        }
        if (curtainPlaying) return;
        curtainPlaying = true;

        ViewGroup root = windowRoot(activity);
        CurtainView curtain = new CurtainView(activity);
        root.addView(curtain, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        curtain.post(() -> {
            int height = curtain.getHeight();
            curtain.setTranslationY(-height);

            ObjectAnimator drop = ObjectAnimator.ofFloat(curtain, View.TRANSLATION_Y, -height, 0f);
            drop.setDuration(420);
            drop.setInterpolator(new DecelerateInterpolator(1.6f));

            ValueAnimator logoIn = ValueAnimator.ofFloat(0f, 1f);
            logoIn.setDuration(380);
            logoIn.setInterpolator(new OvershootInterpolator(2.2f));
            logoIn.addUpdateListener(a -> curtain.setLogoScale((float) a.getAnimatedValue()));
            logoIn.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationStart(Animator animation) {
                    // The screen is fully covered: it can change behind the curtain.
                    onCovered.run();
                }
            });

            ObjectAnimator rise = ObjectAnimator.ofFloat(curtain, View.TRANSLATION_Y, 0f, -height);
            rise.setStartDelay(160);
            rise.setDuration(460);
            rise.setInterpolator(new AccelerateInterpolator(1.4f));

            AnimatorSet set = new AnimatorSet();
            set.playSequentially(drop, logoIn, rise);
            set.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    root.removeView(curtain);
                    curtainPlaying = false;
                }
            });
            set.start();
        });
    }

    /**
     * Dark grey panel covered with rows of small suits, with the logo in the middle.
     */
    @SuppressLint("ViewConstructor")
    private static final class CurtainView extends View {

        private final Drawable[] suits;
        private final Drawable logo;
        private final int background;
        private final float suitSize, spacing;
        private float logoScale;

        CurtainView(@NonNull Context context) {
            super(context);
            this.background = ContextCompat.getColor(context, R.color.app_bar);
            this.suits = SuitEffects.suits(context, Color.rgb(0x8A, 0x8A, 0x8A));
            for (Drawable suit : this.suits) {
                suit.setAlpha(70);
            }
            this.logo = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round);
            this.suitSize = UiUtils.dp(context, 26);
            this.spacing = UiUtils.dp(context, 58);
            this.setClickable(true); // Blocks the touches during the animation.
            this.setElevation(UiUtils.dp(context, 24));
        }

        void setLogoScale(float scale) {
            this.logoScale = scale;
            this.invalidate();
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            canvas.drawColor(this.background);
            // Rows of suits, every other row shifted by half a step, each suit slightly rotated.
            int row = 0;
            for (float y = -this.spacing / 2; y < this.getHeight() + this.spacing; y += this.spacing, row++) {
                float offset = (row % 2 == 0) ? 0 : this.spacing / 2;
                int column = 0;
                for (float x = -this.spacing / 2 + offset; x < this.getWidth() + this.spacing; x += this.spacing, column++) {
                    Drawable suit = this.suits[(row + column) % this.suits.length];
                    canvas.save();
                    canvas.rotate(((row * 7 + column * 13) % 5 - 2) * 9f, x, y);
                    suit.setBounds((int) (x - this.suitSize / 2), (int) (y - this.suitSize / 2),
                            (int) (x + this.suitSize / 2), (int) (y + this.suitSize / 2));
                    suit.draw(canvas);
                    canvas.restore();
                }
            }
            if (this.logoScale > 0 && this.logo != null) {
                float size = UiUtils.dp(this.getContext(), 132) * this.logoScale;
                float cx = this.getWidth() / 2f;
                float cy = this.getHeight() / 2f;
                this.logo.setBounds((int) (cx - size / 2), (int) (cy - size / 2), (int) (cx + size / 2), (int) (cy + size / 2));
                this.logo.draw(canvas);
            }
        }
    }

    // =====================================================================================
    // Explosion
    // =====================================================================================

    /**
     * Makes dozens of suits burst from the centre of {@code origin} (or of the screen if null),
     * with the logo popping in the middle of the screen.
     * @param showLogo true to also show the logo.
     */
    public static void playBurst(@NonNull Activity activity, @Nullable View origin, boolean showLogo) {
        if (!animationsEnabled()) return;
        ViewGroup root = windowRoot(activity);
        float[] center = null;
        if (origin != null && origin.isAttachedToWindow() && origin.getWidth() > 0) {
            int[] location = new int[2];
            origin.getLocationInWindow(location);
            center = new float[]{location[0] + origin.getWidth() / 2f, location[1] + origin.getHeight() / 2f};
        }
        BurstView burst = new BurstView(activity, center, showLogo);
        root.addView(burst, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        burst.post(() -> {
            ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(BurstView.DURATION_MS);
            animator.addUpdateListener(a -> burst.setProgress((float) a.getAnimatedValue()));
            animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    root.removeView(burst);
                }
            });
            animator.start();
        });
    }

    @SuppressLint("ViewConstructor")
    private static final class BurstView extends View {

        static final long DURATION_MS = 1700;
        private static final int PARTICLES = 56;

        private final Drawable[] suits;
        private final Drawable logo;
        private final boolean showLogo;
        @Nullable
        private final float[] origin;
        private final List<Particle> particles = new ArrayList<>();
        private final float gravity;
        private float progress;

        private static final class Particle {
            Drawable drawable;
            float vx, vy, rotation, spin, size, delay;
        }

        BurstView(@NonNull Context context, @Nullable float[] origin, boolean showLogo) {
            super(context);
            this.origin = origin;
            this.showLogo = showLogo;
            // In dark mode, black suits would disappear on the background: they are drawn in light grey.
            this.suits = SuitEffects.suits(context, isNightMode(context) ? Color.rgb(0xE6, 0xE6, 0xE6) : null);
            this.logo = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round);
            float density = context.getResources().getDisplayMetrics().density;
            this.gravity = 2400 * density;
            Random random = new Random();
            for (int i = 0; i < PARTICLES; i++) {
                Particle particle = new Particle();
                particle.drawable = this.suits[i % this.suits.length];
                // Mostly upwards, in every direction.
                double angle = Math.toRadians(-90 + (random.nextDouble() * 2 - 1) * 80);
                double speed = (650 + random.nextDouble() * 1100) * density;
                particle.vx = (float) (Math.cos(angle) * speed);
                particle.vy = (float) (Math.sin(angle) * speed);
                particle.rotation = random.nextFloat() * 360;
                particle.spin = (random.nextFloat() * 2 - 1) * 540;
                particle.size = (18 + random.nextFloat() * 22) * density;
                particle.delay = random.nextFloat() * 0.12f;
                this.particles.add(particle);
            }
            this.setElevation(UiUtils.dp(context, 24));
        }

        void setProgress(float progress) {
            this.progress = progress;
            this.invalidate();
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            float ox = this.origin != null ? this.origin[0] : this.getWidth() / 2f;
            float oy = this.origin != null ? this.origin[1] : this.getHeight() * 0.6f;
            float duration = DURATION_MS / 1000f;

            if (this.showLogo && this.logo != null) {
                // Pops in with a bounce, stays, then shrinks away.
                float scale;
                if (this.progress < 0.25f) {
                    scale = new OvershootInterpolator(3f).getInterpolation(this.progress / 0.25f);
                } else if (this.progress < 0.7f) {
                    scale = 1f;
                } else {
                    scale = 1f - new AccelerateInterpolator().getInterpolation((this.progress - 0.7f) / 0.3f);
                }
                float size = UiUtils.dp(this.getContext(), 150) * scale;
                float cx = this.getWidth() / 2f;
                float cy = this.getHeight() / 2f;
                canvas.save();
                canvas.rotate((1 - Math.min(1f, this.progress / 0.25f)) * -90f, cx, cy);
                this.logo.setBounds((int) (cx - size / 2), (int) (cy - size / 2), (int) (cx + size / 2), (int) (cy + size / 2));
                this.logo.draw(canvas);
                canvas.restore();
            }

            for (Particle particle : this.particles) {
                float t = (this.progress - particle.delay) * duration;
                if (t <= 0) continue;
                float x = ox + particle.vx * t;
                float y = oy + particle.vy * t + 0.5f * this.gravity * t * t;
                float life = Math.min(1f, t / (duration * (1 - particle.delay)));
                int alpha = (int) (255 * (1 - life * life));
                if (alpha <= 0) continue;
                particle.drawable.setAlpha(alpha);
                float half = particle.size / 2;
                canvas.save();
                canvas.rotate(particle.rotation + particle.spin * t, x, y);
                particle.drawable.setBounds((int) (x - half), (int) (y - half), (int) (x + half), (int) (y + half));
                particle.drawable.draw(canvas);
                canvas.restore();
            }
        }
    }
}
