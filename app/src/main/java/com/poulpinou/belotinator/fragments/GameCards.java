package com.poulpinou.belotinator.fragments;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.poulpinou.belotinator.R;
import com.poulpinou.belotinator.core.Belote;
import com.poulpinou.belotinator.core.Utils;
import com.poulpinou.belotinator.databinding.ItemGameBinding;

/**
 * Builds the card summarising a game, used on the home screen and in the history.
 */
final class GameCards {

    private GameCards() {}

    @NonNull
    /**
     * @param showStatus false on the home screen, where all the games are in progress: only the number of rounds is shown.
     */
    static View create(@NonNull LayoutInflater inflater, @NonNull ViewGroup parent, @NonNull Belote belote,
                       boolean showStatus, @NonNull View.OnClickListener onClick) {
        ItemGameBinding card = ItemGameBinding.inflate(inflater, parent, false);
        Context context = parent.getContext();

        card.textDate.setText(belote.getDateInLongString());
        int rounds = belote.getRoundsList().size();
        String roundsText = context.getResources().getQuantityString(R.plurals.rounds_count, rounds, rounds);
        String status = context.getString(belote.isFinished() ? R.string.status_finished : R.string.status_in_progress);
        card.textStatus.setText(showStatus ? context.getString(R.string.dot_separated, status, roundsText) : roundsText);

        card.textTeamA.setText(UiUtils.teamName(context, belote, true));
        card.textTeamB.setText(UiUtils.teamName(context, belote, false));
        UiUtils.styleTeamLabel(card.textTeamA, true);
        UiUtils.styleTeamLabel(card.textTeamB, false);
        card.textScoreA.setText(UiUtils.formatPoints(belote.getTeamAPoints()));
        card.textScoreB.setText(UiUtils.formatPoints(belote.getTeamBPoints()));

        if (belote.isFinished()) {
            boolean teamAWon = belote.getBeloteResult() == Utils.Result.TEAM_A_WON;
            markWinner(context, teamAWon ? card.textScoreA : card.textScoreB, teamAWon);
            (teamAWon ? card.textTeamB : card.textTeamA).setAlpha(0.6f);
            (teamAWon ? card.textScoreB : card.textScoreA).setAlpha(0.6f);
        }

        card.getRoot().setOnClickListener(onClick);
        return card.getRoot();
    }

    /** Puts a trophy before the score of the winning team. */
    private static void markWinner(@NonNull Context context, @NonNull TextView score, boolean teamA) {
        Drawable trophy = ContextCompat.getDrawable(context, R.drawable.ic_trophy);
        if (trophy != null) {
            trophy = trophy.mutate();
            trophy.setTint(UiUtils.teamText(context, teamA));
            int size = UiUtils.dp(context, 22);
            trophy.setBounds(0, 0, size, size);
            score.setCompoundDrawablesRelative(trophy, null, null, null);
        }
    }
}
