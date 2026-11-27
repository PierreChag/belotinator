package com.poulpinou.belotinator.fragments;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageView;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;
import com.poulpinou.belotinator.R;
import com.poulpinou.belotinator.core.Belote;
import com.poulpinou.belotinator.core.Player;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Small UI helpers shared by the screens.
 */
public final class UiUtils {

    private UiUtils() {}

    public static int dp(@NonNull Context context, float dp) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, context.getResources().getDisplayMetrics()));
    }

    // ---------------------------------------------------------------- Colours

    @ColorInt
    public static int teamColor(@NonNull Context context, boolean teamA) {
        return ContextCompat.getColor(context, teamA ? R.color.team_a : R.color.team_b);
    }

    @ColorInt
    public static int teamContainerColor(@NonNull Context context, boolean teamA) {
        return ContextCompat.getColor(context, teamA ? R.color.team_a_container : R.color.team_b_container);
    }

    @ColorInt
    public static int onTeamContainerColor(@NonNull Context context, boolean teamA) {
        return ContextCompat.getColor(context, teamA ? R.color.on_team_a_container : R.color.on_team_b_container);
    }

    // ---------------------------------------------------------------- Texts

    @NonNull
    public static String teamName(@NonNull Context context, @NonNull Belote belote, boolean teamA) {
        return context.getString(R.string.team_label,
                belote.getPlayerFromId(teamA ? 1 : 2).getName(),
                belote.getPlayerFromId(teamA ? 3 : 4).getName());
    }

    @NonNull
    public static String formatPoints(int points) {
        return NumberFormat.getIntegerInstance().format(points);
    }

    public static int percent(int part, int total) {
        return total <= 0 ? 0 : Math.round(part * 100f / total);
    }

    @NonNull
    public static String initial(@NonNull String name) {
        String trimmed = name.trim();
        if (trimmed.isEmpty()) return "?";
        return trimmed.substring(0, trimmed.offsetByCodePoints(0, 1)).toUpperCase(Locale.getDefault());
    }

    // ---------------------------------------------------------------- Card icons

    /**
     * The trump and declaration icons are black or red images on a transparent background.
     * They are drawn on a small light "playing card" so that they stay readable in dark mode.
     * @return a drawable to be used where the view sets the bounds (button icons, chip icons).
     */
    @NonNull
    public static Drawable cardTile(@NonNull Context context, @DrawableRes int iconRes) {
        Drawable icon = ContextCompat.getDrawable(context, iconRes);
        LayerDrawable layers = new LayerDrawable(new Drawable[]{createTileBackground(context), icon});
        int inset = dp(context, 3);
        layers.setLayerInset(1, inset, inset, inset, inset);
        return layers;
    }

    /**
     * Same as {@link #cardTile(Context, int)} but for an ImageView of any size.
     */
    public static void applyCardTile(@NonNull ImageView imageView, @DrawableRes int iconRes) {
        Context context = imageView.getContext();
        imageView.setBackground(createTileBackground(context));
        int padding = dp(context, 4);
        imageView.setPadding(padding, padding, padding, padding);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imageView.setImageResource(iconRes);
    }

    private static GradientDrawable createTileBackground(@NonNull Context context) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(ContextCompat.getColor(context, R.color.card_tile));
        background.setCornerRadius(dp(context, 6));
        background.setStroke(Math.max(1, dp(context, 0.5f)), ContextCompat.getColor(context, R.color.card_tile_stroke));
        return background;
    }

    // ---------------------------------------------------------------- Chips

    /**
     * @return a single choice chip showing the name of a player, coloured with its team colour.
     * Its tag is the player id (1 to 4).
     */
    @NonNull
    public static Chip createPlayerChip(@NonNull LayoutInflater inflater, @NonNull ViewGroup parent, @NonNull Belote belote, int playerId) {
        Chip chip = (Chip) inflater.inflate(R.layout.item_chip_filter, parent, false);
        chip.setId(View.generateViewId());
        chip.setTag(playerId);
        chip.setText(belote.getPlayerFromId(playerId).getName());
        // No check mark: it makes the chip wider and the chips below jump to another line.
        // The selection is shown by the team colour filling the chip.
        chip.setCheckedIconVisible(false);
        styleTeamChip(chip, Player.isTeamA(playerId), true);
        return chip;
    }

    /**
     * Colours a chip with the colours of a team.
     * @param checkable true if the team colour must only be used when the chip is checked.
     */
    public static void styleTeamChip(@NonNull Chip chip, boolean teamA, boolean checkable) {
        Context context = chip.getContext();
        int team = teamColor(context, teamA);
        int container = teamContainerColor(context, teamA);
        int onContainer = onTeamContainerColor(context, teamA);
        int onSurface = MaterialColors.getColor(chip, com.google.android.material.R.attr.colorOnSurface);
        if (checkable) {
            int[][] states = {{android.R.attr.state_checked}, {}};
            chip.setChipBackgroundColor(new ColorStateList(states, new int[]{container, Color.TRANSPARENT}));
            chip.setTextColor(new ColorStateList(states, new int[]{onContainer, onSurface}));
        } else {
            chip.setChipBackgroundColor(ColorStateList.valueOf(container));
            chip.setTextColor(onContainer);
            chip.setCloseIconTint(ColorStateList.valueOf(onContainer));
        }
        chip.setChipStrokeColor(ColorStateList.valueOf(team));
        chip.setChipStrokeWidth(dp(context, 1));
        chip.setCheckedIconTint(ColorStateList.valueOf(onContainer));
    }

    // ---------------------------------------------------------------- Misc

    public static void hideKeyboard(@NonNull View view) {
        InputMethodManager imm = ContextCompat.getSystemService(view.getContext(), InputMethodManager.class);
        if (imm != null) {
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
        View focused = view.getRootView().findFocus();
        if (focused != null) {
            focused.clearFocus();
        }
    }

    /**
     * @return a TextWatcher that only listens to afterTextChanged.
     */
    @NonNull
    public static TextWatcher afterTextChanged(@NonNull Consumer<Editable> listener) {
        return new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                listener.accept(s);
            }
        };
    }
}
