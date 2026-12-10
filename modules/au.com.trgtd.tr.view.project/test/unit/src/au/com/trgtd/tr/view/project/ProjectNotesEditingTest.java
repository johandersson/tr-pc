/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view.project;

import au.com.trgtd.tr.view.notes.NotesEditorPanel;
import java.awt.Component;
import java.awt.Container;
import javax.swing.JEditorPane;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.*;
import tr.model.Data;
import tr.model.DataLookup;
import tr.model.project.Project;

public class ProjectNotesEditingTest {
    @Test
    public void notesAreEditableInlineAndPersistWhenSwitchingProjects() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data original = DataLookup.instance().lookup(Data.class);
            ProjectPanel panel = null;
            try {
                Data data = new Data();
                DataLookup.instance().setData(data);
                Project first = new Project(data);
                Project second = new Project(data);
                first.setNotes("First");
                second.setNotes("Second");
                panel = new ProjectPanel();
                panel.initModel(first);
                NotesEditorPanel notes = find(panel, NotesEditorPanel.class);
                assertNotNull(notes);
                assertFalse(notes.isEditable());
                notes.setTextMode();
                find(notes, JEditorPane.class).setText("Edited");
                assertEquals("Edited", first.getNotes());
                panel.initModel(second);
                assertFalse(notes.isEditable());
                assertEquals("Second", notes.getText());
                assertEquals("Edited", first.getNotes());
            } finally {
                if (panel != null) {
                    panel.initModel(null);
                }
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
