/*
 * Copyright (C) 2026 Johan Andersson
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.datastore.xstream;

import java.awt.EventQueue;
import java.awt.event.ActionListener;
import java.io.IOException;
import javax.swing.Icon;
import javax.swing.JComponent;
import org.junit.Test;
import org.openide.awt.Notification;
import org.openide.awt.NotificationDisplayer;
import static org.junit.Assert.*;

public class SaveFailureNotifierTest {

    @Test
    public void failuresShowOnEdtWithoutStackingAndSuccessClearsWarning() throws Exception {
        RecordingDisplayer displayer = (RecordingDisplayer) NotificationDisplayer.getDefault();
        SaveFailureNotifier.saved();
        flushEdt();
        displayer.shown = 0;
        displayer.cleared = 0;
        try {
            SaveFailureNotifier.failed(XStreamDataStore.instance(), new IOException("Disk full"));
            flushEdt();
            assertEquals(1, displayer.shown);
            assertTrue(displayer.details.contains("Disk full"));
            assertTrue(displayer.details.contains("File > Save"));
            assertEquals(NotificationDisplayer.Priority.HIGH, displayer.priority);

            SaveFailureNotifier.failed(XStreamDataStore.instance(), new IOException("Still full"));
            flushEdt();
            assertEquals(2, displayer.shown);
            assertEquals("Replace, rather than accumulate, warnings", 1, displayer.cleared);
            assertTrue(displayer.details.contains("Still full"));

            SaveFailureNotifier.saved();
            flushEdt();
            assertEquals(2, displayer.cleared);
        } finally {
            SaveFailureNotifier.saved();
            flushEdt();
        }
    }

    private static void flushEdt() throws Exception {
        EventQueue.invokeAndWait(() -> {});
    }

    public static final class RecordingDisplayer extends NotificationDisplayer {
        private int shown;
        private int cleared;
        private String details;
        private Priority priority;

        @Override
        public Notification notify(String title, Icon icon, String details,
                ActionListener listener, Priority priority) {
            assertTrue(EventQueue.isDispatchThread());
            assertNotNull(icon);
            shown++;
            this.details = details;
            this.priority = priority;
            return new Notification() {
                @Override
                public void clear() {
                    assertTrue(EventQueue.isDispatchThread());
                    cleared++;
                }
            };
        }

        @Override
        public Notification notify(String title, Icon icon, JComponent balloonDetails,
                JComponent popupDetails, Priority priority) {
            throw new AssertionError("Unexpected component notification");
        }
    }
}
