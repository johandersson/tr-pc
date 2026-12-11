/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view;

import java.awt.event.ActionEvent;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.AbstractAction;
import javax.swing.SwingUtilities;
import org.junit.Test;
import org.openide.explorer.ExplorerManager;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.Children;
import org.openide.nodes.Node;
import org.openide.util.lookup.Lookups;
import tr.model.Data;
import tr.model.action.Action;
import tr.model.project.Project;
import static org.junit.Assert.*;

public class ActionDeleteConfirmationTest {
    @Test
    public void descriptionIncludesIdentificationAndDeletionImpact() {
        Data data = new Data();
        Project project = new Project(data);
        project.setDescription("Home project");
        Action action = new Action(data);
        action.setDescription("Review the plan <draft>");
        action.setNotes("Important notes");
        action.setDueDate(Date.from(LocalDate.of(2026, 12, 12)
                .atStartOfDay(ZoneId.systemDefault()).toInstant()));
        project.add(action);
        String text = ActionDeleteConfirmation.describe(List.of(action));
        assertTrue(text.contains("Review the plan <draft>"));
        assertTrue(text.contains("Home project"));
        assertTrue(text.contains(action.getContext().getName()));
        assertTrue(text.contains("Do ASAP"));
        assertTrue(text.contains("2026"));
        assertTrue(text.contains("Contains notes"));
        assertFalse(text.contains("Important notes"));
    }

    @Test
    public void reviewDeletionHonorsConfirmationForEverySelectedAction() {
        Data data = new Data();
        Action first = new Action(data);
        Action second = new Action(data);
        AtomicInteger deleted = new AtomicInteger();
        Node[] nodes = {reviewNode(first, deleted), reviewNode(second, deleted)};
        DeleteAction delete = new DeleteAction();
        delete.performAction(nodes, actions -> {
            assertEquals(List.of(first, second), actions);
            return false;
        });
        assertEquals(0, deleted.get());
        delete.performAction(nodes, actions -> true);
        assertEquals(2, deleted.get());
    }

    private static Node reviewNode(Action action, AtomicInteger deleted) {
        class ReviewNode extends AbstractNode implements DeleteCookie {
            ReviewNode() {
                super(Children.LEAF, Lookups.singleton(action));
            }

            @Override
            public boolean canDelete() {
                return true;
            }

            @Override
            public void delete() {
                deleted.incrementAndGet();
            }

            @Override
            public <T extends Node.Cookie> T getCookie(Class<T> type) {
                return type == DeleteCookie.class ? type.cast(this) : super.getCookie(type);
            }
        }
        return new ReviewNode();
    }

    @Test
    public void explorerDeletesOnlyAfterConfirmation() throws Exception {
        AtomicInteger deleted = new AtomicInteger();
        SwingUtilities.invokeAndWait(() -> {
            Data data = new Data();
            Action action = new Action(data);
            Node node = new AbstractNode(Children.LEAF, Lookups.singleton(action)) {
                @Override
                public boolean canDestroy() {
                    return true;
                }

                @Override
                public void destroy() {
                    deleted.incrementAndGet();
                }
            };
            Children.Array children = new Children.Array();
            children.add(new Node[]{node});
            ExplorerManager manager = new ExplorerManager();
            manager.setRootContext(new AbstractNode(children));
            try {
                manager.setSelectedNodes(new Node[]{node});
            } catch (java.beans.PropertyVetoException ex) {
                throw new AssertionError(ex);
            }
            ActionEvent event = new ActionEvent(manager, ActionEvent.ACTION_PERFORMED, "delete");
            javax.swing.Action cancel = ActionDeleteConfirmation.explorerAction(manager, actions -> false);
            assertTrue(cancel.isEnabled());
            cancel.actionPerformed(event);
            assertEquals(0, deleted.get());
            ActionDeleteConfirmation.explorerAction(manager, actions -> true).actionPerformed(event);
        });
        SwingUtilities.invokeAndWait(() -> assertEquals(1, deleted.get()));
    }

    @Test
    public void explorerOnlyDeletesConfirmedActionsAndRetainsOtherDeletionBehavior() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data data = new Data();
            Action first = new Action(data);
            Action second = new Action(data);
            Node firstNode = new AbstractNode(Children.LEAF, Lookups.singleton(first));
            Node secondNode = new AbstractNode(Children.LEAF, Lookups.singleton(second));
            Node other = new AbstractNode(Children.LEAF);
            Children.Array children = new Children.Array();
            children.add(new Node[]{firstNode, secondNode, other});
            ExplorerManager manager = new ExplorerManager();
            manager.setRootContext(new AbstractNode(children));
            AtomicInteger regularCount = new AtomicInteger();
            AtomicInteger confirmedCount = new AtomicInteger();
            javax.swing.Action regular = counter(regularCount);
            javax.swing.Action confirmed = counter(confirmedCount);
            ActionEvent event = new ActionEvent(manager, ActionEvent.ACTION_PERFORMED, "delete");
            try {
                manager.setSelectedNodes(new Node[]{firstNode, secondNode});
                javax.swing.Action cancel = ActionDeleteConfirmation.explorerAction(manager, regular, confirmed, actions -> {
                    assertEquals(List.of(first, second), actions);
                    return false;
                });
                cancel.actionPerformed(event);
                assertEquals(0, confirmedCount.get());
                javax.swing.Action accept = ActionDeleteConfirmation.explorerAction(manager, regular, confirmed, actions -> true);
                accept.actionPerformed(event);
                assertEquals(1, confirmedCount.get());
                manager.setSelectedNodes(new Node[]{firstNode, other});
                cancel.actionPerformed(event);
                assertEquals(1, regularCount.get());
                assertEquals(1, confirmedCount.get());
                regular.setEnabled(false);
                assertFalse(cancel.isEnabled());
                regular.setEnabled(true);
                assertTrue(cancel.isEnabled());
            } catch (java.beans.PropertyVetoException ex) {
                throw new AssertionError(ex);
            }
        });
    }

    private static javax.swing.Action counter(AtomicInteger count) {
        return new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                count.incrementAndGet();
            }
        };
    }
}
