/*
 * Copyright (C) 2026 Johan Andersson
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Window;
import java.awt.event.ContainerEvent;
import java.lang.reflect.Field;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import org.netbeans.swing.tabcontrol.TabDisplayer;
import org.netbeans.swing.tabcontrol.plaf.AbstractTabDisplayerUI;
import org.netbeans.swing.tabcontrol.plaf.BasicTabDisplayerUI;
import org.netbeans.swing.tabcontrol.plaf.TabLayoutModel;

final class EditorTabTitlePadding {
    private static final Logger LOG = Logger.getLogger(EditorTabTitlePadding.class.getName());
    private static final String LISTENING = EditorTabTitlePadding.class.getName() + ".listening";
    private static final String PADDED_UI = EditorTabTitlePadding.class.getName() + ".ui";

    private EditorTabTitlePadding() {
    }

    static void installForOpenWindows() {
        installIfNeeded(Window.getWindows());
    }

    static void componentAdded(ContainerEvent event) {
        if (event.getID() == ContainerEvent.COMPONENT_ADDED) {
            SwingUtilities.invokeLater(() -> installIfNeeded(event.getChild()));
        }
    }

    static void installIfNeeded(Component... roots) {
        for (Component root : roots) {
            if (root instanceof TabDisplayer tabs && tabs.getType() == TabDisplayer.TYPE_EDITOR) {
                if (!Boolean.TRUE.equals(tabs.getClientProperty(LISTENING))) {
                    tabs.putClientProperty(LISTENING, true);
                    tabs.addPropertyChangeListener("UI",
                            event -> SwingUtilities.invokeLater(() -> adjust(tabs)));
                }
                adjust(tabs);
            }
            if (root instanceof Container container) {
                installIfNeeded(container.getComponents());
            }
        }
    }

    private static void adjust(TabDisplayer tabs) {
        if (!(tabs.getUI() instanceof BasicTabDisplayerUI ui)
                || ui instanceof WindowsEditorTabDisplayerUI
                || tabs.getClientProperty(PADDED_UI) == ui) {
            return;
        }
        if (!(ui.getTabCellRenderer(0) instanceof JLabel renderer)) {
            return;
        }
        Dimension padding = ui.getTabCellRenderer(0).getPadding();
        padding.width += renderer.getIconTextGap() + 4;
        try {
            // Linux/macOS delegates are final and expose no public layout-padding setter.
            Field field = AbstractTabDisplayerUI.class.getDeclaredField("layoutModel");
            field.setAccessible(true);
            TabLayoutModel layout = (TabLayoutModel) field.get(ui);
            layout.setPadding(padding);
            tabs.putClientProperty(PADDED_UI, ui);
            tabs.revalidate();
            tabs.repaint();
        } catch (ReflectiveOperationException | SecurityException ex) {
            LOG.log(Level.WARNING, "Could not correct editor tab title padding", ex);
        }
    }
}
