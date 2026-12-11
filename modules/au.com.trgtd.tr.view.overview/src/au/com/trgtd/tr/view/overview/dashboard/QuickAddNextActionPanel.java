/*
 * Copyright (C) 2026 Johan Andersson
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view.overview.dashboard;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import org.openide.util.NbBundle;
import tr.model.Data;
import tr.model.DataLookup;
import tr.model.action.Action;
import tr.model.action.ActionStateASAP;
import tr.model.action.ActionStateScheduled;
import tr.model.context.Context;
import tr.model.thought.Thought;

/** Embedded capture for actions and thoughts, independent of dashboard refreshes. */
public final class QuickAddNextActionPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final Pattern CONTEXT_MARKER = Pattern.compile("(?<!\\S)@");
    private static final Pattern SCHEDULE_MARKER = Pattern.compile(
            "(?<!\\S)-(today|tomorrow|\\d{4}-\\S*)(?!\\S)", Pattern.CASE_INSENSITIVE);
    private final JTextArea editor = new JTextArea(6, 0);
    private final JTextArea status = new JTextArea(3, 0);
    private final Runnable afterSave;
    private final Predicate<String> confirmContext;

    public QuickAddNextActionPanel(Runnable afterSave) {
        this(afterSave, null);
    }

    QuickAddNextActionPanel(Runnable afterSave, Predicate<String> confirmContext) {
        super(new BorderLayout(0, 6));
        this.afterSave = afterSave;
        this.confirmContext = confirmContext != null ? confirmContext : name ->
                JOptionPane.showConfirmDialog(this, msg("quickadd.create.context.message", name),
                        msg("quickadd.create.context.title"), JOptionPane.YES_NO_OPTION,
                        JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, javax.swing.UIManager.getColor("Separator.foreground")),
                BorderFactory.createEmptyBorder(10, 12, 12, 12)));
        setMinimumSize(new Dimension(0, 180));

        JLabel title = new JLabel(msg("quickadd.title"));
        title.setFont(title.getFont().deriveFont(Font.BOLD));
        title.setLabelFor(editor);
        add(title, BorderLayout.NORTH);
        editor.setLineWrap(true);
        editor.setWrapStyleWord(true);
        editor.setToolTipText(msg("quickadd.hint"));
        editor.getAccessibleContext().setAccessibleName(msg("quickadd.title"));
        add(new JScrollPane(editor), BorderLayout.CENTER);

        status.setEditable(false);
        status.setFocusable(false);
        status.setOpaque(false);
        status.setLineWrap(true);
        status.setWrapStyleWord(true);
        status.setFont(title.getFont().deriveFont(Font.PLAIN));
        status.setText(msg("quickadd.hint"));
        JButton save = new JButton(msg("quickadd.save"));
        save.addActionListener(e -> save());
        JPanel footer = new JPanel(new BorderLayout(0, 4));
        footer.add(status, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        buttons.add(save);
        footer.add(buttons, BorderLayout.SOUTH);
        add(footer, BorderLayout.SOUTH);

        getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK), "quick-add");
        getActionMap().put("quick-add", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                save();
            }
        });
    }

    public void focusEditor() {
        if (!editor.requestFocusInWindow()) {
            // Windows startup can activate the dashboard before its native window gains focus.
            editor.requestFocus();
        }
    }

    private void save() {
        Data data = DataLookup.instance().lookup(Data.class);
        if (data == null) {
            showMessage(msg("quickadd.no.data"));
            return;
        }
        String[] lines = editor.getText().split("\\R", -1);
        List<Capture> captures = new ArrayList<>();
        List<Context> contexts = new ArrayList<>(data.getContextManager().list());
        List<Context> newContexts = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = 0; i < lines.length; i++) {
            String text = lines[i].strip();
            if (text.isEmpty()) {
                continue;
            }
            Capture capture = parse(text, contexts, newContexts, today, lines.length > 1 ? i + 1 : 0);
            if (capture == null) {
                return;
            }
            captures.add(capture);
        }
        if (captures.isEmpty()) {
            showMessage(msg("quickadd.empty"));
            return;
        }
        for (Context context : newContexts) {
            if (!confirmContext.test(context.getName())) {
                showMessage(msg("quickadd.create.context.declined", context.getName()));
                return;
            }
        }
        if (DataLookup.instance().lookup(Data.class) != data) {
            showMessage(msg("quickadd.data.changed"));
            return;
        }
        Map<Context, Context> created = new IdentityHashMap<>();
        for (Context pending : newContexts) {
            Context context = data.getContextManager().list().stream()
                    .filter(existing -> existing.hasName(pending.getName()))
                    .findFirst().orElse(null);
            if (context == null) {
                context = new Context(data.getNextID());
                context.setName(pending.getName());
                if (!data.getContextManager().add(context)) {
                    showMessage(msg("quickadd.create.context.failed", pending.getName()));
                    return;
                }
            }
            created.put(pending, context);
        }
        for (int i = 0; i < captures.size(); i++) {
            Capture capture = captures.get(i);
            Context context = created.getOrDefault(capture.context(), capture.context());
            if (!add(data, capture, context)) {
                if (i > 0) {
                    editor.setText(String.join("\n", captures.subList(i, captures.size())
                            .stream().map(Capture::original).toList()));
                    afterSave.run();
                }
                showMessage(msg("quickadd.failed"));
                return;
            }
        }
        editor.setText("");
        showMessage(msg("quickadd.saved", captures.size()));
        afterSave.run();
    }

    private Capture parse(String text, List<Context> contexts, List<Context> newContexts,
            LocalDate today, int line) {
        String original = text;
        CaptureNotes notes = extractNotes(text);
        String markerScan = notes == null ? text : notes.markerScan();
        Context selected = Context.getDefault();
        StringBuilder description = new StringBuilder();
        Matcher markers = CONTEXT_MARKER.matcher(markerScan);
        int copiedUntil = 0;
        boolean hasContext = false;
        while (markers.find()) {
            if (markers.start() < copiedUntil) {
                continue;
            }
            Context matched = null;
            int matchedEnd = -1;
            for (Context context : contexts) {
                String name = context.getName().strip();
                if (name.startsWith("@")) {
                    name = name.substring(1).strip();
                }
                int start = markers.end();
                int end = start + name.length();
                if (!name.isEmpty() && markerScan.regionMatches(true, start, name, 0, name.length())
                        && (end == markerScan.length() || (end < markerScan.length()
                        && (Character.isWhitespace(markerScan.charAt(end)) || markerScan.charAt(end) == '\0')))
                        && end > matchedEnd) {
                    matched = context;
                    matchedEnd = end;
                }
            }
            if (matched == null) {
                int end = markers.end();
                while (end < markerScan.length() && !Character.isWhitespace(markerScan.charAt(end))
                        && markerScan.charAt(end) != '\0') {
                    end++;
                }
                String name = markerScan.substring(markers.end(), end);
                if (name.isEmpty()) {
                    showLineError(line, msg("quickadd.unknown.context", "@"));
                    return null;
                }
                matched = new Context(-1);
                matched.setName(name);
                if (matched.getName().isBlank()) {
                    showLineError(line, msg("quickadd.invalid.context", name));
                    return null;
                }
                matchedEnd = end;
                contexts.add(matched);
                newContexts.add(matched);
            }
            if (hasContext && !selected.equals(matched)) {
                showLineError(line, msg("quickadd.multiple.contexts"));
                return null;
            }
            selected = matched;
            hasContext = true;
            description.append(markerScan, copiedUntil, markers.start());
            copiedUntil = matchedEnd;
        }
        description.append(markerScan, copiedUntil, markerScan.length());
        Matcher schedules = SCHEDULE_MARKER.matcher(description);
        LocalDate scheduledDate = null;
        while (schedules.find()) {
            String marker = schedules.group(1);
            LocalDate date;
            try {
                date = marker.equalsIgnoreCase("today") ? today
                        : marker.equalsIgnoreCase("tomorrow") ? today.plusDays(1)
                        : LocalDate.parse(marker);
            } catch (DateTimeParseException ex) {
                showLineError(line, msg("quickadd.invalid.date", schedules.group()));
                return null;
            }
            if (scheduledDate != null && !scheduledDate.equals(date)) {
                showLineError(line, msg("quickadd.multiple.dates"));
                return null;
            }
            scheduledDate = date;
        }
        String title = schedules.replaceAll("");
        if (notes != null) {
            title = title.replace('\0', ' ');
        }
        title = title.strip().replaceAll("\\s+", " ");
        if (title.isEmpty()) {
            showLineError(line, msg("quickadd.empty"));
            return null;
        }
        return new Capture(original, title, hasContext ? selected : null, scheduledDate,
                notes == null ? original : notes.description(), notes == null ? "" : notes.notes());
    }

    private static CaptureNotes extractNotes(String text) {
        StringBuilder description = new StringBuilder();
        StringBuilder markerScan = new StringBuilder(text);
        List<String> notes = new ArrayList<>();
        int depth = 0;
        int start = 0;
        int copiedUntil = 0;
        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            if (character == '(') {
                if (depth++ == 0) {
                    start = i;
                }
            } else if (character == ')' && depth > 0 && --depth == 0) {
                description.append(text, copiedUntil, start);
                notes.add(text.substring(start + 1, i).strip());
                // Mask notes without changing marker positions or whitespace boundaries.
                for (int j = start; j <= i; j++) {
                    markerScan.setCharAt(j, '\0');
                }
                copiedUntil = i + 1;
                if (!description.isEmpty() && Character.isWhitespace(description.charAt(description.length() - 1))) {
                    while (copiedUntil < text.length() && Character.isWhitespace(text.charAt(copiedUntil))) {
                        copiedUntil++;
                    }
                }
            }
        }
        if (notes.isEmpty()) {
            return null;
        }
        description.append(text, copiedUntil, text.length());
        return new CaptureNotes(description.toString().strip(), String.join("\n", notes), markerScan.toString());
    }

    private boolean add(Data data, Capture capture, Context context) {
        if (context == null) {
            Thought thought = new Thought(data.getNextID());
            thought.setDescription(capture.inboxDescription());
            thought.setNotes(capture.notes());
            return data.getThoughtManager().add(thought);
        }
        Action action = new Action(data);
        action.setDescription(capture.description());
        action.setNotes(capture.notes());
        action.setContext(context);
        if (capture.scheduledDate() == null) {
            action.setState(new ActionStateASAP());
        } else {
            ActionStateScheduled scheduled = new ActionStateScheduled();
            scheduled.setDate(Date.from(capture.scheduledDate()
                    .atTime(scheduled.getSchdHour(), scheduled.getSchdMinute())
                    .atZone(ZoneId.systemDefault()).toInstant()));
            action.setState(scheduled);
        }
        return data.getRootActions().add(action);
    }

    private record Capture(String original, String description, Context context, LocalDate scheduledDate,
            String inboxDescription, String notes) {
    }

    private record CaptureNotes(String description, String notes, String markerScan) {
    }

    private void showLineError(int line, String message) {
        showMessage(line > 0 ? msg("quickadd.line.error", line, message) : message);
    }

    private void showMessage(String message) {
        status.setText(message);
        focusEditor();
    }

    private static String msg(String key, Object... args) {
        return NbBundle.getMessage(QuickAddNextActionPanel.class, key, args);
    }
}
