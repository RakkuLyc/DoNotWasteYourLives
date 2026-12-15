package com.donotwasteyourlives;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.donotwasteyourlives.lives.LineWrapper;
import java.util.List;
import org.junit.jupiter.api.Test;

class LineWrapperTest {
    @Test
    void phraseWithUpTo37CharactersIsNotBroken() {
        String exactly37 = "a".repeat(37);
        assertEquals(List.of(exactly37), LineWrapper.wrap(exactly37));
        assertEquals(List.of("Be strong and keep moving forward."), LineWrapper.wrap("Be strong and keep moving forward."));
    }

    @Test
    void longPhraseBreaksAfterTheLastVowelEndingWordThatFits() {
        assertEquals(List.of("Perhaps it would be a good idea to", "have more resources..."),
            LineWrapper.wrap("Perhaps it would be a good idea to have more resources..."));
        // would "...to be" fit in 37? No: the last space that fits comes after "be" (a vowel) and is chosen.
        assertEquals(List.of("Don't repurpose your life to be", "useless."),
            LineWrapper.wrap("Don't repurpose your life to be useless."));
    }

    @Test
    void skipsBreakPointsThatWouldLeaveAConsonantAtTheEnd() {
        // "Your determination is sure" ends in a vowel; "...is sure everlasting." has 39 characters and must break
        assertEquals(List.of("Your determination is sure", "everlasting."),
            LineWrapper.wrap("Your determination is sure everlasting."));
        // the previous word ends in a consonant ("is"): it must step back to "sure"
        for (String line : LineWrapper.wrap("Your determination is sure everlasting.").subList(0, 1)) {
            assertTrue(LineWrapper.endsWithVowel(line));
        }
    }

    @Test
    void trailingPunctuationIsIgnoredWhenLookingForTheLastLetter() {
        assertTrue(LineWrapper.endsWithVowel("Take care,"));
        assertTrue(LineWrapper.endsWithVowel("Alone..."));
        assertTrue(!LineWrapper.endsWithVowel("Alas..."));
    }

    @Test
    void fallsBackWhenNoWordEndsInAVowelInsteadOfCuttingWords() {
        List<String> lines = LineWrapper.wrap("strong thing kids and sons bring hard work");
        assertTrue(lines.size() >= 2);
        for (String line : lines) {
            assertTrue(line.length() <= LineWrapper.MAX_LINE, line);
        }
        assertEquals("strong thing kids and sons bring hard work", String.join(" ", lines));
    }

    @Test
    void noSpaceAtAllIsCutAtTheLimitWithoutLosingCharacters() {
        List<String> lines = LineWrapper.wrap("x".repeat(80));
        assertEquals("x".repeat(80), String.join("", lines));
        assertTrue(lines.stream().allMatch(l -> l.length() <= LineWrapper.MAX_LINE));
    }

    @Test
    void anAccentedVowelCountsAsAVowel() {
        assertEquals(List.of("Nobody is waiting for you at the café", "tonight"),
            LineWrapper.wrap("Nobody is waiting for you at the café tonight"));
    }

    @Test
    void pixelWidthGuardBreaksLinesThatAreShortInCharactersButWide() {
        // "fake" width: 10 pixels per character, maximum 250 = 25 characters, even with a limit of 37 characters
        List<String> lines = LineWrapper.wrap("Nobody is waiting for you at the café tonight", 37, l -> l.length() * 10, 250);
        for (int k = 0; k < lines.size(); k++) {
            assertTrue(lines.get(k).length() * 10 <= 250, lines.toString());
        }
        assertEquals("Nobody is waiting for you at the café tonight", String.join(" ", lines));
        assertTrue(LineWrapper.endsWithVowel(lines.get(0)), lines.toString());
    }
}
