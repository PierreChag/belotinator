package com.poulpinou.belotinator.core;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.poulpinou.belotinator.BelotinatorApp;
import com.poulpinou.belotinator.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class Player {

    public static final ArrayList<Player> PLAYERS_LIST = loadPlayersList();
    /** Players that were deleted but still appear in some saved games. */
    private static final Map<UUID, Player> DELETED_PLAYERS = new HashMap<>();

    private final UUID uuid;
    private final String name;
    /** True for a deleted player whose real name is unknown: its name is only a localized placeholder. */
    private boolean placeholderName;

    // Statistics, computed from the finished games.
    private final int[] dataColor = new int[7], dataWithoutTrump = new int[7], dataAllTrump = new int[7], colorWinRates = new int[8];
    private final Map<UUID, StatsWithPlayer> statsWithPlayerMap = new HashMap<>();
    private int playedGames, wonGames, totalDeclarationPoint, squaredJack;

    public Player(UUID uuid, String name) {
        this.name = name;
        this.uuid = uuid;
    }

    /**
     * Creates a new player from its name only: gives it a UUID and saves it.
     * @param name The name of the player.
     * @return the new player.
     */
    @NonNull
    public static Player create(@NonNull String name) {
        Player player = new Player(UUID.randomUUID(), name.trim());
        PLAYERS_LIST.add(player);
        savePlayers();
        return player;
    }

    /**
     * @return true if a player already uses this name (case and surrounding spaces are ignored).
     */
    public static boolean isNameTaken(@NonNull String name) {
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        for (Player player : PLAYERS_LIST) {
            if (player.getName().trim().toLowerCase(Locale.ROOT).equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @param playerId:
     * <p>- 1: playerA TeamA
     * <p>- 2: playerA TeamB
     * <p>- 3: playerB TeamA
     * <p>- 4: playerB TeamB
     * @return true if the player is in TeamA, else otherwise.
     */
    public static boolean isTeamA(int playerId) {
        return playerId == 1 || playerId == 3;
    }

    /**
     * @return the unique UUID of this player.
     */
    public UUID getUuid() {
        return this.uuid;
    }

    /**
     * @return the name of this player.
     */
    public String getName() {
        return this.name;
    }

    /**
     * @return true if the name of this player is a placeholder (deleted player with an unknown name).
     */
    public boolean hasPlaceholderName() {
        return this.placeholderName;
    }

    @NonNull
    @Override
    public String toString() {
        return this.name;
    }

    // ------------------------------------------------------------------------------------------
    // Statistics
    // ------------------------------------------------------------------------------------------

    private void resetStats() {
        Arrays.fill(this.dataColor, 0);
        Arrays.fill(this.dataWithoutTrump, 0);
        Arrays.fill(this.dataAllTrump, 0);
        Arrays.fill(this.colorWinRates, 0);
        this.statsWithPlayerMap.clear();
        this.playedGames = 0;
        this.wonGames = 0;
        this.totalDeclarationPoint = 0;
        this.squaredJack = 0;
    }

    /**
     * Resets the statistics of every player and computes them again from the finished games.
     * Needed when a game or a round is deleted.
     */
    public static void recomputeAllStats() {
        for (Player player : PLAYERS_LIST) player.resetStats();
        for (Player player : DELETED_PLAYERS.values()) player.resetStats();
        for (Belote belote : Belote.BELOTES_LIST) {
            if (belote.isFinished()) {
                belote.computeStats();
            }
        }
    }

    /**
     * Loops in the round of the belote and add all the information to player's data.
     * @param belote game to be added to the stats
     * @param playerId of the player (1 to 4, see {@link Belote#getPlayerFromId(int)}).
     */
    public void addDataBelote(Belote belote, int playerId) {
        this.playedGames++;
        //We check if there is stats for the relationship with the 3 other players in the map.
        for (int i = 1; i <= 4; i++) {
            if (i != playerId) {
                UUID uuid = belote.getPlayerFromId(i).getUuid();
                if (!this.statsWithPlayerMap.containsKey(uuid)) {
                    this.statsWithPlayerMap.put(uuid, new StatsWithPlayer());
                }
            }
        }
        StatsWithPlayer statsWithTeammate = this.statsWithPlayerMap.get(belote.getTeammatePlayerUUID(playerId));
        if (statsWithTeammate == null) {
            // The same player was selected twice in this game (old versions allowed it).
            statsWithTeammate = new StatsWithPlayer();
        }
        statsWithTeammate.numberOfBelotesInMyTeam++;
        if (belote.getBeloteResult() == Utils.Result.wonBy(isTeamA(playerId))) {
            this.wonGames++;
            statsWithTeammate.numberOfBelotesWonInMyTeam++;
        }
        for (Round round : belote.getRoundsList()) {
            this.addDataRound(round, playerId);
            if (round.getLeaderPlayerId() == playerId && round.getStartingPlayerId() != playerId) {
                StatsWithPlayer statsWithStartingPlayer = this.statsWithPlayerMap.get(belote.getPlayerFromId(round.getStartingPlayerId()).getUuid());
                if (statsWithStartingPlayer != null) {
                    statsWithStartingPlayer.numberOfRoundsStartedWhenImLeader++;
                    if (!round.wonByPlayer(playerId)) {
                        statsWithStartingPlayer.numberOfRoundsStartedAndLostWhenImLeader++;
                    }
                }
            }
            for (Round.PlayerDeclaration declaration : round.getDeclarationList()) {
                if (declaration.getPlayerId() == playerId) {
                    if (declaration.getDeclarationType() == DeclarationType.SQUARE_JACK) {
                        this.squaredJack++;
                    }
                    this.totalDeclarationPoint += declaration.getDeclarationType().getValue(round.getType());
                }
            }
        }
    }

    /**
     * Fills the dataArray with the data from the corresponding Round:
     * <p>- 0: Number of played rounds as leader
     * <p>- 1: Number of won rounds as leader
     * <p>- 2: Number of played rounds as supporter
     * <p>- 3: Number of won rounds as supporter
     * <p>- 4: Number of played rounds as defender
     * <p>- 5: Number of won rounds as defender
     * <p>- 6: Total points as leader
     */
    private void addDataRound(Round round, int playerID) {
        boolean playerIsTeamA = isTeamA(playerID);
        boolean playerWonRound = round.wonByPlayer(playerID);
        int[] dataArray = this.getDataArrayFromRound(round);
        if (round.getLeaderPlayerId() == playerID) {
            dataArray[0]++;
            if (playerWonRound) dataArray[1]++;
            dataArray[6] += round.getFinalPoints(playerIsTeamA);
            if (round.getType() != RoundType.WITHOUT_TRUMP && round.getType() != RoundType.ALL_TRUMP) {
                this.colorWinRates[round.getType().getId() * 2]++;
                if (playerWonRound) this.colorWinRates[round.getType().getId() * 2 + 1]++;
            }
        } else if (round.leaderIsTeamA() != playerIsTeamA) {
            dataArray[4]++;
            if (playerWonRound) dataArray[5]++;
        } else {
            dataArray[2]++;
            if (playerWonRound) dataArray[3]++;
        }
    }

    /**
     * @param round used to chose the dataArray
     * @return the dataArray storing the data for the round in parameter (COLOR, WITHOUT_TRUMP or ALL_TRUMP)
     */
    private int[] getDataArrayFromRound(Round round) {
        if (round.getType() == RoundType.ALL_TRUMP) {
            return this.dataAllTrump;
        }
        if (round.getType() == RoundType.WITHOUT_TRUMP) {
            return this.dataWithoutTrump;
        }
        return this.dataColor;
    }

    public int getPlayedGames() {
        return this.playedGames;
    }

    public int getWonGames() {
        return this.wonGames;
    }

    public int getTotalDeclarationPoints() {
        return this.totalDeclarationPoint;
    }

    public int getSquaredJacks() {
        return this.squaredJack;
    }

    private int sumOfAllTypes(int index) {
        return this.dataColor[index] + this.dataWithoutTrump[index] + this.dataAllTrump[index];
    }

    public int getRoundsTakenAsLeader() {
        return this.sumOfAllTypes(0);
    }

    public int getRoundsWonAsLeader() {
        return this.sumOfAllTypes(1);
    }

    public int getRoundsAsDefender() {
        return this.sumOfAllTypes(4);
    }

    public int getRoundsWonAsDefender() {
        return this.sumOfAllTypes(5);
    }

    /**
     * @return the number of rounds this player took with this trump.
     */
    public int getRoundsTakenAsLeader(RoundType type) {
        return switch (type) {
            case WITHOUT_TRUMP -> this.dataWithoutTrump[0];
            case ALL_TRUMP -> this.dataAllTrump[0];
            default -> this.colorWinRates[type.getId() * 2];
        };
    }

    /**
     * @return the number of rounds this player took and won with this trump.
     */
    public int getRoundsWonAsLeader(RoundType type) {
        return switch (type) {
            case WITHOUT_TRUMP -> this.dataWithoutTrump[1];
            case ALL_TRUMP -> this.dataAllTrump[1];
            default -> this.colorWinRates[type.getId() * 2 + 1];
        };
    }

    /**
     * @return the teammate with the best win rate with this player (null if none).
     */
    @Nullable
    public Player getBestTeammate() {
        Player best = null;
        double bestRate = -1;
        int bestGames = 0;
        for (Map.Entry<UUID, StatsWithPlayer> entry : this.statsWithPlayerMap.entrySet()) {
            StatsWithPlayer stats = entry.getValue();
            if (stats.numberOfBelotesInMyTeam == 0) continue;
            double rate = (double) stats.numberOfBelotesWonInMyTeam / stats.numberOfBelotesInMyTeam;
            if (rate > bestRate || (rate == bestRate && stats.numberOfBelotesInMyTeam > bestGames)) {
                bestRate = rate;
                bestGames = stats.numberOfBelotesInMyTeam;
                best = getPlayerFromUUID(entry.getKey(), null);
            }
        }
        return best;
    }

    /**
     * @return the statistics of this player with the given teammate (null if they never played together).
     */
    @Nullable
    public StatsWithPlayer getStatsWith(@NonNull Player other) {
        return this.statsWithPlayerMap.get(other.getUuid());
    }

    // ------------------------------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------------------------------

    /**
     * Removes the player in parameter from the player list and from the save file.
     * The player is kept in memory so that the games already played still display its name.
     * @param player The player to be removed.
     */
    public static void removePlayer(Player player) {
        PLAYERS_LIST.remove(player);
        DELETED_PLAYERS.put(player.getUuid(), player);
        savePlayers();
    }

    /**
     * Saves the list of players in its JSON file.
     */
    public static void savePlayers() {
        JSONArray playersArrayJson = new JSONArray();
        try {
            for (Player player : PLAYERS_LIST) {
                JSONObject thisPlayerJson = new JSONObject();
                thisPlayerJson.put("uuid", player.getUuid().toString());
                thisPlayerJson.put("name", player.getName());
                playersArrayJson.put(thisPlayerJson);
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
        Storage.writeFile(Storage.getMainDirectory(), Storage.PLAYERS_LIST_FILE_NAME, playersArrayJson.toString());
    }

    /**
     * Reads the JSON file storing the list of player. Create an instance of Player for each entry found.
     * @return the ArrayList containing the list of all loaded players.
     */
    private static ArrayList<Player> loadPlayersList() {
        ArrayList<Player> list = new ArrayList<>();
        String fileToString = Storage.readFile(Storage.getMainDirectory(), Storage.PLAYERS_LIST_FILE_NAME);
        if (fileToString != null) {
            try {
                JSONArray data = new JSONArray(fileToString);
                for (int i = 0; i < data.length(); i++) {
                    JSONObject playerJSON = data.getJSONObject(i);
                    list.add(new Player(UUID.fromString(playerJSON.getString("uuid")), playerJSON.getString("name")));
                }
            } catch (JSONException | IllegalArgumentException e) {
                e.printStackTrace();
            }
        }
        return list;
    }

    /**
     * @return the players sorted by name.
     */
    @NonNull
    public static List<Player> getPlayersSortedByName() {
        List<Player> list = new ArrayList<>(PLAYERS_LIST);
        list.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        return list;
    }

    /**
     * @return the existing player with this UUID, or null.
     */
    @Nullable
    public static Player findByUUID(@Nullable UUID uuid) {
        if (uuid == null) return null;
        for (Player player : PLAYERS_LIST) {
            if (player.getUuid().equals(uuid)) {
                return player;
            }
        }
        return null;
    }

    /**
     * @param uuid the loaded UUID of the player.
     * @param fallbackName the name to use if the player was deleted (may be null).
     * @return the corresponding instance of Player. If the player was deleted, a "deleted player" is
     * returned so that the old games can still be displayed.
     */
    @NonNull
    public static Player getPlayerFromUUID(@NonNull UUID uuid, @Nullable String fallbackName) {
        Player player = findByUUID(uuid);
        if (player != null) {
            return player;
        }
        Player deleted = DELETED_PLAYERS.get(uuid);
        if (deleted == null) {
            String name = fallbackName;
            boolean placeholder = name == null || name.isEmpty();
            if (placeholder) {
                name = BelotinatorApp.get() != null ? BelotinatorApp.get().getString(R.string.deleted_player) : "?";
            }
            deleted = new Player(uuid, name);
            deleted.placeholderName = placeholder;
            DELETED_PLAYERS.put(uuid, deleted);
        }
        return deleted;
    }

    /**
     * @return the immutable list of all players (not deleted).
     */
    public static List<Player> getPlayers() {
        return Collections.unmodifiableList(PLAYERS_LIST);
    }

    public static class StatsWithPlayer {
        public int numberOfBelotesInMyTeam;
        public int numberOfBelotesWonInMyTeam;
        public int numberOfRoundsStartedWhenImLeader;
        public int numberOfRoundsStartedAndLostWhenImLeader;

        private StatsWithPlayer() {
        }
    }
}
