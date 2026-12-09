/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.find;

import au.com.trgtd.tr.view.notes.NotesUtils;
import java.util.function.BooleanSupplier;

/** Linear-time, case-insensitive substring matching without copying note text. */
final class TextMatcher {
    private final int[] pattern;
    private final int[] prefixes;
    private final BooleanSupplier cancelled;

    TextMatcher(String query, BooleanSupplier cancelled) {
        this.cancelled = cancelled;
        pattern = query.codePoints().map(TextMatcher::fold).toArray();
        prefixes = new int[pattern.length];
        for (int i = 1, matched = 0; i < pattern.length; i++) {
            while (matched > 0 && pattern[i] != pattern[matched]) {
                matched = prefixes[matched - 1];
            }
            if (pattern[i] == pattern[matched]) {
                matched++;
            }
            prefixes[i] = matched;
        }
    }

    boolean matches(String text, boolean ignoreFormatting) {
        if (text == null) {
            return false;
        }
        if (pattern.length == 0) {
            return true;
        }
        int matched = 0;
        for (int offset = 0; offset < text.length();) {
            if ((offset & 4095) == 0 && cancelled.getAsBoolean()) {
                return false;
            }
            int markerLength = ignoreFormatting ? NotesUtils.formattingMarkerLength(text, offset) : 0;
            if (markerLength > 0) {
                offset += markerLength;
                continue;
            }
            int character = text.codePointAt(offset);
            offset += Character.charCount(character);
            character = fold(character);
            while (matched > 0 && character != pattern[matched]) {
                matched = prefixes[matched - 1];
            }
            if (character == pattern[matched]) {
                matched++;
                if (matched == pattern.length) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int fold(int character) {
        if (character < 128) {
            return character >= 'A' && character <= 'Z' ? character + ('a' - 'A') : character;
        }
        return Character.toLowerCase(Character.toUpperCase(character));
    }
}
