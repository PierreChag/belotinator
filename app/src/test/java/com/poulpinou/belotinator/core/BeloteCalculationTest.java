package com.poulpinou.belotinator.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import java.util.UUID;

public class BeloteCalculationTest {

    private static Belote newBelote(int victoryPoints) {
        return new Belote(System.nanoTime(),
                new Player(UUID.randomUUID(), "Alice"),
                new Player(UUID.randomUUID(), "Bob"),
                new Player(UUID.randomUUID(), "Chloé"),
                new Player(UUID.randomUUID(), "David"),
                victoryPoints);
    }

    /** Creates a complete round where team A made {@code rawPointsA} points (declarations excluded). */
    private static Round round(int leaderId, RoundType type, int rawPointsA) {
        Round round = new Round(1);
        round.setLeaderPlayer(leaderId);
        round.setRoundType(type);
        round.setPointsTeam(true, rawPointsA);
        return round;
    }

    @After
    public void tearDown() {
        Belote.BELOTES_LIST.clear();
    }

    @Test
    public void leaderWins() {
        Round round = round(1, RoundType.CLUB, 100);
        assertEquals(100, round.getFinalPoints(true));
        assertEquals(62, round.getFinalPoints(false));
        assertEquals(Utils.Result.TEAM_A_WON, round.getWinner());
        assertTrue(round.leaderSucceeded());
    }

    @Test
    public void leaderTeamALoses() {
        Round round = round(1, RoundType.HEART, 70);
        assertEquals(0, round.getFinalPoints(true));
        assertEquals(162, round.getFinalPoints(false));
        assertEquals(Utils.Result.TEAM_B_WON, round.getWinner());
        assertFalse(round.leaderSucceeded());
    }

    @Test
    public void leaderTeamBLoses() {
        Round round = round(2, RoundType.SPADE, 100);
        assertEquals(162, round.getFinalPoints(true));
        assertEquals(0, round.getFinalPoints(false));
    }

    @Test
    public void capot() {
        Round round = round(1, RoundType.DIAMOND, 162);
        assertEquals(162 + Utils.POINTS_CAPOT, round.getFinalPoints(true));
        assertEquals(0, round.getFinalPoints(false));
        assertTrue(round.isCapot());
    }

    @Test
    public void multiplierAllTrump() {
        Round round = round(1, RoundType.ALL_TRUMP, 200);
        assertEquals(600, round.getFinalPoints(true));
        assertEquals(58 * 3, round.getFinalPoints(false));
    }

    @Test
    public void pointsAreClamped() {
        Round round = round(1, RoundType.CLUB, 500);
        assertEquals(162, round.getRawPoints(true));
        assertEquals(0, round.getRawPoints(false));
        round.setPointsTeam(true, -20);
        assertEquals(0, round.getRawPoints(true));
        assertEquals(162, round.getRawPoints(false));
    }

    @Test
    public void declarationValueFollowsRoundTypeChanges() {
        Round round = new Round(1);
        round.setLeaderPlayer(1);
        round.addDeclaration(1, DeclarationType.SQUARE_JACK);
        round.setRoundType(RoundType.CLUB);
        assertEquals(200, round.getDeclarationPoints(true));
        round.setRoundType(RoundType.WITHOUT_TRUMP);
        assertEquals(100, round.getDeclarationPoints(true));
        round.removeDeclaration(0);
        assertEquals(0, round.getDeclarationPoints(true));
    }

    @Test
    public void wonWithDeclarationsTeamB() {
        Round round = new Round(1);
        round.setLeaderPlayer(2);
        round.setRoundType(RoundType.CLUB);
        round.addDeclaration(2, DeclarationType.TIERCE);
        round.setPointsTeam(true, 62);
        // 100 + 20 against 62: team B would have won without the declaration.
        assertEquals(Utils.Result.TEAM_B_WON, round.getWinner());
        assertFalse(round.wonWithDeclarations());
    }

