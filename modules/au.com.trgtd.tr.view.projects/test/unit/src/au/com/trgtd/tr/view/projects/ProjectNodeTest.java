/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view.projects;

import java.util.HashSet;
import java.util.Set;
import javax.swing.SwingUtilities;
import org.junit.Test;
import org.openide.nodes.Node;
import tr.model.Data;
import tr.model.action.Action;
import tr.model.project.Project;
import static org.junit.Assert.*;

public class ProjectNodeTest {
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
