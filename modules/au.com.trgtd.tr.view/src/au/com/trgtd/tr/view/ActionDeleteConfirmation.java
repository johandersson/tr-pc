/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import org.openide.explorer.ExplorerManager;
import org.openide.explorer.ExplorerUtils;
import org.openide.nodes.Node;
import org.openide.util.NbBundle;
import org.openide.windows.WindowManager;
import tr.model.action.Action;
import tr.model.action.ActionState;
import tr.model.action.ActionStateDelegated;
import tr.model.action.ActionStateScheduled;
import tr.model.project.Project;

/** Confirmation and Explorer action for deleting actions. */
public final class ActionDeleteConfirmation {
    private ActionDeleteConfirmation() {
    }

    public static boolean confirm(List<Action> actions) {
        String title = message(actions.size() == 1 ? "delete.action.title" : "delete.actions.title");
        JPanel content = new JPanel(new BorderLayout(0, 10));
        JLabel heading = new JLabel(message(actions.size() == 1
                ? "delete.action.heading" : "delete.actions.heading", actions.size()));
        heading.setFont(heading.getFont().deriveFont(Font.BOLD));
        content.add(heading, BorderLayout.NORTH);
        JTextArea details = new JTextArea(describe(actions));
        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.setBackground(content.getBackground());
        details.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        JScrollPane scroll = new JScrollPane(details);
        scroll.setPreferredSize(new Dimension(440, Math.min(260, Math.max(100, actions.size() * 100))));
        details.setCaretPosition(0);
        content.add(scroll, BorderLayout.CENTER);
        content.add(new JLabel(message("delete.action.warning")), BorderLayout.SOUTH);
        Object delete = message("delete.action.button");
        Object cancel = message("cancel");
        return JOptionPane.showOptionDialog(WindowManager.getDefault().getMainWindow(), content, title,
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null,
                new Object[]{delete, cancel}, cancel) == 0;
    }

    static String describe(List<Action> actions) {
        StringBuilder text = new StringBuilder();
        DateFormat dates = DateFormat.getDateInstance(DateFormat.MEDIUM);
        for (Action action : actions) {
            if (text.length() > 0) {
                text.append("\n\n");
            }
            text.append(action.getDescription());
            text.append('\n').append(message("delete.action.project")).append(": ");
            if (action.getParent() instanceof Project project && !project.isRoot()) {
                text.append(project.getDescription());
            } else {
                text.append(message("delete.action.single"));
            }
            text.append('\n').append(message("delete.action.context")).append(": ")
                    .append(action.getContext().getName());
            String status = action.isDone() ? message("delete.action.done") : status(action.getState().getType());
            text.append('\n').append(message("LBL_Status")).append(": ").append(status);
            if (action.getDueDate() != null) {
                text.append('\n').append(message("LBL_DueDate")).append(": ")
                        .append(dates.format(action.getDueDate()));
            }
            if (action.getState() instanceof ActionStateScheduled scheduled && scheduled.getDate() != null) {
                text.append('\n').append(message("ActionStateScheduled")).append(": ")
                        .append(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                .format(scheduled.getDate()));
            } else if (action.getState() instanceof ActionStateDelegated delegated) {
                if (!delegated.getTo().isBlank()) {
                    text.append('\n').append(message("LBL_Delegate")).append(": ").append(delegated.getTo());
                }
                if (delegated.getDate() != null) {
                    text.append('\n').append(message("LBL_Followup")).append(": ")
                            .append(dates.format(delegated.getDate()));
                }
            }
            if (action.getNotes() != null && !action.getNotes().isBlank()) {
                text.append('\n').append(message("delete.action.has.notes"));
            }
            if (action.getRecurrence() != null) {
                text.append('\n').append(message("delete.action.recurring"));
            }
        }
        return text.toString();
    }

    private static String status(ActionState.Type type) {
        return message(switch (type) {
            case DOASAP -> "ActionStateDoASAP";
            case INACTIVE -> "ActionStateInactive";
            case DELEGATED -> "ActionStateDelegated";
            case SCHEDULED -> "ActionStateScheduled";
        });
    }

    private static String message(String key, Object... args) {
        return NbBundle.getMessage(ActionDeleteConfirmation.class, key, args);
    }

    static List<Action> actions(Node[] nodes) {
        List<Action> actions = new ArrayList<>();
        for (Node node : nodes) {
            Action action = node.getLookup().lookup(Action.class);
            if (action == null) {
                return List.of();
            }
            actions.add(action);
        }
        return actions;
    }

    public static javax.swing.Action explorerAction(ExplorerManager manager) {
        return explorerAction(manager, ActionDeleteConfirmation::confirm);
    }

    static javax.swing.Action explorerAction(ExplorerManager manager, Predicate<List<Action>> confirmation) {
        javax.swing.Action regular = ExplorerUtils.actionDelete(manager, true);
        javax.swing.Action confirmed = ExplorerUtils.actionDelete(manager, false);
        return explorerAction(manager, regular, confirmed, confirmation);
    }

    static javax.swing.Action explorerAction(ExplorerManager manager, javax.swing.Action regular,
            javax.swing.Action confirmed, Predicate<List<Action>> confirmation) {
        AbstractAction wrapper = new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                if (!regular.isEnabled()) {
                    return;
                }
                Node[] selected = manager.getSelectedNodes();
                List<Action> actions = actions(selected);
                if (actions.isEmpty()) {
                    regular.actionPerformed(event);
                } else if (confirmation.test(actions)) {
                    if (Arrays.equals(selected, manager.getSelectedNodes())) {
                        confirmed.actionPerformed(event);
                    } else {
                        JOptionPane.showMessageDialog(WindowManager.getDefault().getMainWindow(),
                                message("delete.action.selection.changed"), message("delete.actions.title"),
                                JOptionPane.WARNING_MESSAGE);
                    }
                }
            }
        };
        wrapper.setEnabled(regular.isEnabled());
        regular.addPropertyChangeListener(event -> {
            if ("enabled".equals(event.getPropertyName())) {
                wrapper.setEnabled(regular.isEnabled());
            }
        });
        return wrapper;
    }
}
