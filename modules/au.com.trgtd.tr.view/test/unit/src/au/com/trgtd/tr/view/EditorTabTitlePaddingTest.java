/*
 * Copyright (C) 2026 Johan Andersson
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ContainerEvent;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import org.junit.Test;
import org.netbeans.swing.tabcontrol.DefaultTabDataModel;
import org.netbeans.swing.tabcontrol.TabData;
import org.netbeans.swing.tabcontrol.TabDisplayer;
import org.netbeans.swing.tabcontrol.WinsysInfoForTabbedContainer;
import org.netbeans.swing.tabcontrol.plaf.BasicTabDisplayerUI;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeFalse;

public class EditorTabTitlePaddingTest {
    @Test
    public void newlyAddedEmptyTabsAndReinstalledUiAreAdjusted() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        TabDisplayer[] tabs = new TabDisplayer[1];
        SwingUtilities.invokeAndWait(() -> {
            tabs[0] = new TabDisplayer(new DefaultTabDataModel(), TabDisplayer.TYPE_EDITOR);
            JPanel parent = new JPanel();
            EditorTabTitlePadding.componentAdded(new ContainerEvent(parent,
                    ContainerEvent.COMPONENT_ADDED, tabs[0]));
        });
        SwingUtilities.invokeAndWait(() -> {
            assertNotNull(tabs[0].getClientProperty(EditorTabTitlePadding.class.getName() + ".ui"));
            tabs[0].updateUI();
        });
        SwingUtilities.invokeAndWait(() -> assertSame(tabs[0].getUI(),
                tabs[0].getClientProperty(EditorTabTitlePadding.class.getName() + ".ui")));
    }

    @Test
    public void platformDelegatesKeepFullTitlesAndNativeAppearance() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        SwingUtilities.invokeAndWait(() -> {
            Map<String, Object> defaults = new LinkedHashMap<>();
            for (String key : new String[]{"EditorTabDisplayerUI", "EditorTab.tabInsets", "ClassLoader"}) {
                defaults.put(key, UIManager.get(key));
            }
            try {
                UIManager.put("ClassLoader", EditorTabTitlePadding.class.getClassLoader());
                UIManager.put("EditorTab.tabInsets", new Insets(3, 6, 3, 6));
                for (String delegate : new String[]{"Metal", "Gtk", "Nimbus", "Aqua", "AquaVector"}) {
                    String className = "org.netbeans.swing.tabcontrol.plaf." + delegate + "EditorTabDisplayerUI";
                    UIManager.put("EditorTabDisplayerUI", className);
                    for (boolean closingEnabled : new boolean[]{false, true}) {
                        WinsysInfoForTabbedContainer info = new WinsysInfoForTabbedContainer() {
                            @Override public boolean isTopComponentClosingEnabled() { return closingEnabled; }
                            @Override public Object getOrientation(Component component) { return TabDisplayer.ORIENTATION_NORTH; }
                            @Override public boolean inMaximizedMode(Component component) { return false; }
                        };
                        TabData[] data = {
                            new TabData(new JPanel(), new ImageIcon(new BufferedImage(16, 16,
                                    BufferedImage.TYPE_INT_ARGB)), "Today (6)", ""),
                            new TabData(new JPanel(), null, "A longer tab title", "")
                        };
                        TabDisplayer tabs = new TabDisplayer(new DefaultTabDataModel(data),
                                TabDisplayer.TYPE_EDITOR, info);
                        tabs.setSize(new Dimension(1200, 40));
                        tabs.getSelectionModel().setSelectedIndex(0);
                        EditorTabTitlePadding.installIfNeeded(tabs);
                        assertEquals(className, tabs.getUI().getClass().getName());
                        assertEquals(closingEnabled, tabs.isShowCloseButton());
                        assertEquals(0, tabs.getSelectionModel().getSelectedIndex());
                        tabs.makeTabVisible(0);
                        BasicTabDisplayerUI ui = (BasicTabDisplayerUI) tabs.getUI();
                        for (int i = 0; i < data.length; i++) {
                            Rectangle bounds = tabs.getTabRect(i, new Rectangle());
                            JLabel renderer = (JLabel) ui.getTabCellRenderer(i)
                                    .getRendererComponent(data[i], bounds, 0);
                            renderer.setFont(tabs.getFont());
                            Insets insets = renderer.getInsets();
                            int iconWidth = data[i].getIcon().getIconWidth();
                            int iconSpace = iconWidth > 0 ? iconWidth + renderer.getIconTextGap() : 5;
                            int available = bounds.width - insets.left - insets.right - iconSpace;
                            int textWidth = renderer.getFontMetrics(renderer.getFont()).stringWidth(data[i].getText());
                            assertTrue(delegate + ": " + data[i].getText() + " has insufficient space: "
                                    + available + " < " + textWidth, available >= textWidth);
                        }
                        int width = tabs.getTabRect(0, new Rectangle()).width;
                        EditorTabTitlePadding.installIfNeeded(tabs);
                        assertEquals(width, tabs.getTabRect(0, new Rectangle()).width);
                    }
                }
            } finally {
                defaults.forEach(UIManager::put);
            }
        });
    }
}
