package com.poulpinou.belotinator.fragments;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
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
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.poulpinou.belotinator.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Explosion made with the four suits of the logo (the trump icons) and the logo itself, played
 * at the start of a game and at the victory: the logo grows in the middle of the screen while
 * fading away, and the suits fly away from it in straight lines.
 * The animation is drawn in a view added on top of the whole window, and removed at the end.
 * Nothing is played when the animations are disabled on the phone.
 */
public final class SuitEffects {

    private static final int[] SUITS = {R.drawable.trump_spade, R.drawable.trump_heart, R.drawable.trump_diamond, R.drawable.trump_club};

    private SuitEffects() {}

    private static boolean animationsEnabled() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled();
    }

    /**
     * Plays the explosion in the middle of the screen.
     */
    public static void playBurst(@NonNull Activity activity) {
        if (!animationsEnabled()) return;
        ViewGroup root = (ViewGroup) activity.getWindow().getDecorView();
        BurstView burst = new BurstView(activity);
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

        static final long DURATION_MS = 1600;
        private static final int PARTICLES = 28;

        private final Drawable[] suits;
        private final Drawable logo;
        private final List<Particle> particles = new ArrayList<>();
        private final Interpolator travel = new DecelerateInterpolator(1.4f);
        private float progress;

        /** A suit flying away from the centre in a straight line. */
        private static final class Particle {
            Drawable drawable;
            double angle;
            float distance, size, tilt, delay;
        }

        BurstView(@NonNull Context context) {
            super(context);
            this.suits = new Drawable[SUITS.length];
            boolean night = (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            for (int i = 0; i < SUITS.length; i++) {
                Drawable drawable = ContextCompat.getDrawable(context, SUITS[i]).mutate();
                boolean black = SUITS[i] == R.drawable.trump_spade || SUITS[i] == R.drawable.trump_club;
                if (black && night) {
                    // Black suits would disappear on the dark background: drawn in light grey.
                    drawable.setColorFilter(new PorterDuffColorFilter(Color.rgb(0xE6, 0xE6, 0xE6), PorterDuff.Mode.SRC_IN));
                }
                this.suits[i] = drawable;
            }
            this.logo = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round);

            float density = context.getResources().getDisplayMetrics().density;
            Random random = new Random();
            for (int i = 0; i < PARTICLES; i++) {
                Particle particle = new Particle();
                particle.drawable = this.suits[i % this.suits.length];
                // Evenly spread around the centre, with a little randomness.
                particle.angle = 2 * Math.PI * (i + random.nextDouble() * 0.6) / PARTICLES;
                particle.distance = (260 + random.nextFloat() * 220) * density;
                particle.size = (40 + random.nextFloat() * 24) * density;
                // Each suit keeps a fixed small tilt: they don't spin.
                particle.tilt = (random.nextFloat() * 2 - 1) * 20;
                particle.delay = random.nextFloat() * 0.08f;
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
            float cx = this.getWidth() / 2f;
            float cy = this.getHeight() / 2f;

            // The suits fly away from the centre in straight lines, slowing down, then fade out.
            for (Particle particle : this.particles) {
                float t = (this.progress - particle.delay) / (1 - particle.delay);
                if (t <= 0) continue;
                float moved = this.travel.getInterpolation(t) * particle.distance;
                float x = cx + (float) Math.cos(particle.angle) * moved;
                float y = cy + (float) Math.sin(particle.angle) * moved;
                float fade = t < 0.55f ? 1f : 1f - (t - 0.55f) / 0.45f;
                particle.drawable.setAlpha((int) (255 * Math.max(0f, fade)));
                float half = particle.size * (0.6f + 0.4f * Math.min(1f, t * 4)) / 2;
                canvas.save();
                canvas.rotate(particle.tilt, x, y);
                particle.drawable.setBounds((int) (x - half), (int) (y - half), (int) (x + half), (int) (y + half));
                particle.drawable.draw(canvas);
                canvas.restore();
            }

            // The logo grows in the middle: opaque at first, then it fades away. It does not spin.
            if (this.logo != null) {
                float grow = this.travel.getInterpolation(Math.min(1f, this.progress * 1.15f));
                float size = UiUtils.dp(this.getContext(), 110) * (0.5f + 1.3f * grow);
                float fade = this.progress < 0.3f ? 1f : 1f - (this.progress - 0.3f) / 0.6f;
                this.logo.setAlpha((int) (255 * Math.max(0f, Math.min(1f, fade))));
                this.logo.setBounds((int) (cx - size / 2), (int) (cy - size / 2), (int) (cx + size / 2), (int) (cy + size / 2));
                this.logo.draw(canvas);
            }
        }
    }
}
