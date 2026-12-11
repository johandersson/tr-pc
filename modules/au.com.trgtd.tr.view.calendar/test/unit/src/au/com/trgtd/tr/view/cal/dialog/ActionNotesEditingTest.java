/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view.cal.dialog;

import au.com.trgtd.tr.view.actn.ActionPanel;
import au.com.trgtd.tr.view.notes.NotesEditorPanel;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.JEditorPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import org.junit.Test;
import tr.model.Data;
import tr.model.DataLookup;
import tr.model.action.Action;
import static org.junit.Assert.*;

public class ActionNotesEditingTest {

    @Test
    public void mainEditorSavesTypingImmediatelyAndDoesNotMixActions() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data original = DataLookup.instance().lookup(Data.class);
            ActionPanel panel = null;
            try {
                Data data = new Data();
                Action first = new Action(data);
                first.setNotes("[https://example.com/read|Guide]\n[file:/tmp/review.pdf]");
                Action second = new Action(data);
                second.setNotes("Second action notes");
                data.getRootActions().add(first);
                data.getRootActions().add(second);
                DataLookup.instance().setData(data);
                panel = new ActionPanel();
                panel.initModel(first);
                NotesEditorPanel notes = find(panel, NotesEditorPanel.class);
                assertFalse(notes.isEditable());
                notes.setTextMode();
                JEditorPane input = find(notes, JEditorPane.class);
                assertTrue(input.isEditable());
                assertEquals(first.getNotes(), input.getText());
                data.setChanged(false);
                String edited = first.getNotes() + "\nLast edit before switching actions";
                input.setText(edited);
                assertEquals("Typing must save without waiting for focus loss", edited, first.getNotes());
                assertTrue(data.hasChanged());
                notes.setHTMLMode();
                assertFalse(find(notes, JEditorPane.class).isEditable());
                assertEquals(edited, notes.getText());
                notes.setTextMode();
                assertTrue(find(notes, JEditorPane.class).isEditable());
                panel.initModel(second);
                assertFalse(notes.isEditable());
                notes.setTextMode();
                assertEquals(edited, first.getNotes());
                assertEquals("Second action notes", notes.getText());
                input.setText("Edited second action");
                assertEquals("Edited second action", second.getNotes());
                assertEquals(edited, first.getNotes());
                panel.initModel(null);
                assertEquals("", notes.getText());
                assertFalse(input.isEnabled());
            } finally {
                if (panel != null) {
                    panel.initModel(null);
                }
                DataLookup.instance().setData(original);
            }
        });
        SwingUtilities.invokeAndWait(() -> {});
    }

    @Test
    public void externalNotesChangesRefreshTheCurrentItemWithoutRestoringThePreviousOne() throws Exception {
        NotesEditorPanel[] editor = new NotesEditorPanel[1];
        Action[] current = new Action[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                Data data = new Data();
                Action previous = new Action(data);
                previous.setNotes("Previous notes");
                current[0] = new Action(data);
                current[0].setNotes("Current notes");
                editor[0] = new NotesEditorPanel();
                editor[0].setNotable(previous);
                previous.setNotes("Queued update for previous action");
                editor[0].setNotable(current[0]);
                current[0].setNotes("Notes updated by the full editor");
            });
            SwingUtilities.invokeAndWait(() -> {
                assertEquals("Notes updated by the full editor", editor[0].getText());
                editor[0].setTextMode();
                JEditorPane input = find(editor[0], JEditorPane.class);
                input.setCaretPosition(input.getDocument().getLength());
                input.replaceSelection(" local edit");
                editor[0].setHTMLMode();
                current[0].setNotes("[https://example.com/updated|Updated guide]");
            });
            SwingUtilities.invokeAndWait(() -> {
                assertFalse(editor[0].isEditable());
                assertEquals(current[0].getNotes(), editor[0].getText());
                assertTrue(documentText(find(editor[0], JEditorPane.class)).contains("Updated guide"));
                editor[0].setTextMode();
                performShortcut(find(editor[0], JEditorPane.class), KeyEvent.VK_Z);
                assertEquals("[https://example.com/updated|Updated guide]", current[0].getNotes());
            });
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                if (editor[0] != null) {
                    editor[0].setNotable(null);
                }
            });
        }
    }

    @Test
    public void undoAndRedoUpdateTheBoundActionAndDoNotCrossItems() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data data = new Data();
            Action first = new Action(data);
            Action second = new Action(data);
            first.setNotes("First");
            second.setNotes("Second");
            NotesEditorPanel notes = new NotesEditorPanel();
            notes.setNotable(first);
            notes.setTextMode();
            JEditorPane input = find(notes, JEditorPane.class);
            input.setCaretPosition(input.getDocument().getLength());
            input.replaceSelection(" change");
            performShortcut(input, KeyEvent.VK_Z);
            assertEquals("First", first.getNotes());
            performShortcut(input, KeyEvent.VK_Y);
            assertEquals("First change", first.getNotes());
            notes.setNotable(second);
            notes.setTextMode();
            performShortcut(input, KeyEvent.VK_Z);
            assertEquals("Second", second.getNotes());
            assertEquals("First change", first.getNotes());
            notes.setNotable(null);
        });
    }

    private static void performShortcut(JEditorPane input, int key) {
        Object action = input.getInputMap().get(KeyStroke.getKeyStroke(key, InputEvent.CTRL_DOWN_MASK));
        assertNotNull(action);
        input.getActionMap().get(action).actionPerformed(
                new ActionEvent(input, ActionEvent.ACTION_PERFORMED, action.toString()));
    }

    private static String documentText(JEditorPane editor) {
        try {
            return editor.getDocument().getText(0, editor.getDocument().getLength());
        } catch (BadLocationException ex) {
            throw new AssertionError(ex);
        }
    }

    @Test
    public void calendarEditorKeepsDraftNotesUntilCommit() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data original = DataLookup.instance().lookup(Data.class);
            try {
                Data data = new Data();
                Action action = new Action(data);
                action.setNotes("Original notes");
                data.getRootActions().add(action);
                DataLookup.instance().setData(data);
                data.setChanged(false);
                ActionCtlr cancelled = new ActionCtlr(action);
                NotesEditorPanel cancelledEditor = find(new ActionEditPanel(cancelled), NotesEditorPanel.class);
                cancelledEditor.setTextMode();
                find(cancelledEditor, JEditorPane.class).setText("Cancelled draft");
                assertEquals("Cancelled draft", cancelled.getNotes());
                assertEquals("Original notes", action.getNotes());
                assertFalse("Draft typing must not dirty the saved action", data.hasChanged());
                cancelledEditor.setNotable(null);
                assertEquals("Original notes", action.getNotes());

                ActionCtlr accepted = new ActionCtlr(action);
                NotesEditorPanel acceptedEditor = find(new ActionEditPanel(accepted), NotesEditorPanel.class);
                acceptedEditor.setTextMode();
                find(acceptedEditor, JEditorPane.class).setText("Accepted inline notes");
                accepted.commit();
                assertEquals("Accepted inline notes", action.getNotes());
                assertTrue(data.hasChanged());
                acceptedEditor.setNotable(null);
            } finally {
                DataLookup.instance().setData(original);
            }
        });
    }

    private static <T extends Component> T find(Component component, Class<T> type) {
        T found = findOrNull(component, type);
        assertNotNull("Missing component: " + type.getSimpleName(), found);
        return found;
    }

    private static <T extends Component> T findOrNull(Component component, Class<T> type) {
        if (type.isInstance(component)) {
            return type.cast(component);
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                T found = findOrNull(child, type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
