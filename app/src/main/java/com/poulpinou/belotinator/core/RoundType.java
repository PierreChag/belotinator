package com.poulpinou.belotinator.core;

import com.poulpinou.belotinator.R;

public enum RoundType {

    CLUB("club", 0, 1, 162, R.drawable.trump_club, R.string.club_trump),
    DIAMOND("diamond", 1, 1, 162, R.drawable.trump_diamond, R.string.diamond_trump),
    HEART("heart", 2, 1, 162, R.drawable.trump_heart, R.string.heart_trump),
    SPADE("spade", 3, 1, 162, R.drawable.trump_spade, R.string.spade_trump),
    WITHOUT_TRUMP("without_trump", 4, 4, 130, R.drawable.trump_without_trump, R.string.without_trump),
    ALL_TRUMP("all_trump", 5, 3, 258, R.drawable.trump_all_trump, R.string.all_trumps);

    private final String name;
    private final int scoreMultiplier, id, pointsPerRound, labelRes;
    private final int iconRes;

    RoundType(String name, int id, int scoreMultiplier, int pointsPerRound, int iconRes, int labelRes) {
        this.name = name;
        this.id = id;
        this.scoreMultiplier = scoreMultiplier;
        this.pointsPerRound = pointsPerRound;
        this.iconRes = iconRes;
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
     * @return the icon of this trump (the icons of the first version of the app).
     */
    public int getIconRes() {
        return this.iconRes;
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
