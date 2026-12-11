/*
 * Copyright (C) 2026 Johan Andersson
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view.collect.dialog;

import au.com.trgtd.tr.view.notes.NotesEditorPanel;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.concurrent.FutureTask;
import java.util.function.Consumer;
import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import org.junit.Test;
import tr.model.Data;
import tr.model.DataLookup;
import tr.model.thought.Thought;
import tr.model.topic.Topic;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeFalse;

public class ThoughtDialogTest {

    @Test
    public void notesStartInEditModeWhenCreatingAndLoadingInboxItems() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ThoughtDialogPanel panel = new ThoughtDialogPanel();
            NotesEditorPanel notes = notes(panel);
            assertTrue(notes.isEditable());
            panel.setNotes("First notes");
            assertTrue(notes.isEditable());
            assertEquals("First notes", notes.getText());
            notes.setHTMLMode();
            panel.setNotes("Next notes");
            assertTrue(notes.isEditable());
            assertEquals("Next notes", notes.getText());
            panel.setNotes("");
            assertTrue(notes.isEditable());
        });
    }

    private static NotesEditorPanel notes(Container container) {
        for (Component component : container.getComponents()) {
            if (component instanceof NotesEditorPanel notes) {
                return notes;
            }
        }
        throw new AssertionError("Missing notes editor");
    }

    @Test
    public void saveAndCloseAddsOneThoughtWithTopicAndNotes() throws Exception {
        Data data = new Data();
        Topic topic = new Topic(data.getNextID());
        topic.setName("Inbox");
        data.getTopicManager().add(topic);
        withDialog(data, null, dialog -> {
            assertEquals("Save and Close (Ctrl+Enter)", button(dialog).getText());
            panel(dialog).setDescr("Captured thought\r\n\r\n Second @Home -today\nThird thought\n ");
            panel(dialog).setTopic(topic);
            panel(dialog).setNotes("Shared notes");
            saveAndClose(dialog);
            assertEquals(1, data.getThoughtManager().size());
            assertFalse(data.getThoughtManager().get(0).getDescription().contains("\n"));
            assertTrue(data.getThoughtManager().get(0).getDescription().contains("Second @Home -today"));
            for (Thought thought : data.getThoughtManager().list()) {
                assertSame(topic, thought.getTopic());
                assertEquals("Shared notes", thought.getNotes());
                assertFalse(thought.isProcessed());
            }
            assertEquals(0, data.getRootActions().size());
            assertFalse(dialog.isShowing());
        });
    }

    @Test
    public void addKeepsDialogOpenForAnotherItemAndBlankInputAddsNothing() throws Exception {
        Data data = new Data();
        withDialog(data, null, dialog -> {
            panel(dialog).setDescr("First thought");
            shortcut(dialog, KeyEvent.VK_S);
            assertEquals(1, data.getThoughtManager().size());
            assertTrue(dialog.isShowing());
            assertEquals("", panel(dialog).getDescr());
            assertEquals("", panel(dialog).getNotes());

            panel(dialog).setDescr("   ");
            saveAndClose(dialog);
            assertEquals(1, data.getThoughtManager().size());
            assertTrue(dialog.isShowing());
            assertEquals("   ", panel(dialog).getDescr());

            panel(dialog).setDescr("Third thought");
            saveAndClose(dialog);
            assertEquals(2, data.getThoughtManager().size());
            assertFalse(dialog.isShowing());
        });
    }

    @Test
    public void modifyingThoughtDoesNotSplitItAndInvalidEditDoesNotChangeOriginal() throws Exception {
        Data data = new Data();
        Thought thought = new Thought(data.getNextID());
        thought.setDescription("Original");
        data.getThoughtManager().add(thought);
        withDialog(data, thought, dialog -> {
            panel(dialog).setDescr("   ");
            shortcut(dialog, KeyEvent.VK_S);
            assertEquals("Original", thought.getDescription());
            assertTrue(dialog.isShowing());

            panel(dialog).setDescr("Edited, still one thought");
            shortcut(dialog, KeyEvent.VK_S);
            assertEquals(1, data.getThoughtManager().size());
            assertEquals("Edited, still one thought", thought.getDescription());
            assertFalse(dialog.isShowing());
        });
    }

    private static void withDialog(Data data, Thought edited, Consumer<ThoughtDialog> assertions) throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        SwingUtilities.invokeAndWait(() -> {
            Data original = DataLookup.instance().lookup(Data.class);
            DataLookup.instance().setData(data);
            ThoughtDialog dialog = new ThoughtDialog(data);
            try {
                FutureTask<Void> checks = new FutureTask<>(() -> {
                    try {
                        assertions.accept(dialog);
                    } finally {
                        dialog.dispose();
                    }
                    return null;
                });
                SwingUtilities.invokeLater(checks);
                if (edited == null) {
                    dialog.showCreateDialog();
                } else {
                    dialog.showModifyDialog(edited);
                }
                await(checks);
            } finally {
                dialog.dispose();
                DataLookup.instance().setData(original);
            }
        });
    }

    private static ThoughtDialogPanel panel(ThoughtDialog dialog) {
        for (Component component : dialog.getContentPane().getComponents()) {
            if (component instanceof ThoughtDialogPanel panel) {
                return panel;
            }
        }
        throw new AssertionError("Missing dialog panel");
    }

    private static JButton button(ThoughtDialog dialog) {
        for (Component component : dialog.getContentPane().getComponents()) {
            if (component instanceof JPanel panel) {
                for (Component child : panel.getComponents()) {
                    if (child instanceof JButton button && button.getText().startsWith("Save and Close")) {
                        return button;
                    }
                }
            }
        }
        throw new AssertionError("Missing Save and Close button");
    }

    private static void saveAndClose(ThoughtDialog dialog) {
        shortcut(dialog, KeyEvent.VK_ENTER);
    }

    private static void shortcut(ThoughtDialog dialog, int keyCode) {
        var root = dialog.getRootPane();
        KeyStroke stroke = KeyStroke.getKeyStroke(keyCode, InputEvent.CTRL_DOWN_MASK);
        Object key = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(stroke);
        assertNotNull("Ctrl+Enter must save and close throughout the dialog", key);
        Action action = root.getActionMap().get(key);
        assertNotNull(action);
        action.actionPerformed(new ActionEvent(root, ActionEvent.ACTION_PERFORMED, "save-and-close"));
    }

    private static void await(FutureTask<Void> checks) {
        try {
            checks.get();
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }
}
