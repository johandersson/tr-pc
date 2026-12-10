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
package au.com.trgtd.tr.view.goals;

import static org.junit.Assert.*;
import au.com.trgtd.tr.view.notes.NotesEditorPanel;
import java.awt.Component;
import java.awt.Container;
import java.util.Date;
import javax.swing.JEditorPane;
import javax.swing.SwingUtilities;
import org.junit.Test;
import tr.model.Data;
import tr.model.DataLookup;
import tr.model.goals.ctrl.GoalCtrl;
import tr.model.goals.ctrl.impl.GoalCtrlImpl;
import tr.model.goals.dao.GoalsDAOLookup;
import tr.model.goals.data.Goal;

public class GoalNotesEditingTest {
    @Test
    public void inlineGoalNotesPersistToTheDataStore() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data original = DataLookup.instance().lookup(Data.class);
            ProjectGoalPanel panel = null;
            try {
                Data data = new Data();
                Goal stored = new Goal(data.getNextID(), null, null, "Goal", "", "", "", "",
                        "", "", "Original", new Date(), null, null, null);
                data.getGoals().add(stored);
                DataLookup.instance().setData(data);
                GoalCtrl goal = new GoalCtrlImpl(GoalsDAOLookup.getGoalsDAO().getGoal(stored.getID()));
                panel = new ProjectGoalPanel();
                panel.initModel(goal);
                NotesEditorPanel notes = find(panel, NotesEditorPanel.class);
                assertNotNull(notes);
                assertFalse(notes.isEditable());
                notes.setTextMode();
                JEditorPane input = find(notes, JEditorPane.class);
                data.setChanged(false);
                input.setText("Edited goal notes");
                assertEquals("Edited goal notes", stored.getNotes());
                assertEquals("Edited goal notes", GoalsDAOLookup.getGoalsDAO().getGoal(stored.getID()).notes);
                assertTrue(data.hasChanged());
                assertTrue(notes.isEditable());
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
