/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view.reference.linker;

import au.com.trgtd.tr.view.notes.NotesEditorPanel;
import java.awt.Component;
import java.awt.Container;
import javax.swing.JEditorPane;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.*;
import tr.model.Data;
import tr.model.information.Information;

public class RefViewerNotesTest {
    @Test
    public void linkedReferenceNotesAreEditableInline() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data data = new Data();
            Information ref = new Information(data.getNextID());
            ref.setNotes("Original");
            RefViewerPanel panel = new RefViewerPanel();
            panel.reset(ref);
            NotesEditorPanel notes = find(panel, NotesEditorPanel.class);
            assertNotNull(notes);
            assertFalse(notes.isEditable());
            notes.setTextMode();
            find(notes, JEditorPane.class).setText("Edited");
            assertEquals("Edited", ref.getNotes());
            panel.reset(null);
            assertFalse(notes.isEnabled());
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
