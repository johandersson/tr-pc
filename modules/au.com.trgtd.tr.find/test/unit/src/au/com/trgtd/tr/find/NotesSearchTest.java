/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.find;

import au.com.trgtd.tr.find.ui.FoundItem;
import au.com.trgtd.tr.find.ui.FoundItems;
import au.com.trgtd.tr.find.ui.FoundNode;
import au.com.trgtd.tr.find.ui.FoundNodeRoot;
import au.com.trgtd.tr.find.ui.FoundOutlineView;
import au.com.trgtd.tr.find.ui.PropertyCreatedDate;
import au.com.trgtd.tr.find.ui.PropertyDoneDate;
import au.com.trgtd.tr.find.ui.PropertyPathIcon;
import au.com.trgtd.tr.find.ui.PropertyPathString;
import au.com.trgtd.tr.find.ui.ViewCookie;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.beans.BeanInfo;
import java.util.EnumSet;
import javax.swing.SwingUtilities;
import org.junit.Test;
import org.netbeans.swing.outline.DefaultOutlineCellRenderer;
import org.netbeans.swing.outline.Outline;
import org.openide.explorer.view.Visualizer;
import org.openide.nodes.Node;
import tr.model.Data;
import tr.model.DataLookup;
import tr.model.action.Action;
import tr.model.action.ActionStateDelegated;
import tr.model.future.Future;
import tr.model.goals.ctrl.GoalsCtrlLookup;
import tr.model.goals.ctrl.LevelsCtrlLookup;
import tr.model.information.Information;
import tr.model.project.Project;
import tr.model.thought.Thought;
import tr.model.topic.Topic;
import static org.junit.Assert.*;

