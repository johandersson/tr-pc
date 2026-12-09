/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.find;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public class TextMatcherTest {
    @Test
    public void matchesVisibleNoteTextAndUnicodeWithoutChangingOrdinaryFields() {
        TextMatcher matcher = new TextMatcher("brass lantern", () -> false);
        assertTrue(matcher.matches("Read BRASS [b][i]LANTERN[/i][/b] here", true));
        assertFalse(matcher.matches("Read BRASS [b]LANTERN[/b] here", false));
        assertFalse(matcher.matches("Read BRASS [x]LANTERN[/x] here", true));
        assertTrue(new TextMatcher("åäö \uD801\uDC28", () -> false)
                .matches("ÅÄÖ [u]\uD801\uDC00[/u]", true));
        assertTrue(new TextMatcher("ababac", () -> false).matches("zzababababac", false));
    }

    @Test(timeout = 5000)
    public void repetitiveLongNotesDoNotTriggerQuadraticMatching() {
        TextMatcher matcher = new TextMatcher("a".repeat(500) + "b", () -> false);
        String text = "a".repeat(1_000_000);
        assertFalse(matcher.matches(text, true));
        assertTrue(matcher.matches(text + "b", true));
    }

    @Test
    public void cancellationIsCheckedInsideAnIndividualLongNote() {
        AtomicInteger checks = new AtomicInteger();
        TextMatcher matcher = new TextMatcher("not present", () -> checks.incrementAndGet() >= 3);
        assertFalse(matcher.matches("x".repeat(1_000_000), true));
        assertEquals("Cancellation must be observed before scanning the entire note", 3, checks.get());
    }
}
