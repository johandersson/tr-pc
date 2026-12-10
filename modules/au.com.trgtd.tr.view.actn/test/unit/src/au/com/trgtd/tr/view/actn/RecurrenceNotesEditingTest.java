/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view.actn;

import au.com.trgtd.tr.view.actn.recurrence.modify.RecurrenceActionPanel;
import au.com.trgtd.tr.view.notes.NotesEditorPanel;
import java.awt.Component;
import java.awt.Container;
import javax.swing.JEditorPane;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.*;
import tr.model.Data;
import tr.model.DataLookup;
import tr.model.action.Recurrence;

public class RecurrenceNotesEditingTest {
    @Test
    public void recurrenceDraftNotesAreEditableInline() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data original = DataLookup.instance().lookup(Data.class);
            try {
                Data data = new Data();
                DataLookup.instance().setData(data);
                Recurrence draft = new Recurrence(data.getNextID());
                draft.setNotes("Original");
                RecurrenceActionPanel panel = new RecurrenceActionPanel();
                panel.setRecurrence(draft);
                NotesEditorPanel notes = find(panel, NotesEditorPanel.class);
                assertNotNull(notes);
                assertFalse(notes.isEditable());
                notes.setTextMode();
                find(notes, JEditorPane.class).setText("Edited");
                assertEquals("Edited", draft.getNotes());
            } finally {
                DataLookup.instance().setData(original);
            }
        });
    }

    private static <T extends Component> T find(Component component, Class<T> type) {
        if (type.isInstance(component)) {
            return type.cast(component);
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                T found = find(child, type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
