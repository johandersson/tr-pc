/*
 * Copyright (C) 2026 Johan Andersson
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Window;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.UIManager;
import javax.swing.plaf.ComponentUI;
import org.netbeans.swing.tabcontrol.TabDisplayer;
import org.netbeans.swing.tabcontrol.plaf.WinFlatEditorTabDisplayerUI;

public final class WindowsEditorTabDisplayerUI extends WinFlatEditorTabDisplayerUI {

    private static final String UI_KEY = "EditorTabDisplayerUI";
    private static final String WINDOWS_UI = "org.netbeans.swing.tabcontrol.plaf.WinFlatEditorTabDisplayerUI";

    private WindowsEditorTabDisplayerUI(TabDisplayer displayer) {
        super(displayer);
    }

    public static ComponentUI createUI(JComponent component) {
        return new WindowsEditorTabDisplayerUI((TabDisplayer) component);
    }

    static void installForOpenWindows() {
        installIfNeeded(Window.getWindows());
    }

    static void installIfNeeded(Component... roots) {
        if (WINDOWS_UI.equals(UIManager.get(UI_KEY))) {
            UIManager.put(UI_KEY, WindowsEditorTabDisplayerUI.class.getName());
            for (Component root : roots) {
                updateWindowsTabs(root);
            }
        }
    }

    private static void updateWindowsTabs(Component component) {
        if (component instanceof TabDisplayer
                && ((JComponent) component).getUI().getClass() == WinFlatEditorTabDisplayerUI.class) {
            ((JComponent) component).updateUI();
        }
        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                updateWindowsTabs(child);
            }
        }
    }

    @Override
    protected void install() {
        super.install();
        // NetBeans omits the renderer's icon/text gap when close buttons are disabled.
        Dimension padding = defaultRenderer.getPadding();
        padding.width += ((JLabel) defaultRenderer).getIconTextGap() + 4;
        layoutModel.setPadding(padding);
    }
}
