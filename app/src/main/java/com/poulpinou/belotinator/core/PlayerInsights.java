package com.poulpinou.belotinator.core;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Fun statistics about a player, computed from its finished games.
 */
public final class PlayerInsights {

    /** Longest series of games won in a row. */
    public int bestWinStreak;
    /** Number of rounds in which the team of the player made all the tricks. */
    public int capots;
    /** Number of belotes declared by the player. */
    public int belotes;
    /** Most points won by the team of the player in a single round. */
    public int biggestRound;
    /** Rounds taken by the player and failed ("dedans"). */
    public int roundsFailed;
    /** Rounds taken / rounds played, in percent. */
    public int roundsTaken, roundsPlayed;
    /** Points of the team of the player in the rounds it took. */
    public int pointsWhenTaking;
    /** Trump the most often chosen by the player (null if none). */
    @Nullable
    public RoundType favoriteTrump;
    public int favoriteTrumpCount;
    /** Opponent against whom the player has the worst win rate (null if none). */
    @Nullable
    public Player nemesis;
    public int nemesisGames, nemesisWins;

    private PlayerInsights() {}

    @NonNull
    public static PlayerInsights compute(@NonNull Player player) {
        PlayerInsights insights = new PlayerInsights();
        List<Belote> games = new ArrayList<>(Belote.getBelotesSortedByDate());
        // Oldest first, for the streaks.
        java.util.Collections.reverse(games);

        Map<RoundType, Integer> trumps = new EnumMap<>(RoundType.class);
        Map<UUID, int[]> againstOpponents = new HashMap<>();
        int currentStreak = 0;

        for (Belote game : games) {
            if (!game.isFinished()) continue;
            int playerId = 0;
            for (int id = 1; id <= 4; id++) {
                if (game.getPlayerFromId(id).getUuid().equals(player.getUuid())) playerId = id;
            }
            if (playerId == 0) continue;
            boolean teamA = Player.isTeamA(playerId);
            boolean won = game.getBeloteResult() == Utils.Result.wonBy(teamA);

            currentStreak = won ? currentStreak + 1 : 0;
            insights.bestWinStreak = Math.max(insights.bestWinStreak, currentStreak);

            for (int id = 1; id <= 4; id++) {
                if (Player.isTeamA(id) == teamA) continue;
                int[] stats = againstOpponents.computeIfAbsent(game.getPlayerFromId(id).getUuid(), k -> new int[2]);
                stats[0]++;
                if (won) stats[1]++;
            }

            for (Round round : game.getRoundsList()) {
                insights.roundsPlayed++;
                int teamPoints = round.getFinalPoints(teamA);
                insights.biggestRound = Math.max(insights.biggestRound, teamPoints);
                if (round.getRawPoints(!teamA) == 0 && round.hasRawPoints()) {
                    insights.capots++;
                }
                if (round.getLeaderPlayerId() == playerId) {
                    insights.roundsTaken++;
                    insights.pointsWhenTaking += teamPoints;
                    if (!round.leaderSucceeded()) insights.roundsFailed++;
                    trumps.merge(round.getType(), 1, Integer::sum);
                }
                for (Round.PlayerDeclaration declaration : round.getDeclarationList()) {
                    if (declaration.getPlayerId() == playerId && declaration.getDeclarationType() == DeclarationType.BELOTE) {
                        insights.belotes++;
                    }
                }
            }
        }

        for (Map.Entry<RoundType, Integer> entry : trumps.entrySet()) {
            if (entry.getValue() > insights.favoriteTrumpCount) {
                insights.favoriteTrump = entry.getKey();
                insights.favoriteTrumpCount = entry.getValue();
            }
        }

        double worstRate = 2;
        for (Map.Entry<UUID, int[]> entry : againstOpponents.entrySet()) {
            int[] stats = entry.getValue();
            double rate = (double) stats[1] / stats[0];
            if (rate < worstRate || (rate == worstRate && stats[0] > insights.nemesisGames)) {
                worstRate = rate;
                insights.nemesis = Player.getPlayerFromUUID(entry.getKey(), null);
                insights.nemesisGames = stats[0];
                insights.nemesisWins = stats[1];
            }
        }
        return insights;
    }
}
