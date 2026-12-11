/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view.projects;

import java.awt.EventQueue;
import java.awt.Rectangle;
import java.beans.PropertyVetoException;
import java.util.ArrayDeque;
import java.util.logging.Logger;
import javax.swing.JTree;
import javax.swing.tree.TreePath;
import org.openide.explorer.ExplorerManager;
import org.openide.explorer.view.TreeView;
import org.openide.explorer.view.Visualizer;
import org.openide.nodes.Node;

/** Reveals explicit navigation targets, including an already-selected node. */
public final class ProjectTreeSelection {
    private static final Logger LOG = Logger.getLogger(ProjectTreeSelection.class.getName());

    private ProjectTreeSelection() {
    }

    public static void revealProject(TreeView view, ExplorerManager manager, Node node)
            throws PropertyVetoException {
        reveal(view, manager, node);
        view.expandNode(node);
    }

    public static void reveal(TreeView view, ExplorerManager manager, Node node)
            throws PropertyVetoException {
        ArrayDeque<Node> ancestors = new ArrayDeque<>();
        for (Node ancestor = node; ancestor != null; ancestor = ancestor.getParentNode()) {
            ancestors.push(ancestor);
        }
        for (Node ancestor : ancestors) {
            if (ancestor != node) {
                view.expandNode(ancestor);
            }
        }
        TreePath path = new TreePath(ancestors.stream().map(Visualizer::findVisualizer).toArray());
        manager.setSelectedNodes(new Node[]{node});
        // Expansion and window activation can enqueue tree layout/selection updates.
        EventQueue.invokeLater(() -> {
            Node[] selected = manager.getSelectedNodes();
            if (selected.length != 1 || selected[0] != node) {
                return;
            }
            if (!(view.getViewport().getView() instanceof JTree tree)) {
                LOG.warning("Navigation target cannot be revealed: tree viewport is unavailable");
                return;
            }
            view.validate();
            tree.makeVisible(path);
            tree.setSelectionPath(path);
            Rectangle bounds = tree.getPathBounds(path);
            if (bounds == null) {
                LOG.warning("Navigation target cannot be revealed: tree row is unavailable");
                return;
            }
            Rectangle visible = tree.getVisibleRect();
            tree.scrollRectToVisible(new Rectangle(bounds.x,
                    Math.max(0, bounds.y - (visible.height - bounds.height) / 2),
                    Math.min(bounds.width, visible.width), visible.height));
            tree.requestFocusInWindow();
        });
    }
}
