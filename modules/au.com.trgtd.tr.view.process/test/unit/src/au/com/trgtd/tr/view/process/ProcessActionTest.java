/*
 * ThinkingRock, a project management tool for Personal Computers.
 * Copyright (C) 2006 Avente Pty Ltd
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package au.com.trgtd.tr.view.process;

import au.com.trgtd.tr.view.notes.NotesEditorPanel;
import java.lang.reflect.Field;
import javax.swing.SwingUtilities;
import static org.junit.Assert.*;
import org.junit.Test;
import tr.model.Data;
import tr.model.DataLookup;
import tr.model.thought.Thought;

public class ProcessActionTest {

    @Test
    public void bothProcessingNotesEditorsStartInEditModeForEachInboxItem() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data original = DataLookup.instance().lookup(Data.class);
            Data data = new Data();
            DataLookup.instance().setData(data);
            try {
                Thought first = new Thought(data.getNextID());
                first.setDescription("First Inbox item");
                first.setNotes("First notes");
                data.getThoughtManager().add(first);
                Thought second = new Thought(data.getNextID());
                second.setDescription("Second Inbox item");
                second.setNotes("Second notes");
                data.getThoughtManager().add(second);
                ProcessPanel panel = new ProcessPanel(node -> {});
                NotesEditorPanel actionable = notes(panel, "notesField");
                NotesEditorPanel notActionable = notes(panel, "notesFieldNA");
                assertTrue(actionable.isEditable());
                assertTrue(notActionable.isEditable());
                assertEquals("First notes", actionable.getText());
                assertEquals("First notes", notActionable.getText());
                actionable.setHTMLMode();
                notActionable.setHTMLMode();
                first.setProcessed(true);
                panel.initModel();
                assertTrue(actionable.isEditable());
                assertTrue(notActionable.isEditable());
                assertEquals("Second notes", actionable.getText());
                assertEquals("Second notes", notActionable.getText());
            } finally {
                DataLookup.instance().setData(original);
            }
        });
    }

    private static NotesEditorPanel notes(ProcessPanel panel, String name) {
        try {
            Field field = ProcessPanel.class.getDeclaredField(name);
            field.setAccessible(true);
            return (NotesEditorPanel) field.get(panel);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    @Test
    public void testAsynchronous() {
        ProcessAction instance = new ProcessAction();
        assertEquals(false, instance.asynchronous());
    }
}
