package com.poulpinou.belotinator.fragments;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.google.android.material.chip.Chip;
import com.google.android.material.color.MaterialColors;
import com.poulpinou.belotinator.R;
import com.poulpinou.belotinator.core.Belote;
import com.poulpinou.belotinator.core.Player;
import com.poulpinou.belotinator.core.RoundType;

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

    // ---------------------------------------------------------------- Team colours
    // Each team has a strong "fill" colour (cyan / orange of the first version, with black text on it),
    // a colour for texts written on the background, and a light container colour.

    @ColorInt
    public static int teamFill(@NonNull Context context, boolean teamA) {
        return ContextCompat.getColor(context, teamA ? R.color.team_a : R.color.team_b);
    }

    @ColorInt
    public static int onTeamFill(@NonNull Context context, boolean teamA) {
        return ContextCompat.getColor(context, teamA ? R.color.on_team_a : R.color.on_team_b);
    }

    @ColorInt
    public static int teamText(@NonNull Context context, boolean teamA) {
        return ContextCompat.getColor(context, teamA ? R.color.team_a_text : R.color.team_b_text);
    }

    @ColorInt
    public static int teamContainer(@NonNull Context context, boolean teamA) {
        return ContextCompat.getColor(context, teamA ? R.color.team_a_container : R.color.team_b_container);
    }

    @ColorInt
    public static int onTeamContainer(@NonNull Context context, boolean teamA) {
        return ContextCompat.getColor(context, teamA ? R.color.on_team_a_container : R.color.on_team_b_container);
    }

    /**
     * Colours a TextView styled with Widget.Belotinator.TeamLabel: team name on a pill of the team colour.
     */
    public static void styleTeamLabel(@NonNull TextView label, boolean teamA) {
        Context context = label.getContext();
        label.setBackgroundTintList(ColorStateList.valueOf(teamFill(context, teamA)));
        label.setTextColor(onTeamFill(context, teamA));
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

    // ---------------------------------------------------------------- Trumps

    /**
     * Displays the icon of the trump (icons of the first version) on a small light "playing card",
     * so that the black and red icons stay readable in dark mode.
     */
    public static void bindTrumpIcon(@NonNull ImageView imageView, @NonNull RoundType type) {
        Context context = imageView.getContext();
        GradientDrawable background = new GradientDrawable();
        background.setColor(ContextCompat.getColor(context, R.color.card_tile));
        background.setCornerRadius(dp(context, 8));
        background.setStroke(Math.max(1, dp(context, 1)), MaterialColors.getColor(imageView, com.google.android.material.R.attr.colorOutlineVariant));
        imageView.setBackground(background);
        int padding = dp(context, 4);
        imageView.setPadding(padding, padding, padding, padding);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imageView.setImageResource(type.getIconRes());
        imageView.setContentDescription(context.getString(type.getLabelRes()));
    }

    // ---------------------------------------------------------------- Chips

    /**
     * @return a single choice chip showing the name of a player, filled with its team colour.
     * Its tag is the player id (1 to 4).
     */
    @NonNull
    public static Chip createPlayerChip(@NonNull LayoutInflater inflater, @NonNull ViewGroup parent, @NonNull Belote belote, int playerId) {
        Chip chip = (Chip) inflater.inflate(R.layout.item_chip_filter, parent, false);
        chip.setId(View.generateViewId());
        chip.setTag(playerId);
        chip.setText(belote.getPlayerFromId(playerId).getName());
        // No check mark: it makes the chip wider and the chips below jump to another line.
        chip.setCheckedIconVisible(false);
        styleTeamChip(chip, Player.isTeamA(playerId), true);
        return chip;
    }

    /**
     * Colours a chip with the colours of a team: always filled, so that the teams are obvious.
     * @param checkable true if the chip can be selected: the strong team colour then marks the selection.
     */
    public static void styleTeamChip(@NonNull Chip chip, boolean teamA, boolean checkable) {
        Context context = chip.getContext();
        int fill = teamFill(context, teamA);
        int onFill = onTeamFill(context, teamA);
        int container = teamContainer(context, teamA);
        int onContainer = onTeamContainer(context, teamA);
        if (checkable) {
            int[][] states = {{android.R.attr.state_checked}, {}};
            chip.setChipBackgroundColor(new ColorStateList(states, new int[]{fill, container}));
            chip.setTextColor(new ColorStateList(states, new int[]{onFill, onContainer}));
            chip.setChipStrokeColor(new ColorStateList(states, new int[]{
                    MaterialColors.getColor(chip, com.google.android.material.R.attr.colorOnSurface), container}));
            chip.setChipStrokeWidth(dp(context, 2));
        } else {
            chip.setChipBackgroundColor(ColorStateList.valueOf(container));
            chip.setTextColor(onContainer);
            chip.setCloseIconTint(ColorStateList.valueOf(onContainer));
            chip.setChipIconTint(ColorStateList.valueOf(onContainer));
            chip.setChipStrokeWidth(0);
        }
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
