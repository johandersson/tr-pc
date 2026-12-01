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
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.Icon;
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
import static org.junit.Assert.*;
import static org.junit.Assume.assumeFalse;

public class WindowsEditorTabDisplayerUITest {

    @Test
    public void windowsTabsLeaveRoomForIconAndFullTitle() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        SwingUtilities.invokeAndWait(() -> {
            Map<String, Object> defaults = new LinkedHashMap<>();
            for (String key : new String[] {"EditorTabDisplayerUI", "EditorTab.tabInsets", "ClassLoader"}) {
                defaults.put(key, UIManager.get(key));
            }
            try {
                UIManager.put("ClassLoader", WindowsEditorTabDisplayerUI.class.getClassLoader());
                UIManager.put("EditorTab.tabInsets", new Insets(3, 6, 3, 6));
                UIManager.put("EditorTabDisplayerUI",
                        "org.netbeans.swing.tabcontrol.plaf.WinFlatEditorTabDisplayerUI");
                Icon icon = new ImageIcon(new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB));
                TabData[] tabs = {
                    new TabData(new JPanel(), icon, "Today (6)", ""),
                    new TabData(new JPanel(), icon, "Projects", ""),
                    new TabData(new JPanel(), icon, "Single Actions", ""),
                    new TabData(new JPanel(), null, "A longer tab title", "")
                };
                for (boolean closingEnabled : new boolean[] {false, true}) {
                    WinsysInfoForTabbedContainer info = new WinsysInfoForTabbedContainer() {
                        @Override public boolean isTopComponentClosingEnabled() { return closingEnabled; }
                        @Override public Object getOrientation(Component component) { return TabDisplayer.ORIENTATION_NORTH; }
                        @Override public boolean inMaximizedMode(Component component) { return false; }
                    };
                    TabDisplayer displayer = new TabDisplayer(new DefaultTabDataModel(tabs),
                            TabDisplayer.TYPE_EDITOR, info);
                    if (!closingEnabled) {
                        assertEquals("org.netbeans.swing.tabcontrol.plaf.WinFlatEditorTabDisplayerUI",
                                displayer.getUI().getClass().getName());
                        displayer.getSelectionModel().setSelectedIndex(1);
                        JPanel root = new JPanel();
                        root.add(displayer);
                        WindowsEditorTabDisplayerUI.installIfNeeded(root);
                        assertEquals(1, displayer.getSelectionModel().getSelectedIndex());
                    }
                    assertTrue(displayer.getUI() instanceof WindowsEditorTabDisplayerUI);
                    assertEquals(closingEnabled, displayer.isShowCloseButton());
                    displayer.setSize(new Dimension(1200, 30));
                    displayer.getSelectionModel().setSelectedIndex(0);
                    displayer.makeTabVisible(0);
                    WindowsEditorTabDisplayerUI ui = (WindowsEditorTabDisplayerUI) displayer.getUI();
                    for (int i = 0; i < tabs.length; i++) {
                        Rectangle bounds = displayer.getTabRect(i, new Rectangle());
                        JLabel renderer = (JLabel) ui.getTabCellRenderer(i)
                                .getRendererComponent(tabs[i], bounds, 0);
                        renderer.setFont(displayer.getFont());
                        Insets insets = renderer.getInsets();
                        int iconWidth = tabs[i].getIcon().getIconWidth();
                        int iconSpace = iconWidth > 0 ? iconWidth + renderer.getIconTextGap() : 5;
                        int available = bounds.width - insets.left - insets.right - iconSpace;
                        int textWidth = renderer.getFontMetrics(renderer.getFont()).stringWidth(tabs[i].getText());
                        assertTrue(tabs[i].getText() + " has insufficient text space", available >= textWidth);
                    }
                }
                UIManager.put("EditorTabDisplayerUI", "some.other.LookAndFeel");
                WindowsEditorTabDisplayerUI.installIfNeeded();
                assertEquals("some.other.LookAndFeel", UIManager.get("EditorTabDisplayerUI"));
            } finally {
                defaults.forEach(UIManager::put);
            }
        });
    }
}
