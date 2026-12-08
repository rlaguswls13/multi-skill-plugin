package com.msp.text.jamo;

/**
 * Immutable representation of a decomposed Korean Hangul syllable consisting of
 * Choseong (초성), Jungseong (중성), and optional Jongseong (종성, {@code '\0'} if absent).
 */
public record JamoSyllable(char choseong, char jungseong, char jongseong) {

    public boolean hasJongseong() {
        return jongseong != '\0';
    }

    public String toJamoString() {
        if (hasJongseong()) {
            return new String(new char[]{choseong, jungseong, jongseong});
        }
        return new String(new char[]{choseong, jungseong});
    }

    public char compose() {
        return KoreanJamoDecomposer.composeSyllable(choseong, jungseong, jongseong);
    }
}
