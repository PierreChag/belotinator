package com.poulpinou.belotinator.core;

import com.poulpinou.belotinator.R;

public enum RoundType {

    CLUB("club", 0, 1, 162, "♣︎", false, R.string.club_trump),
    DIAMOND("diamond", 1, 1, 162, "♦︎", true, R.string.diamond_trump),
    HEART("heart", 2, 1, 162, "♥︎", true, R.string.heart_trump),
    SPADE("spade", 3, 1, 162, "♠︎", false, R.string.spade_trump),
    WITHOUT_TRUMP("without_trump", 4, 4, 130, "SA", false, R.string.without_trump),
    ALL_TRUMP("all_trump", 5, 3, 258, "TA", false, R.string.all_trumps);

    private final String name;
    private final int scoreMultiplier, id, pointsPerRound, labelRes;
    private final String symbol;
    private final boolean red;

    RoundType(String name, int id, int scoreMultiplier, int pointsPerRound, String symbol, boolean red, int labelRes) {
        this.name = name;
        this.id = id;
        this.scoreMultiplier = scoreMultiplier;
        this.pointsPerRound = pointsPerRound;
        this.symbol = symbol;
        this.red = red;
        this.labelRes = labelRes;
    }

    public String getName() {
        return this.name;
    }

    public int getId() {
        return this.id;
    }

    public int getPointsPerRound() {
        return this.pointsPerRound;
    }

    public int getMultiplier() {
        return this.scoreMultiplier;
    }

    /**
     * @return the symbol displayed for this trump: the suit (text presentation, not emoji), "SA" or "TA".
     */
    public String getSymbol() {
        return this.symbol;
    }

    /**
     * @return true for hearts and diamonds.
     */
    public boolean isRed() {
        return this.red;
    }

    /**
     * @return the string resource of the localized name of this trump.
     */
    public int getLabelRes() {
        return this.labelRes;
    }

    public static RoundType getRoundType(String name) {
        for (RoundType roundType : RoundType.values()) {
            if (roundType.getName().equals(name)) {
                return roundType;
            }
        }
        return CLUB;
    }
}
