package com.poulpinou.belotinator.core;

public final class Utils {

    public static final int DEFAULT_VICTORY_POINTS = 3000;
    public static final int MAX_VICTORY_POINTS = 100_000;
    public static final int POINTS_CAPOT = 90;

    private Utils() {}

    public enum Result {
        IN_PROGRESS("in_progress"),
        TEAM_A_WON("team_A_won"),
        EQUALITY("equality"),
        TEAM_B_WON("team_B_won");

        private final String name;

        Result(String name) {
            this.name = name;
        }

        /**
         * @return True if one of the two teams won, false otherwise.
         */
        public boolean isFinished() {
            return this == TEAM_A_WON || this == TEAM_B_WON;
        }

        /**
         * @return A unique ID used to save this enum in the JSON file.
         */
        public String getName() {
            return this.name;
        }

        /**
         * @param teamA true for team A.
         * @return the Result meaning that this team won.
         */
        public static Result wonBy(boolean teamA) {
            return teamA ? TEAM_A_WON : TEAM_B_WON;
        }

        /**
         * @param name Loaded result's name.
         * @return The corresponding value of Result instance.
         */
        public static Result fromId(String name) {
            for (Result result : Result.values()) {
                if (result.getName().equals(name)) {
                    return result;
                }
            }
            return IN_PROGRESS;
        }
    }
}