public class NotesSearchTest {
    @Test
    public void notesAreFoundAcrossAllItemTypesAndKeepTheirOwners() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data original = DataLookup.instance().lookup(Data.class);
            try {
                Data data = new Data();
                DataLookup.instance().setData(data);
                String notes = "Read about BRASS [b]LANTERN[/b] in these notes";
                Action single = action(data, "Single action", notes);
                data.getRootActions().add(single);
                Project project = new Project(data);
                project.setDescription("Active project");
                project.setNotes(notes);
                project.add(action(data, "Project action", notes));
                data.getRootProjects().add(project);
                Project futureProject = new Project(data);
                futureProject.setDescription("Future project");
                futureProject.setNotes(notes);
                futureProject.add(action(data, "Future action", notes));
                data.getRootFutures().add(futureProject);
                Thought thought = new Thought(data.getNextID());
                thought.setDescription("Inbox item");
                thought.setNotes(notes);
                data.getThoughtManager().add(thought);
                Information reference = new Information(data.getNextID());
                reference.setDescription("Reference material");
                reference.setNotes(notes);
                data.getInformationManager().add(reference);
                Future someday = new Future(data.getNextID());
                someday.setDescription("Possible idea");
                someday.setNotes(notes);
                data.getFutureManager().add(someday);
                var level = LevelsCtrlLookup.getLevelsCtrl().insertLevel("Search level",
                        false, false, false, false, false, false, false, false, false,
                        "au/com/trgtd/tr/view/goals/resource/Circle.png");
                var goal = GoalsCtrlLookup.getGoalsCtrl().getRootGoal().insert(level.getID(), Topic.getDefault().getID(),
                        "Long-term goal", "", "", "", "", "", "", notes, null, null, null);

                FoundItems found = search("brass lantern", DoneState.ANY);
                assertEquals("Each owning item must appear once, not as a separate note result", 9, found.size());
                assertTrue(found.getItems().stream().allMatch(item -> item.notesMatch));
                EnumSet<FoundItem.Type> types = EnumSet.noneOf(FoundItem.Type.class);
                found.getItems().forEach(item -> types.add(item.type));
                assertEquals(EnumSet.allOf(FoundItem.Type.class), types);
                FoundItem singleHit = found.getItems().stream()
                        .filter(item -> item.action == single).findFirst().orElseThrow();
                assertEquals(FoundItem.Group.SingleActions, singleHit.group);
                assertEquals(2, found.getItems().stream()
                        .filter(item -> item.group == FoundItem.Group.Futures).count());
                assertTrue(found.getItems().stream().anyMatch(item -> item.reference == reference));
                assertTrue(found.getItems().stream().anyMatch(item -> item.goalCtrl == goal));
                FoundNode node = new FoundNode(singleHit);
                assertSame(singleHit, node.getLookup().lookup(FoundItem.class));
                assertSame("Opening must keep the existing owning-item navigation", node,
                        node.getCookie(ViewCookie.class));
            } finally {
                DataLookup.instance().setData(original);
            }
        });
    }

    @Test
    public void titleAndDelegateMatchesAreNotMislabelledAndDoneFiltersStillApply() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data original = DataLookup.instance().lookup(Data.class);
            try {
                Data data = new Data();
                DataLookup.instance().setData(data);
                Action title = action(data, "Needle in title", "needle in notes");
                Action delegated = action(data, "Delegated task", "needle in notes");
                ActionStateDelegated state = new ActionStateDelegated();
                state.setTo("Needle recipient");
                delegated.setState(state);
                Action completed = action(data, "Completed task", "needle in notes");
                data.getRootActions().add(title);
                data.getRootActions().add(delegated);
                data.getRootActions().add(completed);
                completed.setDone(true);
                FoundItems all = search("needle", DoneState.ANY);
                assertEquals(3, all.size());
                assertEquals(1, all.getItems().stream().filter(item -> item.notesMatch).count());
                assertSame(completed, search("needle", DoneState.DONE).getItems().get(0).action);
                assertEquals(2, search("needle", DoneState.NOT_DONE).size());
                assertEquals(0, search("does not occur", DoneState.ANY).size());
            } finally {
                DataLookup.instance().setData(original);
            }
        });
    }

    @Test
    public void notesHitsRenderYellowWithBadgeAndDoNotLeakStylingToOtherRows() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data original = DataLookup.instance().lookup(Data.class);
            try {
                Data data = new Data();
                DataLookup.instance().setData(data);
                FoundItems found = new FoundItems();
                found.reset("NEEDLE");
                FoundItem noteHit = new FoundItem(action(data, "Task <one> & two", "needle"),
                        FoundItem.Group.SingleActions);
                FoundItem titleHit = new FoundItem(action(data, "Needle title", ""),
                        FoundItem.Group.SingleActions);
                found.add(noteHit);
                found.add(titleHit);
                FoundNode node = new FoundNode(noteHit);
                assertTrue(node.getDisplayName().startsWith("[Notes] "));
                assertTrue(node.getHtmlDisplayName().contains("Task &lt;one&gt; &amp; two"));
                assertEquals(16, node.getIcon(BeanInfo.ICON_COLOR_16x16).getWidth(null));
                assertEquals(16, node.getIcon(BeanInfo.ICON_COLOR_16x16).getHeight(null));
                FoundOutlineView view = new FoundOutlineView(new FoundNodeRoot(found), new Node.Property[]{
                    new PropertyDoneDate(null), new PropertyCreatedDate(null),
                    new PropertyPathIcon(null), new PropertyPathString(null)
                });
                Outline outline = innerOutline(view);
                Object noteValue = Visualizer.findVisualizer(node);
                Object titleValue = Visualizer.findVisualizer(new FoundNode(titleHit));
                DefaultOutlineCellRenderer renderer = new DefaultOutlineCellRenderer();
                Component cell = renderer.getTableCellRendererComponent(outline, noteValue, false, false, 0, 0);
                Color yellow = cell.getBackground();
                assertTrue("Notes-only rows must have a pale yellow background",
                        yellow.getRed() > 240 && yellow.getGreen() > 225 && yellow.getBlue() < 210);
                cell.setSize(320, 24);
                var image = new java.awt.image.BufferedImage(320, 24, java.awt.image.BufferedImage.TYPE_INT_RGB);
                var graphics = image.createGraphics();
                try {
                    graphics.setColor(Color.WHITE);
                    graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
                    cell.paint(graphics);
                } finally {
                    graphics.dispose();
                }
                assertEquals("The highlight must actually paint, not just set a colour property",
                        yellow.getRGB(), image.getRGB(300, 12));
                cell = renderer.getTableCellRendererComponent(outline, titleValue, false, false, 0, 0);
                assertNotEquals("Normal rows must not inherit the previous notes highlight", yellow, cell.getBackground());
                cell = renderer.getTableCellRendererComponent(outline, noteValue, true, false, 0, 0);
                assertEquals("Selection colours must remain readable", outline.getSelectionBackground(), cell.getBackground());
                assertEquals(outline.getSelectionForeground(), cell.getForeground());
            } finally {
                DataLookup.instance().setData(original);
            }
        });
    }

    private static Action action(Data data, String description, String notes) {
        Action action = new Action(data);
        action.setDescription(description);
        action.setNotes(notes);
        return action;
    }

    private static FoundItems search(String query, DoneState state) {
        FoundItems found = new FoundItems();
        new FindProcess(found, query, state).run();
        return found;
    }

    private static Outline innerOutline(Component component) {
        if (component instanceof Outline outline && !(component instanceof FoundOutlineView)) {
            return outline;
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                Outline found = innerOutline(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
