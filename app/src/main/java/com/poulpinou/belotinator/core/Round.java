package com.poulpinou.belotinator.core;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Round {

    private RoundType type = null;
    private int startingPlayerId, leaderPlayerId = 0;
    private int rawPointsA = -1, rawPointsB = -1, declarationPointsA, declarationPointsB, finalPointsA, finalPointsB;
    private final ArrayList<PlayerDeclaration> declarationList = new ArrayList<>();
    private boolean isInDispute = false;

    /**
     * Creates a new instance of Round but all the basic parameters must be initialized manually (RoundType, StartingPlayer and LeaderPlayer).
     * With this constructor, there is no preselected starting player.
     */
    public Round() {
        this(0);
    }

    /**
     * Creates a new instance of Round but all the basic parameters must be initialized manually (RoundType, StartingPlayer and LeaderPlayer).
     * @param defaultStartingPlayer Id of the default starting player.
     */
    public Round(int defaultStartingPlayer) {
        this.startingPlayerId = defaultStartingPlayer;
    }

    /**
     * @return the id of the starting player:
     * <p>- 1: playerA TeamA
     * <p>- 2: playerA TeamB
     * <p>- 3: playerB TeamA
     * <p>- 4: playerB TeamB
     */
    public int getStartingPlayerId() {
        return this.startingPlayerId;
    }

    /**
     * @return the id of the leader player (see {@link #getStartingPlayerId()}), 0 if not chosen yet.
     */
    public int getLeaderPlayerId() {
        return this.leaderPlayerId;
    }

    /**
     * Initializes the basic parameter startingPlayerId.
     * @param playerId in {1, 2, 3, 4}.
     */
    public void setStartingPlayer(int playerId) {
        this.startingPlayerId = playerId;
    }

    /**
     * Initializes the basic parameter leaderPlayerId.
     * @param playerId in {1, 2, 3, 4}.
     */
    public void setLeaderPlayer(int playerId) {
        this.leaderPlayerId = playerId;
    }

    /**
     * @param belote used to retrieve the player list.
     * @return the name of the Leader of this round.
     */
    public String getLeaderPlayerName(Belote belote) {
        return belote.getPlayerFromId(this.leaderPlayerId).getName();
    }

    /**
     * @return true if the leader is in team A.
     */
    public boolean leaderIsTeamA() {
        return Player.isTeamA(this.leaderPlayerId);
    }

    /**
     * Initialize the basic parameter type. The value of the declarations depends on the type,
     * so they are computed again.
     * @param type is the RoundType used to computes the points.
     */
    public void setRoundType(RoundType type) {
        this.type = type;
        this.recomputeDeclarationPoints();
    }

    /**
     * @return the RoundType of this round.
     */
    public RoundType getType() {
        return this.type;
    }

    /**
     * @param teamA is True for Team A, False for Team B.
     * @return the raw Points of the corresponding team (-1 if not filled yet).
     */
    public int getRawPoints(boolean teamA) {
        return teamA ? this.rawPointsA : this.rawPointsB;
    }

    /**
     * @return true if the raw points of the round were filled.
     */
    public boolean hasRawPoints() {
        return this.rawPointsA >= 0 && this.rawPointsB >= 0;
    }

    /**
     * @param teamA is True for Team A, False for Team B.
     * @return the declaration Points of the corresponding team.
     */
    public int getDeclarationPoints(boolean teamA) {
        return teamA ? this.declarationPointsA : this.declarationPointsB;
    }

    /**
     * @param teamA is True for Team A, False for Team B.
     * @return the final Points of the corresponding team.
     */
    public int getFinalPoints(boolean teamA) {
        return teamA ? this.finalPointsA : this.finalPointsB;
    }

    /**
     * @return true if the round is still in dispute.
     */
    public boolean isInDispute() {
        return this.isInDispute;
    }

    /**
     * @return true if a team made all the tricks.
     */
    public boolean isCapot() {
        return this.hasRawPoints() && (this.rawPointsA == 0 || this.rawPointsB == 0);
    }

    /**
     * Checks if the round is in dispute (both teams have the same amount of points).
     * If yes, set the leader final points to 0: they will be given to the winner of the next round.
     */
    public void choseDisputeState() {
        if (this.hasRawPoints() && this.finalPointsA == this.finalPointsB) {
            if (this.leaderIsTeamA()) {
                this.finalPointsA = 0;
            } else {
                this.finalPointsB = 0;
            }
            this.isInDispute = true;
        } else {
            this.isInDispute = false;
        }
    }

    /**
     * Resolves the dispute state of the round by adding the missing points to the winner of the next round.
     * @param nextWinnerIsTeamA is true if the team that won the next round is team A.
     * @return number of points added to the winner score.
     */
    public int resolveDispute(boolean nextWinnerIsTeamA) {
        int pointsToAdd = 0;
        if (this.isInDispute) {
            pointsToAdd = Math.max(this.finalPointsA, this.finalPointsB);
            if (nextWinnerIsTeamA) {
                this.finalPointsA += pointsToAdd;
            } else {
                this.finalPointsB += pointsToAdd;
            }
            this.isInDispute = false;
        }
        return pointsToAdd;
    }

    /**
     * @return an unmodifiable view of the list of declarations.
     */
    public List<PlayerDeclaration> getDeclarationList() {
        return Collections.unmodifiableList(this.declarationList);
    }

    /**
     * @return True if the basic parameters are initialized (RoundType, StartingPlayer and LeaderPlayer).
     */
    public boolean canAddPoints() {
        return this.type != null && this.startingPlayerId != 0 && this.leaderPlayerId != 0;
    }

    /**
     * @return True if the basic parameters are initialized (RoundType, StartingPlayer and LeaderPlayer) and the score is correct.
     */
    public boolean canBeSaved() {
        return this.canAddPoints() && this.hasRawPoints() && this.rawPointsA + this.rawPointsB == this.type.getPointsPerRound();
    }

    /**
     * @return true if nothing was filled in this round yet (except the default starting player).
     */
    public boolean isPristine() {
        return this.type == null && this.leaderPlayerId == 0 && this.declarationList.isEmpty() && !this.hasRawPoints();
    }

    /**
     * Adds the declaration to the declaration list, and computes the points.
     * @param playerId in {1, 2, 3, 4}.
     * @param declarationType of the declaration.
     */
    public void addDeclaration(int playerId, DeclarationType declarationType) {
        this.declarationList.add(new PlayerDeclaration(playerId, declarationType));
        this.recomputeDeclarationPoints();
    }

    /**
     * Removes the declaration from the list and computes the points without this declaration.
     * @param index the position of the declaration in the declarationList.
     */
    public void removeDeclaration(int index) {
        if (index >= 0 && index < this.declarationList.size()) {
            this.declarationList.remove(index);
            this.recomputeDeclarationPoints();
        }
    }

    /**
     * Computes the declaration points of each team from the declaration list and the current round type.
     */
    private void recomputeDeclarationPoints() {
        this.declarationPointsA = 0;
        this.declarationPointsB = 0;
        for (PlayerDeclaration declaration : this.declarationList) {
            int value = declaration.getDeclarationType().getValue(this.type);
            if (declaration.isTeamA()) {
                this.declarationPointsA += value;
            } else {
                this.declarationPointsB += value;
            }
        }
    }

    /**
     * Computes the points (rawPoints without declaration, declarationPoints and finalPoints with multiplier).
     * @param teamA True if points in parameters are teamA's points.
     * @param points Points won during this round, clamped between 0 and the points of the round.
     */
    public void setPointsTeam(boolean teamA, int points) {
        if (this.type == null) return;
        int clamped = Math.max(0, Math.min(points, this.type.getPointsPerRound()));
        this.rawPointsA = teamA ? clamped : this.type.getPointsPerRound() - clamped;
        this.rawPointsB = teamA ? this.type.getPointsPerRound() - clamped : clamped;
        this.computesFinalPoints();
    }

    /**
     * Computes the final Points using raw Points and declaration Points:
     * - final Points take the value 0 if both raw Points are 0.
     * - firstly, computes the sum of the raw Points and the declaration Points.
     * - then applies the multiplies of the roundType.
     */
    public void computesFinalPoints() {
        if (!this.hasRawPoints() || this.type == null) {
            this.finalPointsA = 0;
            this.finalPointsB = 0;
            this.isInDispute = false;
            return;
        }
        this.finalPointsA = this.rawPointsA + this.declarationPointsA;
        this.finalPointsB = this.rawPointsB + this.declarationPointsB;
        if (this.leaderIsTeamA()) {
            if (this.finalPointsB > this.finalPointsA) {
                this.finalPointsA = 0;
                this.finalPointsB = this.type.getPointsPerRound() + this.declarationPointsA + this.declarationPointsB;
            }
        } else {
            if (this.finalPointsB < this.finalPointsA) {
                this.finalPointsA = this.type.getPointsPerRound() + this.declarationPointsA + this.declarationPointsB;
                this.finalPointsB = 0;
            }
        }
        if (this.rawPointsA == 0) this.finalPointsB += Utils.POINTS_CAPOT;
        if (this.rawPointsB == 0) this.finalPointsA += Utils.POINTS_CAPOT;

        //The multiplier is only applied in the end
        this.finalPointsA *= this.type.getMultiplier();
        this.finalPointsB *= this.type.getMultiplier();
        this.choseDisputeState();
    }

    /**
     * @return the Result of this Round. EQUALITY if the round is (or was) in dispute.
     */
    public Utils.Result getWinner() {
        if (this.isInDispute || this.finalPointsA == this.finalPointsB) return Utils.Result.EQUALITY;
        return this.finalPointsA > this.finalPointsB ? Utils.Result.TEAM_A_WON : Utils.Result.TEAM_B_WON;
    }

    /**
     * @return true if the leader's team won this round.
     */
    public boolean leaderSucceeded() {
        return this.getWinner() == Utils.Result.wonBy(this.leaderIsTeamA());
    }

    /**
     * @param playerId:
     * <p>- 1: playerA TeamA
     * <p>- 2: playerA TeamB
     * <p>- 3: playerB TeamA
     * <p>- 4: playerB TeamB
     * @return true if the player is in the team that won.
     */
    public boolean wonByPlayer(int playerId) {
        return this.getWinner() == Utils.Result.wonBy(Player.isTeamA(playerId));
    }

    /**
     * @return true if the round was won thanks to declaration points.
     */
    public boolean wonWithDeclarations() {
        return switch (this.getWinner()) {
            case TEAM_A_WON -> this.finalPointsA - this.type.getMultiplier() * (this.declarationPointsA - this.declarationPointsB) <= this.finalPointsB;
            case TEAM_B_WON -> this.finalPointsB - this.type.getMultiplier() * (this.declarationPointsB - this.declarationPointsA) <= this.finalPointsA;
            default -> false;
        };
    }

    /**
     * Create a JSONObject used to save this Round in json.
     */
    public JSONObject getJson() {
        JSONObject thisRoundJson = new JSONObject();
        try {
            thisRoundJson.put("type", this.type.getName());
            thisRoundJson.put("startingPlayerId", this.startingPlayerId);
            thisRoundJson.put("leaderPlayerId", this.leaderPlayerId);
            thisRoundJson.put("rawPointsA", this.rawPointsA);
            thisRoundJson.put("rawPointsB", this.rawPointsB);
            thisRoundJson.put("finalPointsA", this.finalPointsA);
            thisRoundJson.put("finalPointsB", this.finalPointsB);
            thisRoundJson.put("isInDispute", this.isInDispute);
            JSONArray declarationArrayJson = new JSONArray();
            for (PlayerDeclaration playerDeclaration : this.declarationList) {
                JSONObject thisDeclarationJson = new JSONObject();
                thisDeclarationJson.put("player", playerDeclaration.getPlayerId());
                thisDeclarationJson.put("type", playerDeclaration.getDeclarationType().getName());
                declarationArrayJson.put(thisDeclarationJson);
            }
            thisRoundJson.put("declarationsList", declarationArrayJson);
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return thisRoundJson;
    }

    /**
     * @param roundInJSON the round saved in JSON format.
     * @return a new instance of Round created with the provided data, null if the data is invalid.
     */
    @Nullable
    public static Round loadJSON(JSONObject roundInJSON) {
        Round loadedRound = new Round();
        try {
            loadedRound.type = RoundType.getRoundType(roundInJSON.getString("type"));
            loadedRound.setStartingPlayer(roundInJSON.getInt("startingPlayerId"));
            loadedRound.setLeaderPlayer(roundInJSON.getInt("leaderPlayerId"));
            loadedRound.rawPointsA = roundInJSON.getInt("rawPointsA");
            loadedRound.rawPointsB = roundInJSON.getInt("rawPointsB");
            loadedRound.finalPointsA = roundInJSON.getInt("finalPointsA");
            loadedRound.finalPointsB = roundInJSON.getInt("finalPointsB");
            loadedRound.isInDispute = roundInJSON.optBoolean("isInDispute", false);
            JSONArray declarationArrayJson = roundInJSON.optJSONArray("declarationsList");
            if (declarationArrayJson != null) {
                for (int i = 0; i < declarationArrayJson.length(); i++) {
                    JSONObject thisDeclarationJson = declarationArrayJson.getJSONObject(i);
                    loadedRound.declarationList.add(new PlayerDeclaration(
                            thisDeclarationJson.getInt("player"),
                            DeclarationType.getDeclarationType(thisDeclarationJson.getString("type"))));
                }
            }
            // The declaration points are not saved: they must be computed again from the list.
            loadedRound.recomputeDeclarationPoints();
        } catch (JSONException e) {
            e.printStackTrace();
            loadedRound = null;
        }
        return loadedRound;
    }

    /**
     * Set raw Points and final Points to 0.
     */
    public void clearPoints() {
        this.rawPointsA = -1;
        this.rawPointsB = -1;
        this.finalPointsA = 0;
        this.finalPointsB = 0;
        this.isInDispute = false;
    }

    /**
     * @return the minimal number of points the leader needed to obtain in order to win the Round.
     */
    public int getMinimalPointsForLeader() {
        return (this.type.getPointsPerRound() + this.declarationPointsA + this.declarationPointsB) / 2 - this.getDeclarationPoints(this.leaderIsTeamA()) + 1;
    }

    public static class PlayerDeclaration {

        private final int playerId;
        private final DeclarationType declarationType;

        /**
         * Object used to store each declarations during a round with its player.
         * @param playerId in {1, 2, 3, 4}.
         * @param declarationType of the declaration.
         */
        public PlayerDeclaration(int playerId, @NonNull DeclarationType declarationType) {
            this.playerId = playerId;
            this.declarationType = declarationType;
        }

        @NonNull
        public DeclarationType getDeclarationType() {
            return this.declarationType;
        }

        /**
         * @return the playerId in {1, 2, 3, 4}.
         */
        public int getPlayerId() {
            return this.playerId;
        }

        /**
         * @param belote game to get the player names.
         * @return the name of the declaration owner in the given Belote game.
         */
        public String getPlayerName(Belote belote) {
            return belote.getPlayerFromId(this.playerId).getName();
        }

        /**
         * @return True if this declaration was made by the team A.
         */
        public boolean isTeamA() {
            return Player.isTeamA(this.getPlayerId());
        }
    }
}
