/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view.projects;

import java.awt.BorderLayout;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.beans.PropertyVetoException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.tree.TreePath;
import org.junit.Test;
import org.openide.explorer.ExplorerManager;
import org.openide.explorer.view.BeanTreeView;
import org.openide.explorer.view.Visualizer;
import org.openide.nodes.Node;
import tr.model.Data;
import tr.model.action.Action;
import tr.model.project.Project;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeFalse;

public class ProjectTreeSelectionTest {
    @Test
    public void selectingAProjectExpandsItsContentsEvenWhenAlreadySelected() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        class TreePanel extends JPanel implements ExplorerManager.Provider {
            final ExplorerManager manager = new ExplorerManager();
            final BeanTreeView view = new BeanTreeView();

            TreePanel(Node root) {
                super(new BorderLayout());
                manager.setRootContext(root);
                add(view, BorderLayout.CENTER);
                addNotify();
            }

            @Override
            public ExplorerManager getExplorerManager() {
                return manager;
            }
        }
        TreePanel[] panel = new TreePanel[1];
        Node[] target = new Node[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                Data data = new Data();
                Project parent = new Project(data);
                Project project = new Project(data);
                project.add(new Action(data));
                parent.add(project);
                data.getRootProjects().add(parent);
                ProjectNode root = new ProjectNode(data.getRootProjects(), false);
                TreePanel ui = panel[0] = new TreePanel(root);
                target[0] = root.find(project);
                try {
                    ui.manager.setSelectedNodes(new Node[]{target[0]});
                    ui.view.collapseNode(target[0]);
                    assertFalse(ui.view.isExpanded(target[0]));
                    ProjectTreeSelection.revealProject(ui.view, ui.manager, target[0]);
                } catch (PropertyVetoException ex) {
                    throw new AssertionError(ex);
                }
            });
            SwingUtilities.invokeAndWait(() -> {
                TreePanel ui = panel[0];
                assertArrayEquals(new Node[]{target[0]}, ui.manager.getSelectedNodes());
                assertTrue("The selected project's contents must be expanded", ui.view.isExpanded(target[0]));
                assertTrue(ui.view.isExpanded(target[0].getParentNode()));
            });
        } finally {
            if (panel[0] != null) {
                SwingUtilities.invokeAndWait(panel[0]::removeNotify);
            }
        }
    }

    @Test
    public void revisitingSelectedActionCentersItInALongList() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        TreeWindow[] window = new TreeWindow[1];
        CountDownLatch targetFocused = new CountDownLatch(1);
        try {
            SwingUtilities.invokeAndWait(() -> {
                Data data = new Data();
                Action target = null;
                for (int i = 0; i < 400; i++) {
                    Action action = new Action(data);
                    action.setDescription("Action " + i);
                    data.getRootActions().add(action);
                    if (i == 300) {
                        target = action;
                    }
                }
                ProjectNode root = new ProjectNode(data.getRootActions(), false);
                window[0] = new TreeWindow(root);
                window[0].target = root.find(target);
                window[0].select(window[0].target);
            });
            assertTrue("The other control must initially have focus",
                    window[0].anchorFocused.await(5, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> {
                TreeWindow ui = window[0];
                ui.view.getViewport().setViewPosition(new Point(0, 0));
                assertFalse(ui.tree.getVisibleRect().intersects(
                        ui.tree.getPathBounds(ui.tree.getSelectionPath())));
                // The old selection-only navigation does not notify the tree again.
                ui.select(ui.target);
                assertEquals(0, ui.view.getViewport().getViewPosition().y);
                assertTrue(ui.focusAnchor.isFocusOwner());
                ui.tree.addFocusListener(new FocusAdapter() {
                    @Override
                    public void focusGained(FocusEvent event) {
                        targetFocused.countDown();
                    }
                });
                ui.reveal(ui.target);
            });
            assertTrue("Navigation must focus the tree for a clear selection highlight",
                    targetFocused.await(5, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> {
                TreeWindow ui = window[0];
                Rectangle bounds = ui.assertTargetVisible();
                assertTrue(ui.tree.isFocusOwner());
                Rectangle visible = ui.tree.getVisibleRect();
                assertTrue("The target should be near the middle, not against an edge",
                        Math.abs(bounds.getCenterY() - visible.getCenterY()) <= bounds.height);
            });
        } finally {
            dispose(window[0]);
        }
    }

    @Test
    public void expandingNestedTargetHonorsTheLatestNavigationRequest() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        TreeWindow[] window = new TreeWindow[1];
        List<Node> laterSelections = new ArrayList<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                Data data = new Data();
                for (int i = 0; i < 300; i++) {
                    Project project = new Project(data);
                    project.setDescription("Project " + i);
                    data.getRootProjects().add(project);
                }
                Project parent = new Project(data);
                Project nested = new Project(data);
                data.getRootProjects().add(parent);
                parent.add(nested);
                Action target = new Action(data);
                target.setDescription("Nested target action");
                nested.add(target);
                ProjectNode root = new ProjectNode(data.getRootProjects(), false);
                TreeWindow ui = window[0] = new TreeWindow(root);
                ui.target = root.find(target);
                assertFalse(ui.view.isExpanded(ui.target.getParentNode()));
                ui.reveal(root.getChildren().getNodes()[10]);
                ui.reveal(ui.target);
                ui.tree.addTreeSelectionListener(event -> {
                    TreePath path = ui.tree.getSelectionPath();
                    if (path != null) {
                        laterSelections.add(Visualizer.findNode(path.getLastPathComponent()));
                    }
                });
            });
            SwingUtilities.invokeAndWait(() -> {
                TreeWindow ui = window[0];
                ui.assertTargetVisible();
                for (Node ancestor = ui.target.getParentNode(); ancestor != null;
                        ancestor = ancestor.getParentNode()) {
                    assertTrue("Every target ancestor must be expanded", ui.view.isExpanded(ancestor));
                }
                assertTrue("Deferred navigation must never restore a superseded selection",
                        laterSelections.stream().allMatch(node -> node == ui.target));
            });
        } finally {
            dispose(window[0]);
        }
    }

    private static void dispose(TreeWindow window) throws Exception {
        if (window != null) {
            SwingUtilities.invokeAndWait(window.frame::dispose);
        }
    }

    private static final class TreeWindow extends JPanel implements ExplorerManager.Provider {
        private final ExplorerManager manager = new ExplorerManager();
        private final BeanTreeView view = new BeanTreeView();
        private final JFrame frame = new JFrame();
        private final JButton focusAnchor = new JButton("Other control");
        private final CountDownLatch anchorFocused = new CountDownLatch(1);
        private final JTree tree;
        private Node target;

        TreeWindow(Node root) {
            super(new BorderLayout());
            manager.setRootContext(root);
            add(view, BorderLayout.CENTER);
            add(focusAnchor, BorderLayout.SOUTH);
            focusAnchor.addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent event) {
                    anchorFocused.countDown();
                }
            });
            frame.add(this);
            frame.setSize(420, 260);
            frame.setVisible(true);
            view.expandNode(root);
            tree = (JTree) view.getViewport().getView();
            focusAnchor.requestFocusInWindow();
        }

        @Override
        public ExplorerManager getExplorerManager() {
            return manager;
        }

        void select(Node node) {
            try {
                manager.setSelectedNodes(new Node[]{node});
            } catch (PropertyVetoException ex) {
                throw new AssertionError(ex);
            }
        }

        void reveal(Node node) {
            try {
                ProjectTreeSelection.reveal(view, manager, node);
            } catch (PropertyVetoException ex) {
                throw new AssertionError(ex);
            }
        }

        Rectangle assertTargetVisible() {
            assertArrayEquals(new Node[]{target}, manager.getSelectedNodes());
            TreePath selected = tree.getSelectionPath();
            assertNotNull("The tree must visibly select the target", selected);
            assertSame(target, Visualizer.findNode(selected.getLastPathComponent()));
            Rectangle bounds = tree.getPathBounds(selected);
            assertNotNull("The selected row must have been laid out", bounds);
            assertTrue("The selected row must be fully inside the viewport",
                    tree.getVisibleRect().contains(bounds));
            return bounds;
        }
    }
}
