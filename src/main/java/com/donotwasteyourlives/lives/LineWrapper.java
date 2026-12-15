package com.donotwasteyourlives.lives;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
  * Breaks a phrase into lines. The author's rule: if it goes over {@link #MAX_LINE} characters, the line is broken, and the broken
  * line never ends in a consonant (the last LETTER before the break must be a vowel; trailing punctuation is ignored
  * in that count). Pure logic (nothing from Minecraft) so it can be tested in isolation.
 */
public final class LineWrapper {
    public static final int MAX_LINE = 37;

    private static final String VOWELS = "aeiouáàâãäéèêëíìîïóòôõöúùûü";

    private LineWrapper() {}

    public static List<String> wrap(String text) {
        return wrap(text, MAX_LINE, String::length, Integer.MAX_VALUE);
    }

    /**
      * A line "fits" if it has at most {@code limit} characters AND a width (measured by {@code width}, in pixels
      * on the real screen) of at most {@code maxWidth}. Looks for the LAST space whose preceding text fits and ends in a
      * vowel. If none qualifies, it uses the last space that fits, even if it is a consonant, so the phrase is never
      * cut off; and, with no space at all, it cuts where it still fits.
     */
    public static List<String> wrap(String text, int limit, ToIntFunction<String> width, int maxWidth) {
        List<String> lines = new ArrayList<>();
        String rest = text.strip();
        while (!fits(rest, limit, width, maxWidth) && rest.length() > 1) {
            int vowelBreak = -1;
            int anyBreak = -1;
            for (int i = 1; i < rest.length(); i++) {
                String head = rest.substring(0, i);
                if (!fits(head, limit, width, maxWidth)) {
                    break;
                }
                if (rest.charAt(i) == ' ') {
                    anyBreak = i;
                    if (endsWithVowel(head)) {
                        vowelBreak = i;
                    }
                }
            }
            int cut = vowelBreak > 0 ? vowelBreak : anyBreak > 0 ? anyBreak : hardCut(rest, limit, width, maxWidth);
            lines.add(rest.substring(0, cut).stripTrailing());
            rest = rest.substring(cut).stripLeading();
        }
        lines.add(rest);
        return lines;
    }

    private static boolean fits(String line, int limit, ToIntFunction<String> width, int maxWidth) {
        return line.length() <= limit && width.applyAsInt(line) <= maxWidth;
    }

    private static int hardCut(String rest, int limit, ToIntFunction<String> width, int maxWidth) {
        int cut = 1;
        while (cut + 1 < rest.length() && fits(rest.substring(0, cut + 1), limit, width, maxWidth)) {
            cut++;
        }
        return cut;
    }

    /** Is the last letter (ignoring punctuation at the end) a vowel? */
    public static boolean endsWithVowel(String line) {
        for (int i = line.length() - 1; i >= 0; i--) {
            char c = line.charAt(i);
            if (Character.isLetter(c)) {
                return VOWELS.indexOf(Character.toLowerCase(c)) >= 0;
            }
        }
        return false;
    }
}
