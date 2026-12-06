package com.poulpinou.belotinator.fragments;

import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModel;

import com.poulpinou.belotinator.core.Round;

import java.util.UUID;

/**
 * Keeps the state of the game screen when the screen is rotated (or the theme changes):
 * the round being filled is not lost anymore.
 */
public class BeloteViewModel extends ViewModel {

    /** Id of the displayed game, null while the teams are being chosen. */
    @Nullable
    String beloteId;

    /** The round being filled. */
    @Nullable
    Round newRound;

    /** The players chosen for each seat (index 1 to 4) while creating the game. */
    @Nullable
    UUID[] seats;
}
