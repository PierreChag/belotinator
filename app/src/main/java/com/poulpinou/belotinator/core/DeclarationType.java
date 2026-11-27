package com.poulpinou.belotinator.core;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.poulpinou.belotinator.R;

public enum DeclarationType {

    BELOTE("belote", 20, R.drawable.declaration_belote, R.string.decl_belote),
    TIERCE("tierce", 20, R.drawable.declaration_string_3, R.string.decl_tierce),
    QUARTE("quarte", 50, R.drawable.declaration_string_4, R.string.decl_quarte),
    QUINTE("quinte", 100, R.drawable.declaration_string_5, R.string.decl_quinte),
    SQUARE_SEVEN("square_seven", 0, R.drawable.declaration_square_7, R.string.decl_square_seven),
    SQUARE_EIGHT("square_eight", 0, R.drawable.declaration_square_8, R.string.decl_square_eight),
    SQUARE_NINE("square_nine", 150, R.drawable.declaration_square_9, R.string.decl_square_nine),
    SQUARE_TEN("square_ten", 100, R.drawable.declaration_square_10, R.string.decl_square_ten),
    SQUARE_JACK("square_jack", 200, R.drawable.declaration_square_v, R.string.decl_square_jack),
    SQUARE_QUEEN("square_queen", 100, R.drawable.declaration_square_d, R.string.decl_square_queen),
    SQUARE_KING("square_king", 100, R.drawable.declaration_square_r, R.string.decl_square_king),
    SQUARE_ACE("square_ace", 100, R.drawable.declaration_square_as, R.string.decl_square_ace);

    private final String name;
    private final int value;
    private final int idIcon;
    private final int labelRes;

    DeclarationType(String name, int value, int idIcon, int labelRes){
        this.labelRes = labelRes;
        this.name = name;
        this.value = value;
        this.idIcon = idIcon;
    }

    public String getName(){
        return this.name;
    }

    @NonNull
    @Override
    public String toString()  {
        return this.getName();
    }

    /**
     * @param type can modify the value of a declaration.
     * @return the current value in points of this declaration.
     */
    public int getValue(RoundType type){
        if(type == RoundType.WITHOUT_TRUMP){
            if(this == SQUARE_NINE) return 0;
            if(this == SQUARE_JACK) return 100;
        }
        return this.value;
    }

    /**
     * @return the corresponding resource id.
     */
    public int getIdIcon(){
        return this.idIcon;
    }

    /**
     * @return the string resource of the localized name of this declaration.
     */
    public int getLabelRes(){
        return this.labelRes;
    }

    public static DeclarationType getDeclarationType(String name){
        DeclarationType[] allDeclarationTypes = DeclarationType.values();
        for (DeclarationType declarationType : allDeclarationTypes) {
            if (declarationType.getName().equals(name)) {
                return declarationType;
            }
        }
        return BELOTE;
    }

    /**
     * @return true for the squares (four cards of the same rank).
     */
    public boolean isSquare() {
        return this.name.startsWith("square_");
    }

    /**
     * @return the sequences and the belote, in the order of their value.
     */
    public static List<DeclarationType> getSequences() {
        return Arrays.asList(BELOTE, TIERCE, QUARTE, QUINTE);
    }

    /**
     * @param type the current trump, which can change the value of some squares.
     * @return the squares sorted from the most to the least valuable (then by rank, highest first).
     */
    public static List<DeclarationType> getSquaresByValue(RoundType type) {
        List<DeclarationType> squares = new ArrayList<>();
        for (DeclarationType declarationType : values()) {
            if (declarationType.isSquare()) squares.add(declarationType);
        }
        squares.sort((a, b) -> {
            int byValue = Integer.compare(b.getValue(type), a.getValue(type));
            return byValue != 0 ? byValue : Integer.compare(b.ordinal(), a.ordinal());
        });
        return squares;
    }
}
