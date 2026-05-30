package com.mhatxotic.diggers.render;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for BlitHelper.toMarkup() — the \rc/\rr → libGDX markup converter.
 * Pure logic, no LibGDX runtime needed.
 */
class BlitHelperMarkupTest {

    @Test
    void noColorCodes_returnsUnchanged() {
        assertEquals("HELLO WORLD", BlitHelper.toMarkup("HELLO WORLD"));
    }

    @Test
    void emptyString_returnsEmpty() {
        assertEquals("", BlitHelper.toMarkup(""));
    }

    @Test
    void singleColorCode_convertsAARRGGBBtoRRGGBBAA() {
        // \rcffffff00 (AARRGGBB) = A=ff, R=ff, G=ff, B=00 (yellow)
        // → [#ffff00ff] (RRGGBBAA: RR=ff GG=ff BB=00 AA=ff)
        String input  = "PRESS \rcffffff00Q\rr";
        String result = BlitHelper.toMarkup(input);
        assertEquals("PRESS [#ffff00ff]Q[]", result);
    }

    @Test
    void greenColor_convertsCorrectly() {
        // \rcff7fff7f (AARRGGBB) = A=ff, R=7f, G=ff, B=7f (lime green)
        // → [#7fff7fff] (RRGGBBAA with libGDX's hex-marker '#' prefix)
        String input  = "\rcff7fff7f100\rr";
        String result = BlitHelper.toMarkup(input);
        assertEquals("[#7fff7fff]100[]", result);
    }

    @Test
    void redColor_convertsCorrectly() {
        // \rcffff7f7f (AARRGGBB) = A=ff, R=ff, G=7f, B=7f (light red)
        // → [#ff7f7fff] (RRGGBBAA with '#')
        String input  = "\rcffff7f7f-5\rr";
        String result = BlitHelper.toMarkup(input);
        assertEquals("[#ff7f7fff]-5[]", result);
    }

    @Test
    void resetWithoutColor_convertsToEmpty() {
        String result = BlitHelper.toMarkup("hello\rr");
        assertEquals("hello[]", result);
    }

    @Test
    void multipleColorSegments() {
        // Two consecutive color-coded segments
        String input  = "\rcffffff00A\rr and \rcffffff00B\rr";
        String result = BlitHelper.toMarkup(input);
        assertEquals("[#ffff00ff]A[] and [#ffff00ff]B[]", result);
    }

    @Test
    void textAfterResetIsPlain() {
        String input  = "\rcffffff00KEY\rr normal text";
        String result = BlitHelper.toMarkup(input);
        assertTrue(result.endsWith("normal text"));
        assertTrue(result.startsWith("[#ffff00ff]KEY[]"),
            "expected hex markup with '#' prefix, got: " + result);
    }

    @Test
    void bareCarriageReturnPassesThrough() {
        // \r not followed by 'c' or 'r' is left as-is
        String input  = "line1\nline2";
        String result = BlitHelper.toMarkup(input);
        assertEquals("line1\nline2", result);
    }
}
