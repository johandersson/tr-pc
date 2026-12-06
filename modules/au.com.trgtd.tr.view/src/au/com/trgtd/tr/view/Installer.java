/*
 * ThinkingRock, a project management tool for Personal Computers.
 * Copyright (C) 2006 Avente Pty Ltd
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package au.com.trgtd.tr.view;

import au.com.trgtd.tr.view.ui.ColoredString;
import au.com.trgtd.tr.view.ui.ColoredStringEditor;
import java.awt.Toolkit;
import java.awt.AWTEvent;
import java.awt.event.ContainerEvent;
import java.beans.PropertyEditorManager;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import org.openide.modules.ModuleInstall;
import org.openide.windows.WindowManager;

public class Installer extends ModuleInstall {

    @Override
    public void restored() {
        PropertyEditorManager.registerEditor(ColoredString.class, ColoredStringEditor.class);
        WindowManager.getDefault().invokeWhenUIReady(() -> {
            WindowsEditorTabDisplayerUI.installForOpenWindows();
            EditorTabTitlePadding.installForOpenWindows();
            Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
                if (event instanceof ContainerEvent added) {
                    EditorTabTitlePadding.componentAdded(added);
                }
            }, AWTEvent.CONTAINER_EVENT_MASK);
            UIManager.addPropertyChangeListener(event -> {
                if ("lookAndFeel".equals(event.getPropertyName())) {
                    SwingUtilities.invokeLater(WindowsEditorTabDisplayerUI::installForOpenWindows);
                    SwingUtilities.invokeLater(EditorTabTitlePadding::installForOpenWindows);
                }
            });
            Toolkit.getDefaultToolkit().addPropertyChangeListener("win.xpstyle.themeActive",
                    event -> SwingUtilities.invokeLater(WindowsEditorTabDisplayerUI::installForOpenWindows));
        });
    }

}
