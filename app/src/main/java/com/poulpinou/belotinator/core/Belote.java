package com.poulpinou.belotinator.core;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.poulpinou.belotinator.core.Utils.Result;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Belote {

    private static final String[] PLAYER_KEYS = {"playerAEquipA", "playerAEquipB", "playerBEquipA", "playerBEquipB"};

    public static final ArrayList<Belote> BELOTES_LIST = new ArrayList<>();
    static {
        loadBelotesList();
    }

    private final long dateInMillis;
    private final String fileName;
    private final Player playerATeamA, playerBTeamA, playerATeamB, playerBTeamB;
    private final int victoryPoints;
    private Result beloteResult = Result.IN_PROGRESS;
    private int teamAPoints, teamBPoints;
    private final ArrayList<Round> roundsList = new ArrayList<>();

    /**
     * Creates a new Belote instance and adds it to the list of games.
     * @param dateInMillis When the belote game happened in milliseconds
     * @param playerATeamA Player A in team A (id: 1)
     * @param playerATeamB Player A in team B (id: 2)
     * @param playerBTeamA Player B in team A (id: 3)
     * @param playerBTeamB Player B in team B (id: 4)
     * @param victoryPoints Points required to win the game
     */
    public Belote(long dateInMillis, Player playerATeamA, Player playerATeamB, Player playerBTeamA, Player playerBTeamB, int victoryPoints) {
        this(null, dateInMillis, playerATeamA, playerATeamB, playerBTeamA, playerBTeamB, victoryPoints);
    }

    private Belote(@Nullable String fileName, long dateInMillis, Player playerATeamA, Player playerATeamB, Player playerBTeamA, Player playerBTeamB, int victoryPoints) {
        this.dateInMillis = dateInMillis;
        this.fileName = fileName != null ? fileName : generateFileName(dateInMillis);
        this.playerATeamA = playerATeamA;
        this.playerATeamB = playerATeamB;
        this.playerBTeamA = playerBTeamA;
        this.playerBTeamB = playerBTeamB;
        this.victoryPoints = victoryPoints;
        BELOTES_LIST.add(this);
    }

    /**
     * Two games created during the same minute used to share the same file (and overwrite each other).
     * New games use the time in milliseconds, and a suffix if needed.
     */
    private static String generateFileName(long dateInMillis) {
        String base = "belote_" + dateInMillis;
        String candidate = base + ".json";
        int suffix = 1;
        while (findById(candidate) != null) {
            candidate = base + "_" + suffix++ + ".json";
        }
        return candidate;
    }

    /**
     * @return the unique identifier of this game (its file name).
     */
    @NonNull
    public String getId() {
        return this.fileName;
    }

    /**
     * @return the Belote with this id, or null if it doesn't exist (anymore).
     */
    @Nullable
    public static Belote findById(@Nullable String id) {
        if (id == null) return null;
        for (Belote belote : BELOTES_LIST) {
            if (belote.fileName.equals(id)) {
                return belote;
            }
        }
        return null;
    }

    /**
     * @return all the games, the most recent first.
     */
    @NonNull
    public static List<Belote> getBelotesSortedByDate() {
        List<Belote> list = new ArrayList<>(BELOTES_LIST);
        list.sort(Comparator.comparingLong((Belote belote) -> belote.dateInMillis).reversed());
        return list;
    }

    /**
     * Adds the round in input in the Belote round list, computes the total points, and save to json.
     * @param newRound to be added.
     * @return the number of previous rounds that were updated because of dispute resolution.
     */
    public int addRound(Round newRound) {
        int roundsToUpdate = this.appendRound(newRound);
        this.beloteResult = this.computeResult();
        if (this.isFinished()) {
            this.computeStats();
        }
        this.saveBelote();
        return roundsToUpdate;
    }

    /**
     * Deletes a round and computes again the whole game (scores, disputes, result).
     * A finished game may be in progress again after this.
     * @param index of the round in the list.
     * @return the removed round (so that it can be restored with {@link #insertRound(int, Round)}).
     */
    @Nullable
    public Round deleteRound(int index) {
        if (index < 0 || index >= this.roundsList.size()) {
            return null;
        }
        Round removed = this.roundsList.remove(index);
        this.recomputeFromRounds();
        this.saveBelote();
        Player.recomputeAllStats();
        return removed;
    }

    /**
     * Inserts back a round (used to undo a deletion) and computes again the whole game.
     */
    public void insertRound(int index, @NonNull Round round) {
        int safeIndex = Math.max(0, Math.min(index, this.roundsList.size()));
        this.roundsList.add(safeIndex, round);
        this.recomputeFromRounds();
        this.saveBelote();
        Player.recomputeAllStats();
    }

    /**
     * Replays every round from the beginning, exactly as if they were added one by one.
     */
    private void recomputeFromRounds() {
        List<Round> rounds = new ArrayList<>(this.roundsList);
        this.roundsList.clear();
        this.teamAPoints = 0;
        this.teamBPoints = 0;
        for (Round round : rounds) {
            round.computesFinalPoints();
            this.appendRound(round);
        }
        this.beloteResult = this.computeResult();
    }

    /**
     * Adds the round to the list and updates the total points.
     * @return the number of previous rounds that were updated because of dispute resolution.
     */
    private int appendRound(Round newRound) {
        this.roundsList.add(newRound);
        this.teamAPoints += newRound.getFinalPoints(true);
        this.teamBPoints += newRound.getFinalPoints(false);
        return this.resolvePreviousDisputes(newRound.getWinner());
    }

    private Result computeResult() {
        if (this.teamAPoints > this.teamBPoints && this.teamAPoints >= this.victoryPoints) {
            return Result.TEAM_A_WON;
        }
        if (this.teamBPoints > this.teamAPoints && this.teamBPoints >= this.victoryPoints) {
            return Result.TEAM_B_WON;
        }
        return Result.IN_PROGRESS;
    }

    /**
     * Gives the points of the previous rounds in dispute to the winner of the last round.
     * @param roundResult is the result of the last Round (already in the list).
     * @return the number of previous Rounds that were updated because of dispute resolution.
     */
    private int resolvePreviousDisputes(Result roundResult) {
        if (!roundResult.isFinished()) {
            return 0;
        }
        boolean winnerIsTeamA = (roundResult == Result.TEAM_A_WON);
        int roundUpdated = 0;
        int points = 0;
        // The last round is the one that was just added: we start from the one before.
        for (int i = this.roundsList.size() - 2; i >= 0; i--) {
            Round round = this.roundsList.get(i);
            if (round.isInDispute()) {
                points += round.resolveDispute(winnerIsTeamA);
                roundUpdated++;
            } else {
                break;
            }
        }
        if (winnerIsTeamA) {
            this.teamAPoints += points;
        } else {
            this.teamBPoints += points;
        }
        return roundUpdated;
    }

    /**
     * @return the points currently in dispute, waiting for the winner of the next round.
     */
    public int getPointsInDispute() {
        int points = 0;
        for (int i = this.roundsList.size() - 1; i >= 0; i--) {
            Round round = this.roundsList.get(i);
            if (!round.isInDispute()) break;
            points += Math.max(round.getFinalPoints(true), round.getFinalPoints(false));
        }
        return points;
    }

    /**
     * @return an unmodifiable view of the Rounds of this belote.
     */
    public List<Round> getRoundsList() {
        return Collections.unmodifiableList(this.roundsList);
    }

    public int getTeamAPoints() {
        return this.teamAPoints;
    }

    public int getTeamBPoints() {
        return this.teamBPoints;
    }

    public int getTeamPoints(boolean teamA) {
        return teamA ? this.teamAPoints : this.teamBPoints;
    }

    public int getVictoryPoints() {
        return this.victoryPoints;
    }

    public long getDateInMillis() {
        return this.dateInMillis;
    }

    /**
     * @return True if the Belote game is finished, false otherwise.
     */
    public boolean isFinished() {
        return this.beloteResult.isFinished();
    }

    /**
     * @return the current Result of this Belote.
     */
    public Result getBeloteResult() {
        return this.beloteResult;
    }

    /**
     * @param id of the player:
     * <p>- 1: playerA TeamA
     * <p>- 2: playerA TeamB
     * <p>- 3: playerB TeamA
     * <p>- 4: playerB TeamB
     * @return the instance of the corresponding player.
     */
    public Player getPlayerFromId(int id) {
        return switch (id) {
            default -> this.playerATeamA;
            case 2 -> this.playerATeamB;
            case 3 -> this.playerBTeamA;
            case 4 -> this.playerBTeamB;
        };
    }

    /**
     * @return true if this player takes part in this game.
     */
    public boolean hasPlayer(@NonNull Player player) {
        for (int id = 1; id <= 4; id++) {
            if (this.getPlayerFromId(id).getUuid().equals(player.getUuid())) return true;
        }
        return false;
    }

    /**
     * @param playerId of the player (see {@link #getPlayerFromId(int)}).
     * @return the player UUID of the teammate.
     */
    public UUID getTeammatePlayerUUID(int playerId) {
        return this.getPlayerFromId(this.getTeammatePlayerId(playerId)).getUuid();
    }

    /**
     * @param playerId of the player (see {@link #getPlayerFromId(int)}).
     * @return the player id of the teammate.
     */
    public int getTeammatePlayerId(int playerId) {
        if (playerId == 1) return 3;
        if (playerId == 2) return 4;
        if (playerId == 3) return 1;
        return 2;
    }

    /**
     * @param playerId of the current round starting player.
     * @return the player id of the starting player for the next round (0 if unknown).
     */
    public int getNextStartingPlayer(int playerId) {
        if (playerId < 1 || playerId > 4) return 0;
        return playerId == 4 ? 1 : playerId + 1;
    }

    /**
     * @return the most probable starting player for the next round.
     */
    public int getDefaultStartingPlayerForNextRound() {
        if (this.roundsList.isEmpty()) return 0;
        return this.getNextStartingPlayer(this.roundsList.get(this.roundsList.size() - 1).getStartingPlayerId());
    }

    /**
     * @return The date of creation of this belote game in a localized format.
     */
    public String getDateInLongString() {
        return DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT).format(new Date(this.dateInMillis));
    }

    /**
     * Reads the JSON files stored in the folder. Create an instance of Belote for each entry found.
     */
    public static void loadBelotesList() {
        Map<String, String> files = Storage.readAllJsonFiles(Storage.getBelotesDirectory());
        for (Map.Entry<String, String> file : files.entrySet()) {
            loadBelote(file.getKey(), file.getValue());
        }
    }

    /**
     * Creates an instance of Belote from the data in parameter, and stores it in the BELOTES_LIST.
     * @param fileName is the name of the file where the Belote was saved.
     * @param beloteString is the content of the file where the Belote was saved.
     */
    private static void loadBelote(String fileName, String beloteString) {
        try {
            JSONObject beloteJSON = new JSONObject(beloteString);
            Player[] players = new Player[4];
            boolean missingNames = false;
            for (int i = 0; i < 4; i++) {
                String nameKey = PLAYER_KEYS[i] + "Name";
                players[i] = Player.getPlayerFromUUID(UUID.fromString(beloteJSON.getString(PLAYER_KEYS[i])), beloteJSON.optString(nameKey, null));
                // Files saved by the previous versions don't contain the names: they are added.
                missingNames |= !beloteJSON.has(nameKey) && !players[i].hasPlaceholderName();
            }
            Belote loadedBelote = new Belote(
                    fileName,
                    beloteJSON.getLong("date"),
                    players[0], players[1], players[2], players[3],
                    beloteJSON.getInt("victoryPoints"));
            loadedBelote.teamAPoints = beloteJSON.getInt("equipAPoints");
            loadedBelote.teamBPoints = beloteJSON.getInt("equipBPoints");

            boolean needsSave = missingNames;
            // Compatibility code for the first versions.
            if (beloteJSON.has("done")) {
                if (beloteJSON.getBoolean("done")) {
                    loadedBelote.beloteResult = loadedBelote.teamAPoints > loadedBelote.teamBPoints ? Result.TEAM_A_WON : Result.TEAM_B_WON;
                } else {
                    loadedBelote.beloteResult = loadedBelote.teamAPoints > loadedBelote.victoryPoints ? Result.EQUALITY : Result.IN_PROGRESS;
                }
                needsSave = true;
            } else {
                loadedBelote.beloteResult = Result.fromId(beloteJSON.optString("result"));
            }

            JSONArray roundsArrayJson = beloteJSON.getJSONArray("roundsList");
            for (int i = 0; i < roundsArrayJson.length(); i++) {
                Round round = Round.loadJSON(roundsArrayJson.getJSONObject(i));
                if (round != null) {
                    loadedBelote.roundsList.add(round);
                }
            }
            if (loadedBelote.isFinished()) {
                loadedBelote.computeStats();
            }
            if (needsSave) {
                loadedBelote.saveBelote();
            }
        } catch (JSONException | IllegalArgumentException e) {
            e.printStackTrace();
        }
    }

    /**
     * Save the data from the different rounds in each player stats.
     */
    public void computeStats() {
        for (int id = 1; id <= 4; id++) {
            this.getPlayerFromId(id).addDataBelote(this, id);
        }
    }

    /**
     * Saves this game in its own JSON file.
     */
    public void saveBelote() {
        JSONObject thisBeloteJson = new JSONObject();
        try {
            thisBeloteJson.put("date", this.dateInMillis);
            for (int i = 0; i < 4; i++) {
                Player player = this.getPlayerFromId(i + 1);
                thisBeloteJson.put(PLAYER_KEYS[i], player.getUuid().toString());
                // The name is saved too, so that the game can still be displayed if the player is deleted.
                if (!player.hasPlaceholderName()) {
                    thisBeloteJson.put(PLAYER_KEYS[i] + "Name", player.getName());
                }
            }
            thisBeloteJson.put("victoryPoints", this.victoryPoints);
            thisBeloteJson.put("result", this.beloteResult.getName());
            thisBeloteJson.put("equipAPoints", this.teamAPoints);
            thisBeloteJson.put("equipBPoints", this.teamBPoints);
            JSONArray roundsArrayJson = new JSONArray();
            for (Round round : this.roundsList) {
                roundsArrayJson.put(round.getJson());
            }
            thisBeloteJson.put("roundsList", roundsArrayJson);
        } catch (JSONException e) {
            e.printStackTrace();
        }
        Storage.writeFile(Storage.getBelotesDirectory(), this.fileName, thisBeloteJson.toString());
    }

    /**
     * Deletes the game file and removes it from the list.
     */
    public void deleteBelote() {
        Storage.deleteFile(Storage.getBelotesDirectory(), this.fileName);
        BELOTES_LIST.remove(this);
        Player.recomputeAllStats();
    }
}
