package com.poulpinou.belotinator.fragments;

import android.content.Context;
import android.graphics.Typeface;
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
    static View create(@NonNull LayoutInflater inflater, @NonNull ViewGroup parent, @NonNull Belote belote, @NonNull View.OnClickListener onClick) {
        ItemGameBinding card = ItemGameBinding.inflate(inflater, parent, false);
        Context context = parent.getContext();

        card.textDate.setText(belote.getDateInLongString());
        int rounds = belote.getRoundsList().size();
        String roundsText = context.getResources().getQuantityString(R.plurals.rounds_count, rounds, rounds);
        String status = context.getString(belote.isFinished() ? R.string.status_finished : R.string.status_in_progress);
        card.textStatus.setText(context.getString(R.string.dot_separated, status, roundsText));

        card.textTeamA.setText(UiUtils.teamName(context, belote, true));
        card.textTeamB.setText(UiUtils.teamName(context, belote, false));
        card.textScoreA.setText(UiUtils.formatPoints(belote.getTeamAPoints()));
        card.textScoreB.setText(UiUtils.formatPoints(belote.getTeamBPoints()));

        if (belote.isFinished()) {
            boolean teamAWon = belote.getBeloteResult() == Utils.Result.TEAM_A_WON;
            markWinner(context, teamAWon ? card.textTeamA : card.textTeamB, teamAWon);
            (teamAWon ? card.textTeamB : card.textTeamA).setAlpha(0.7f);
            (teamAWon ? card.textScoreB : card.textScoreA).setAlpha(0.7f);
        }

        card.getRoot().setOnClickListener(onClick);
        return card.getRoot();
    }

    private static void markWinner(@NonNull Context context, @NonNull TextView teamText, boolean teamA) {
        Drawable trophy = ContextCompat.getDrawable(context, R.drawable.ic_trophy);
        if (trophy != null) {
            trophy = trophy.mutate();
            trophy.setTint(UiUtils.teamColor(context, teamA));
            int size = UiUtils.dp(context, 18);
            trophy.setBounds(0, 0, size, size);
            teamText.setCompoundDrawablesRelative(trophy, null, null, null);
        }
        teamText.setTypeface(teamText.getTypeface(), Typeface.BOLD);
    }
}
