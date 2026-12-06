package com.poulpinou.belotinator.fragments;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.TimeAnimator;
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

    /**
     * @return the 4 suits; in dark mode, clubs and spades are light grey so that they stay visible.
     */
    @NonNull
    private static Drawable[] loadSuits(@NonNull Context context) {
        boolean night = (context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        Drawable[] drawables = new Drawable[SUITS.length];
        for (int i = 0; i < SUITS.length; i++) {
            Drawable drawable = ContextCompat.getDrawable(context, SUITS[i]).mutate();
            boolean black = SUITS[i] == R.drawable.trump_spade || SUITS[i] == R.drawable.trump_club;
            if (black && night) {
                drawable.setColorFilter(new PorterDuffColorFilter(Color.rgb(0xE6, 0xE6, 0xE6), PorterDuff.Mode.SRC_IN));
            }
            drawables[i] = drawable;
        }
        return drawables;
    }

    // =====================================================================================
    // Victory rain
    // =====================================================================================

    /**
     * A running animation that can be stopped.
     */
    public interface Running {
        void stop();
    }

    /**
     * Throws suits from behind {@code source} (the trophy disc), in every direction. They
     * bounce on the sides and the top of the screen, fall and leave through the bottom. It goes on
     * until {@link Running#stop()} is called. The touches go through the animation.
     */
    @NonNull
    public static Running playVictory(@NonNull Activity activity, @NonNull View source) {
        if (!animationsEnabled()) return () -> {};
        ViewGroup root = (ViewGroup) activity.getWindow().getDecorView();
        RainView rain = new RainView(activity, source);
        root.addView(rain, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TimeAnimator animator = new TimeAnimator();
        animator.setTimeListener((animation, totalTime, deltaTime) -> rain.step(Math.min(deltaTime, 50) / 1000f));
        animator.start();
        return () -> {
            animator.cancel();
            root.removeView(rain);
        };
    }

    @SuppressLint("ViewConstructor")
    private static final class RainView extends View {

        private static final float SPAWN_PER_SECOND = 20;
        private static final int MAX_PARTICLES = 160;

        private final Drawable[] suits;
        private final View source;
        private final List<Particle> particles = new ArrayList<>();
        private final Random random = new Random();
        private final float density, gravity;
        private final int[] location = new int[2];
        private final int[] ownLocation = new int[2];
        private float toSpawn;
        /** Position of the source in this view, updated at each frame. */
        private float sourceLeft, sourceTop;
        private boolean sourceVisible;

        private static final class Particle {
            Drawable drawable;
            float x, y, vx, vy, size, tilt, spin;
        }

        RainView(@NonNull Context context, @NonNull View source) {
            super(context);
            this.source = source;
            this.suits = loadSuits(context);
            this.density = context.getResources().getDisplayMetrics().density;
            this.gravity = 900 * this.density;
            this.setElevation(UiUtils.dp(context, 24));
            // Not clickable: the touches go through (the "back to home" button stays usable).
            this.setClickable(false);
            this.setFocusable(false);
        }

        void step(float dt) {
            // New suits, coming out from behind the centre of the source.
            this.sourceVisible = this.source.isAttachedToWindow() && this.source.getWidth() > 0 && this.source.isShown();
            if (this.sourceVisible) {
                this.toSpawn += SPAWN_PER_SECOND * dt;
                this.source.getLocationInWindow(this.location);
                this.getLocationInWindow(this.ownLocation);
                this.sourceLeft = this.location[0] - this.ownLocation[0];
                this.sourceTop = this.location[1] - this.ownLocation[1];
                float cx = this.sourceLeft + this.source.getWidth() / 2f;
                float cy = this.sourceTop + this.source.getHeight() / 2f;
                while (this.toSpawn >= 1 && this.particles.size() < MAX_PARTICLES) {
                    this.toSpawn--;
                    this.particles.add(this.spawn(cx, cy));
                }
            }

            // Physics: gravity, bounce on the sides and the top, removed below the bottom.
            float w = this.getWidth();
            float h = this.getHeight();
            for (int i = this.particles.size() - 1; i >= 0; i--) {
                Particle p = this.particles.get(i);
                p.vy += this.gravity * dt;
                p.x += p.vx * dt;
                p.y += p.vy * dt;
                p.tilt += p.spin * dt;
                float half = p.size / 2;
                if (p.x < half) {
                    p.x = half;
                    p.vx = Math.abs(p.vx) * 0.8f;
                } else if (p.x > w - half) {
                    p.x = w - half;
                    p.vx = -Math.abs(p.vx) * 0.8f;
                }
                if (p.y < half) {
                    p.y = half;
                    p.vy = Math.abs(p.vy) * 0.6f;
                }
                if (p.y - half > h) {
                    this.particles.remove(i);
                }
            }
            this.invalidate();
        }

        private Particle spawn(float cx, float cy) {
            Particle p = new Particle();
            p.drawable = this.suits[this.random.nextInt(this.suits.length)];
            p.x = cx;
            p.y = cy;
            // In every direction, with an upward push so that they fly before falling.
            double angle = this.random.nextDouble() * 2 * Math.PI;
            float speed = (260 + this.random.nextFloat() * 400) * this.density;
            p.vx = (float) (Math.cos(angle) * speed);
            p.vy = (float) (Math.sin(angle) * speed) - (220 + this.random.nextFloat() * 220) * this.density;
            p.size = (28 + this.random.nextFloat() * 22) * this.density;
            p.tilt = (this.random.nextFloat() * 2 - 1) * 25;
            // A slow rotation, each suit at its own speed and in its own direction.
            p.spin = (30 + this.random.nextFloat() * 90) * (this.random.nextBoolean() ? 1 : -1);
            return p;
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            for (Particle p : this.particles) {
                float half = p.size / 2;
                canvas.save();
                canvas.rotate(p.tilt, p.x, p.y);
                p.drawable.setBounds((int) (p.x - half), (int) (p.y - half), (int) (p.x + half), (int) (p.y + half));
                p.drawable.draw(canvas);
                canvas.restore();
            }
            // The source (the trophy disc) is drawn again on top of the suits, at the same place:
            // the suits seem to come out from behind it.
            if (this.sourceVisible) {
                canvas.save();
                canvas.translate(this.sourceLeft, this.sourceTop);
                this.source.draw(canvas);
                canvas.restore();
            }
        }
    }

    // =====================================================================================
    // Explosion
    // =====================================================================================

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
