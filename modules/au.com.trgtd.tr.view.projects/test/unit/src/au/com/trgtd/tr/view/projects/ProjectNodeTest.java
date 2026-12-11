/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view.projects;

import java.awt.BorderLayout;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JPanel;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.tree.TreePath;
import org.junit.Test;
import org.openide.explorer.ExplorerManager;
import org.openide.explorer.view.BeanTreeView;
import org.openide.explorer.view.Visualizer;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.Children;
import org.openide.nodes.Node;
import tr.model.Data;
import tr.model.action.Action;
import tr.model.project.Project;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeFalse;

public class ProjectNodeTest {
    @Test
    public void singleClickExpandsProjectAndDoubleClickStillEditsIt() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        class TreePanel extends JPanel implements ExplorerManager.Provider {
            final ExplorerManager manager = new ExplorerManager();
            final BeanTreeView view = new ProjectsTreeTopComponent.ProjectTreeView();

            TreePanel(Node root) {
                super(new BorderLayout());
                manager.setRootContext(root);
                add(view, BorderLayout.CENTER);
                addNotify();
                setSize(500, 300);
                doLayout();
                view.setSize(500, 300);
                view.doLayout();
                view.expandNode(root);
            }

            @Override
            public ExplorerManager getExplorerManager() {
                return manager;
            }
        }
        TreePanel[] panel = new TreePanel[1];
        try {
            SwingUtilities.invokeAndWait(() -> {
                Data data = new Data();
                Project project = new Project(data);
                project.setDescription("Project");
                Project nested = new Project(data);
                nested.setDescription("Nested project");
                nested.add(new Action(data));
                project.add(nested);
                AtomicInteger edits = new AtomicInteger();
                ProjectNode target = new ProjectNode(project, false) {
                    @Override
                    public void edit() {
                        edits.incrementAndGet();
                    }
                };
                Children.Array children = new Children.Array();
                children.add(new Node[]{target});
                TreePanel ui = panel[0] = new TreePanel(new AbstractNode(children));
                JTree tree = (JTree) ui.view.getViewport().getView();
                tree.setSize(500, 300);
                TreePath path = tree.getPathForRow(1);
                assertNotNull(path);
                assertSame(target, Visualizer.findNode(path.getLastPathComponent()));
                Rectangle bounds = tree.getPathBounds(path);
                assertNotNull(bounds);
                assertFalse(ui.view.isExpanded(target));
                try {
                    ui.manager.setSelectedNodes(new Node[]{target});
                } catch (java.beans.PropertyVetoException ex) {
                    throw new AssertionError(ex);
                }
                click(tree, bounds, 1);
                assertTrue(ui.view.isExpanded(target));
                assertEquals(0, edits.get());
                Node nestedNode = target.find(nested);
                assertNotNull(nestedNode);
                assertFalse("Opening a folder must not recursively expand subprojects",
                        ui.view.isExpanded(nestedNode));
                click(tree, bounds, 2);
                assertTrue(ui.view.isExpanded(target));
                assertEquals(1, edits.get());
                clickArrow(tree, bounds);
                assertFalse("Clicking the expansion arrow must still collapse the project",
                        ui.view.isExpanded(target));
                tree.dispatchEvent(new MouseEvent(tree, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(),
                        0, bounds.x + 5, bounds.y + bounds.height / 2, 0, 0, 1, true, MouseEvent.BUTTON3));
                assertFalse("Right-click must not expand the project", ui.view.isExpanded(target));
                clickArrow(tree, bounds);
                assertTrue("Clicking the arrow must also expand the project", ui.view.isExpanded(target));
                assertNotNull("Action double-click must still use its edit action",
                        new ActionNode(new Action(data)).getPreferredAction());
            });
        } finally {
            if (panel[0] != null) {
                SwingUtilities.invokeAndWait(panel[0]::removeNotify);
            }
        }
    }

    private static void click(JTree tree, Rectangle bounds, int count) {
        tree.dispatchEvent(new MouseEvent(tree, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(),
                0, bounds.x + 5, bounds.y + bounds.height / 2, 0, 0, count, false, MouseEvent.BUTTON1));
    }

    private static void clickArrow(JTree tree, Rectangle bounds) {
        int x = bounds.x - 8;
        int y = bounds.y + bounds.height / 2;
        for (int id : new int[]{MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED}) {
            tree.dispatchEvent(new MouseEvent(tree, id, System.currentTimeMillis(),
                    0, x, y, 0, 0, 1, false, MouseEvent.BUTTON1));
        }
    }

    @Test
    public void findingItemsOnlyLoadsTheirAncestorBranches() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data data = new Data();
            for (int i = 0; i < 100; i++) {
                Project unrelated = new Project(data);
                data.getRootProjects().add(unrelated);
                unrelated.add(new Project(data));
                unrelated.add(new Action(data));
            }
            Project targetParent = new Project(data);
            Project nested = new Project(data);
            data.getRootProjects().add(targetParent);
            targetParent.add(nested);
            Action target = new Action(data);
            nested.add(target);
            Set<Project> loaded = new HashSet<>();
            ProjectNode root = new ProjectNode(new TrackingChildren(data.getRootProjects(), loaded));

            Node action = root.find(target);
            assertNotNull(action);
            assertSame(target, ((ActionNode) action).action);
            assertEquals("Finding an action must not populate unrelated project branches",
                    Set.of(data.getRootProjects(), targetParent, nested), loaded);

            loaded.clear();
            root = new ProjectNode(new TrackingChildren(data.getRootProjects(), loaded));
            Node project = root.find(nested);
            assertNotNull(project);
            assertSame(nested, ((ProjectNode) project).project);
            assertEquals("Finding a project must only populate its ancestors",
                    Set.of(data.getRootProjects(), targetParent), loaded);
        });
    }

    @Test
    public void lookupPreservesHiddenDoneItemsAndFindsSingleActions() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data data = new Data();
            Action action = new Action(data);
            data.getRootActions().add(action);
            ProjectNode root = new ProjectNode(data.getRootActions(), false);
            assertNotNull(root.find(action));
            action.setDone(true);
            root = new ProjectNode(data.getRootActions(), false);
            assertNull(root.find(action));
            root = new ProjectNode(data.getRootActions(), true);
            assertNotNull(root.find(action));
        });
    }

    private static final class TrackingChildren extends ProjectChildren {
        private final Set<Project> loaded;

        TrackingChildren(Project project, Set<Project> loaded) {
            super(project, false);
            this.loaded = loaded;
        }

        @Override
        protected void addNotify() {
            loaded.add(project);
            super.addNotify();
        }

        @Override
        protected Node[] createNodes(Object key) {
            return key instanceof Project child
                    ? new Node[]{new ProjectNode(new TrackingChildren(child, loaded))}
                    : super.createNodes(key);
        }
    }
}