    @Test
    public void tieCreatesDisputeResolvedByNextRound() {
        Belote belote = newBelote(3000);
        Round tie = round(1, RoundType.CLUB, 81);
        assertTrue(tie.isInDispute());
        assertEquals(Utils.Result.EQUALITY, tie.getWinner());
        assertEquals(0, tie.getFinalPoints(true));
        assertEquals(81, tie.getFinalPoints(false));

        assertEquals(0, belote.addRound(tie));
        assertEquals(0, belote.getTeamAPoints());
        assertEquals(81, belote.getTeamBPoints());
        assertEquals(81, belote.getPointsInDispute());

        // Team B leads and fails: team A wins this round and gets the 81 points in dispute.
        assertEquals(1, belote.addRound(round(2, RoundType.CLUB, 100)));
        assertEquals(162 + 81, belote.getTeamAPoints());
        assertEquals(81, belote.getTeamBPoints());
        assertFalse(tie.isInDispute());
        assertEquals(81, tie.getFinalPoints(true));
        assertEquals(0, belote.getPointsInDispute());
    }

    @Test
    public void deleteRoundRecomputesTheGame() {
        Belote belote = newBelote(3000);
        belote.addRound(round(1, RoundType.CLUB, 100));   // 100 / 62
        belote.addRound(round(1, RoundType.CLUB, 81));    // dispute: 0 / 81
        belote.addRound(round(2, RoundType.CLUB, 100));   // 162 / 0, +81 for team A
        assertEquals(100 + 162 + 81, belote.getTeamAPoints());
        assertEquals(62 + 81, belote.getTeamBPoints());

        // Deleting the last round puts the tie back in dispute.
        Round removed = belote.deleteRound(2);
        assertNotNull(removed);
        assertEquals(2, belote.getRoundsList().size());
        assertEquals(100, belote.getTeamAPoints());
        assertEquals(62 + 81, belote.getTeamBPoints());
        assertTrue(belote.getRoundsList().get(1).isInDispute());

        // Undo.
        belote.insertRound(2, removed);
        assertEquals(100 + 162 + 81, belote.getTeamAPoints());
        assertEquals(62 + 81, belote.getTeamBPoints());

        // Deleting the tie removes the dispute.
        belote.deleteRound(1);
        assertEquals(100 + 162, belote.getTeamAPoints());
        assertEquals(62, belote.getTeamBPoints());
    }

    @Test
    public void deletingTheWinningRoundReopensTheGame() {
        Belote belote = newBelote(300);
        belote.addRound(round(1, RoundType.CLUB, 100));
        assertFalse(belote.isFinished());
        belote.addRound(round(1, RoundType.CLUB, 162));
        assertEquals(Utils.Result.TEAM_A_WON, belote.getBeloteResult());

        belote.deleteRound(1);
        assertEquals(Utils.Result.IN_PROGRESS, belote.getBeloteResult());
        assertEquals(100, belote.getTeamAPoints());
    }

    @Test
    public void jsonRoundTripKeepsDeclarationPoints() {
        Round round = new Round(3);
        round.setLeaderPlayer(1);
        round.setRoundType(RoundType.HEART);
        round.addDeclaration(1, DeclarationType.BELOTE);
        round.addDeclaration(2, DeclarationType.QUARTE);
        round.setPointsTeam(true, 90);

        Round loaded = Round.loadJSON(round.getJson());
        assertNotNull(loaded);
        assertEquals(20, loaded.getDeclarationPoints(true));
        assertEquals(50, loaded.getDeclarationPoints(false));
        assertEquals(round.getFinalPoints(true), loaded.getFinalPoints(true));
        assertEquals(round.getFinalPoints(false), loaded.getFinalPoints(false));
        assertEquals(round.getMinimalPointsForLeader(), loaded.getMinimalPointsForLeader());
    }

    @Test
    public void nextStartingPlayerRotates() {
        Belote belote = newBelote(3000);
        assertEquals(0, belote.getDefaultStartingPlayerForNextRound());
        assertEquals(2, belote.getNextStartingPlayer(1));
        assertEquals(1, belote.getNextStartingPlayer(4));
        assertEquals(0, belote.getNextStartingPlayer(0));
    }
}
