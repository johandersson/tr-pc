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
package au.com.trgtd.tr.find.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import javax.swing.Icon;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import org.netbeans.swing.outline.Outline;
import org.netbeans.swing.outline.RenderDataProvider;
import org.openide.explorer.ExplorerManager;
import org.openide.explorer.view.OutlineView;
import org.openide.explorer.view.Visualizer;
import org.openide.nodes.Node;
import org.openide.nodes.Node.Property;

public class FoundOutlineView extends Outline implements ExplorerManager.Provider {

//  private final Property[] properties;
    private final OutlineView outlineView;
    private final ExplorerManager manager;
    private final TableColumnModel colModel;
    private TableColumn col;

    public FoundOutlineView(final Node rootNode, final Property[] properties) {
//      this.properties = properties;
        manager = new ExplorerManager();
        manager.setRootContext(rootNode);
        outlineView = new OutlineView();
        Outline outline = outlineView.getOutline();
        outline.setRenderDataProvider(new NotesMatchDataProvider(outline.getRenderDataProvider()));
        
        outlineView.setProperties(properties);
//        List<String> names = new ArrayList<>();
//        for (Property prop : properties) {
//            names.add(prop.getName());
//            names.add(prop.getDisplayName());
//        }
//        outlineView.setPropertyColumns(names.toArray(new String[names.size()]));
        
        outlineView.getOutline().setRootVisible(true);
        colModel = outlineView.getOutline().getColumnModel();
        col = colModel.getColumn(0);
        col.setHeaderValue("");
        col.setPreferredWidth(250);
        col.setResizable(true);
        col = colModel.getColumn(1);
        col.setMaxWidth(200);
        col.setPreferredWidth(200);
        col.setResizable(true);
        col = colModel.getColumn(2);
        col.setMaxWidth(200);
        col.setPreferredWidth(200);
        col.setResizable(true);
        col = colModel.getColumn(3);
        col.setMinWidth(28);
        col.setMaxWidth(28);
        col.setPreferredWidth(28);
        col.setResizable(false);
        col = colModel.getColumn(4);
        col.setPreferredWidth(150);
        col.setResizable(true);
        setLayout(new BorderLayout());
        add(outlineView, "Center");
    }

    @Override
    public final ExplorerManager getExplorerManager() {
        return manager;
    }

    private static final class NotesMatchDataProvider implements RenderDataProvider {
        private final RenderDataProvider delegate;

        NotesMatchDataProvider(RenderDataProvider delegate) {
            this.delegate = delegate;
        }

        private boolean notesMatch(Object value) {
            FoundItem item = Visualizer.findNode(value).getLookup().lookup(FoundItem.class);
            return item != null && item.notesMatch;
        }

        @Override
        public Color getBackground(Object value) {
            return notesMatch(value) ? new Color(255, 244, 184) : delegate.getBackground(value);
        }

        @Override
        public Color getForeground(Object value) {
            return notesMatch(value) ? new Color(65, 53, 12) : delegate.getForeground(value);
        }

        @Override
        public String getDisplayName(Object value) {
            return delegate.getDisplayName(value);
        }

        @Override
        public boolean isHtmlDisplayName(Object value) {
            return delegate.isHtmlDisplayName(value);
        }

        @Override
        public Icon getIcon(Object value) {
            return delegate.getIcon(value);
        }

        @Override
        public String getTooltipText(Object value) {
            return delegate.getTooltipText(value);
        }
    }

}
