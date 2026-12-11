/*
 * Copyright (C) 2026 Johan Andersson
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view.overview.dashboard;

import au.com.trgtd.tr.view.overview.OverviewTopComponent;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import org.junit.Test;
import org.openide.util.NbBundle;
import tr.model.Data;
import tr.model.DataLookup;
import tr.model.action.Action;
import tr.model.action.ActionStateASAP;
import tr.model.action.ActionStateScheduled;
import tr.model.context.Context;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeFalse;

public class QuickAddNextActionPanelTest {

    @Test
    public void focusingCaptureMovesKeyboardFocusToEditorAndPreservesDraft() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        JFrame[] frame = new JFrame[1];
        QuickAddNextActionPanel[] capture = new QuickAddNextActionPanel[1];
        CountDownLatch buttonFocused = new CountDownLatch(1);
        CountDownLatch editorFocused = new CountDownLatch(1);
        try {
            SwingUtilities.invokeAndWait(() -> {
                capture[0] = new QuickAddNextActionPanel(() -> {});
                editor(capture[0]).setText("Existing draft");
                editor(capture[0]).addFocusListener(new FocusAdapter() {
                    @Override
                    public void focusGained(FocusEvent event) {
                        editorFocused.countDown();
                    }
                });
                JButton button = saveButton(capture[0]);
                button.addFocusListener(new FocusAdapter() {
                    @Override
                    public void focusGained(FocusEvent event) {
                        buttonFocused.countDown();
                    }
                });
                frame[0] = new JFrame();
                frame[0].add(capture[0]);
                frame[0].setSize(400, 280);
                frame[0].setVisible(true);
                button.requestFocusInWindow();
            });
            assertTrue("Window must receive focus", buttonFocused.await(5, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> capture[0].focusEditor());
            assertTrue("Capture editor must receive focus", editorFocused.await(5, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> {
                assertTrue(editor(capture[0]).isFocusOwner());
                assertEquals("Existing draft", editor(capture[0]).getText());
            });
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                if (frame[0] != null) {
                    frame[0].dispose();
                }
            });
        }
    }

    @Test
    public void shortcutAndButtonCreateContextActionsAndContextFreeThoughts() throws Exception {
        withData(data -> {
            int[] refreshes = {0};
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> refreshes[0]++);
            JTextArea editor = editor(panel);
            for (String text : List.of("Buy groceries @Errands", "@errands Buy groceries",
                    "Buy @ERRANDS groceries", "Buy @Errands groceries @Errands")) {
                editor.setText(text);
                shortcut(panel);
                Action action = lastAction(data);
                assertEquals("Buy groceries", action.getDescription());
                assertTrue(action.getContext().hasName("Errands"));
                assertTrue(action.getState() instanceof ActionStateASAP);
                assertSame(data.getRootActions(), action.getParent());
                assertFalse(action.isDone());
                assertNull(action.getThought());
                assertEquals("", editor.getText());
            }
            editor.setText("Write to person@example.com");
            saveButton(panel).doClick();
            assertEquals("Write to person@example.com", data.getThoughtManager().get(0).getDescription());
            assertFalse(data.getThoughtManager().get(0).isProcessed());
            assertEquals(4, data.getRootActions().size());
            assertEquals(1, data.getThoughtManager().size());
            assertEquals(5, refreshes[0]);
        });
    }

    @Test
    public void parenthesizedInboxNotesAreSavedWithoutParsingTheirContents() throws Exception {
        withData(data -> {
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> {},
                    name -> { throw new AssertionError("Unexpected context: " + name); });
            editor(panel).setText("Buy bread (whole grain)\n"
                    + "Call (ask @someone -2027-02-29) tomorrow (after lunch (if possible))\n"
                    + "Leave (unfinished\n"
                    + "Remember (note)@nobody\n"
                    + "Check (note)-2027-02-29");
            shortcut(panel);
            assertEquals(5, data.getThoughtManager().size());
            assertEquals("Buy bread", data.getThoughtManager().get(0).getDescription());
            assertEquals("whole grain", data.getThoughtManager().get(0).getNotes());
            assertEquals("Call tomorrow", data.getThoughtManager().get(1).getDescription());
            assertEquals("ask @someone -2027-02-29\nafter lunch (if possible)",
                    data.getThoughtManager().get(1).getNotes());
            assertEquals("Leave (unfinished", data.getThoughtManager().get(2).getDescription());
            assertEquals("", data.getThoughtManager().get(2).getNotes());
            assertEquals("Remember @nobody", data.getThoughtManager().get(3).getDescription());
            assertEquals("note", data.getThoughtManager().get(3).getNotes());
            assertEquals("Check -2027-02-29", data.getThoughtManager().get(4).getDescription());
            assertEquals("note", data.getThoughtManager().get(4).getNotes());
            assertEquals(0, data.getRootActions().size());
            assertEquals("", editor(panel).getText());
        });
    }

    @Test
    public void notesRequireDescriptionForInboxItemsAndActions() throws Exception {
        withData(data -> {
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> {});
            editor(panel).setText("(just a note)");
            shortcut(panel);
            assertEquals("(just a note)", editor(panel).getText());
            assertEquals(NbBundle.getMessage(QuickAddNextActionPanel.class, "quickadd.empty"),
                    status(panel).getText());
            assertEquals(0, data.getThoughtManager().size());

            editor(panel).setText("@Home (just a note)");
            shortcut(panel);
            assertEquals("@Home (just a note)", editor(panel).getText());
            assertEquals(NbBundle.getMessage(QuickAddNextActionPanel.class, "quickadd.empty"),
                    status(panel).getText());
            assertEquals(0, data.getRootActions().size());
        });
    }

    @Test
    public void parenthesizedActionNotesPreserveContextsAndSchedules() throws Exception {
        withData(data -> {
            Context office = new Context(data.getNextID());
            office.setName("Office desk");
            data.getContextManager().add(office);
            List<String> asked = new ArrayList<>();
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> {}, name -> {
                asked.add(name);
                return true;
            });
            editor(panel).setText("Call (ask @nobody -2027-02-29) @Home -tomorrow (after lunch)\n"
                    + "Write @Office desk (check (draft))\n"
                    + "Create @Studio(note)\n"
                    + "Simple @Home");
            shortcut(panel);
            List<Action> actions = data.getRootActions().getChildren(Action.class);
            assertEquals(4, actions.size());
            assertEquals("Call", actions.get(0).getDescription());
            assertEquals("ask @nobody -2027-02-29\nafter lunch", actions.get(0).getNotes());
            assertTrue(actions.get(0).getContext().hasName("Home"));
            ActionStateScheduled scheduled = (ActionStateScheduled) actions.get(0).getState();
            assertEquals(LocalDate.now().plusDays(1), scheduled.getDate().toInstant()
                    .atZone(ZoneId.systemDefault()).toLocalDate());
            assertEquals("Write", actions.get(1).getDescription());
            assertSame(office, actions.get(1).getContext());
            assertEquals("check (draft)", actions.get(1).getNotes());
            assertTrue(actions.get(1).getState() instanceof ActionStateASAP);
            assertEquals("Create", actions.get(2).getDescription());
            assertEquals("note", actions.get(2).getNotes());
            assertTrue(actions.get(2).getContext().hasName("Studio"));
            assertEquals(List.of("Studio"), asked);
            assertEquals("", actions.get(3).getNotes());
            assertEquals("", editor(panel).getText());
        });
    }

    @Test
    public void invalidActionDateOutsideNotesKeepsTheWholeBatch() throws Exception {
        withData(data -> {
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(
                    () -> fail("Must not save"), name -> { throw new AssertionError("Must not create a context"); });
            String draft = "Inbox (note)\nCall @Studio (note) -2027-02-29";
            editor(panel).setText(draft);
            shortcut(panel);
            assertEquals(draft, editor(panel).getText());
            assertEquals(0, data.getThoughtManager().size());
            assertEquals(0, data.getRootActions().size());
            assertFalse(data.getContextManager().list().stream().anyMatch(context -> context.hasName("Studio")));
            assertEquals(NbBundle.getMessage(QuickAddNextActionPanel.class, "quickadd.line.error", 2,
                    NbBundle.getMessage(QuickAddNextActionPanel.class, "quickadd.invalid.date", "-2027-02-29")),
                    status(panel).getText());
        });
    }

    @Test
    public void dateMarkersCreateScheduledActionsAndPreserveContexts() throws Exception {
        withData(data -> {
            int[] refreshes = {0};
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> refreshes[0]++);
            LocalDate today = LocalDate.now();
            String[] texts = {"Foo @Home -today", "-TOMORROW Foo @Home",
                "Foo -2028-02-29 @Home", "-today Foo @Home -today"};
            LocalDate[] dates = {today, today.plusDays(1), LocalDate.of(2028, 2, 29), today};
            ActionStateScheduled defaults = new ActionStateScheduled();
            for (int i = 0; i < texts.length; i++) {
                editor(panel).setText(texts[i]);
                if (i == 1) {
                    saveButton(panel).doClick();
                } else {
                    shortcut(panel);
                }
                Action action = lastAction(data);
                assertEquals("Foo", action.getDescription());
                assertTrue(action.getContext().hasName("Home"));
                assertTrue(action.getState() instanceof ActionStateScheduled);
                ActionStateScheduled scheduled = (ActionStateScheduled) action.getState();
                assertEquals(dates[i], scheduled.getDate().toInstant()
                        .atZone(ZoneId.systemDefault()).toLocalDate());
                assertEquals(defaults.getSchdHour(), scheduled.getSchdHour());
                assertEquals(defaults.getSchdMinute(), scheduled.getSchdMinute());
                assertEquals("", editor(panel).getText());
                assertNull(action.getThought());
            }
            editor(panel).setText("Foo -2030-12-01");
            shortcut(panel);
            assertEquals("Foo -2030-12-01", data.getThoughtManager().get(0).getDescription());
            assertFalse(data.getThoughtManager().get(0).isProcessed());
            assertEquals(4, data.getRootActions().size());
            assertEquals(5, refreshes[0]);
            assertEquals(1, data.getThoughtManager().size());
        });
    }

    @Test
    public void ordinaryHyphensAndContextNamesAreNotScheduleMarkers() throws Exception {
        withData(data -> {
            Context context = new Context(data.getNextID());
            context.setName("Home -today");
            data.getContextManager().add(context);
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> {});
            editor(panel).setText("Follow-up - check foo-today -todayish @Home -today");
            shortcut(panel);
            Action action = lastAction(data);
            assertEquals("Follow-up - check foo-today -todayish", action.getDescription());
            assertSame(context, action.getContext());
            assertTrue(action.getState() instanceof ActionStateASAP);
        });
    }

    @Test
    public void invalidSchedulesKeepDraftAndShowInlineFeedback() throws Exception {
        withData(data -> {
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> fail("Must not save"));
            for (String[] input : List.of(
                    new String[]{"Foo @Home -2027-02-29", "quickadd.invalid.date", "-2027-02-29"},
                    new String[]{"Foo -2028-13-01", "quickadd.invalid.date", "-2028-13-01"},
                    new String[]{"Foo -2028-1-2", "quickadd.invalid.date", "-2028-1-2"},
                    new String[]{"Foo -today -tomorrow", "quickadd.multiple.dates"},
                    new String[]{"@Home -today", "quickadd.empty"})) {
                editor(panel).setText(input[0]);
                shortcut(panel);
                assertEquals(input[0], editor(panel).getText());
                Object[] args = input.length == 3 ? new Object[]{input[2]} : new Object[0];
                assertEquals(NbBundle.getMessage(QuickAddNextActionPanel.class, input[1], args),
                        status(panel).getText());
                assertEquals(0, data.getRootActions().size());
                assertEquals(0, data.getThoughtManager().size());
            }
        });
    }

    @Test
    public void contextsWithAtPrefixesSpacesAndOverlappingNamesAreRecognized() throws Exception {
        withData(data -> {
            Context errands = new Context(data.getNextID());
            errands.setName("@Errand");
            data.getContextManager().add(errands);
            Context office = new Context(data.getNextID());
            office.setName("@Office desk");
            data.getContextManager().add(office);
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> {});
            editor(panel).setText("Buy groceries @errand");
            shortcut(panel);
            assertSame(errands, lastAction(data).getContext());
            editor(panel).setText("Write @office desk report");
            shortcut(panel);
            assertSame(office, lastAction(data).getContext());
            assertEquals("Write report", lastAction(data).getDescription());
            editor(panel).setText("@Office desk Write report @Office desk");
            shortcut(panel);
            assertEquals(3, data.getRootActions().size());
            assertSame(office, lastAction(data).getContext());
            assertEquals("Write report", lastAction(data).getDescription());
        });
    }

    @Test
    public void invalidInputKeepsDraftAndDisplaysInlineFeedbackWithoutCreatingRecords() throws Exception {
        withData(data -> {
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> fail("Must not save"), name -> false);
            for (String[] input : List.of(
                    new String[]{"", "quickadd.empty"},
                    new String[]{" \n ", "quickadd.empty"},
                    new String[]{"@Errands", "quickadd.empty"},
                    new String[]{"Buy groceries @Errand", "quickadd.create.context.declined", "Errand"},
                    new String[]{"Buy groceries @ErrandsExtra", "quickadd.create.context.declined", "ErrandsExtra"},
                    new String[]{"Buy groceries @", "quickadd.unknown.context", "@"},
                    new String[]{"Buy @Errands groceries @Home", "quickadd.multiple.contexts"})) {
                editor(panel).setText(input[0]);
                shortcut(panel);
                assertEquals(input[0], editor(panel).getText());
                Object[] args = input.length == 3 ? new Object[]{input[2]} : new Object[0];
                assertEquals(NbBundle.getMessage(QuickAddNextActionPanel.class, input[1], args),
                        status(panel).getText());
                assertEquals(0, data.getRootActions().size());
                assertEquals(0, data.getThoughtManager().size());
            }
        });
    }

    @Test
    public void confirmedUnknownContextsAreCreatedOnceAndBatchSavesActionsAndInboxItems() throws Exception {
        withData(data -> {
            List<String> asked = new ArrayList<>();
            int[] refreshes = {0};
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> refreshes[0]++, name -> {
                asked.add(name);
                return true;
            });
            editor(panel).setText("First @Studio -tomorrow\nInbox item\nSecond @studio");
            shortcut(panel);
            List<Action> actions = data.getRootActions().getChildren(Action.class);
            assertEquals(List.of("Studio"), asked);
            assertEquals(2, actions.size());
            assertEquals("First", actions.get(0).getDescription());
            assertTrue(actions.get(0).getState() instanceof ActionStateScheduled);
            assertEquals("Second", actions.get(1).getDescription());
            assertTrue(actions.get(1).getState() instanceof ActionStateASAP);
            assertSame(actions.get(0).getContext(), actions.get(1).getContext());
            assertEquals(1, data.getContextManager().list().stream().filter(c -> c.hasName("Studio")).count());
            assertEquals("Inbox item", data.getThoughtManager().get(0).getDescription());
            assertEquals("", editor(panel).getText());
            assertEquals(1, refreshes[0]);
        });
    }

    @Test
    public void declinedContextOrInvalidBatchPreservesDraftAndCreatesNothing() throws Exception {
        withData(data -> {
            List<String> asked = new ArrayList<>();
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> fail("Must not save"), name -> {
                asked.add(name);
                return !name.equals("Second");
            });
            String draft = "Inbox item\nFirst @First\nSecond @Second";
            editor(panel).setText(draft);
            shortcut(panel);
            assertEquals(List.of("First", "Second"), asked);
            assertEquals(draft, editor(panel).getText());
            assertEquals(0, data.getRootActions().size());
            assertEquals(0, data.getThoughtManager().size());
            assertFalse(data.getContextManager().list().stream().anyMatch(c -> c.hasName("First") || c.hasName("Second")));
            asked.clear();
            draft = "First @First\nInvalid @Home -2027-02-29";
            editor(panel).setText(draft);
            shortcut(panel);
            assertTrue(asked.isEmpty());
            assertEquals(draft, editor(panel).getText());
            assertFalse(data.getContextManager().list().stream().anyMatch(c -> c.hasName("First")));
        });
    }

    @Test
    public void newContextDoesNotDuplicateOneCreatedWhilePromptIsOpen() throws Exception {
        withData(data -> {
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> {}, name -> {
                Context existing = new Context(data.getNextID());
                existing.setName("@STUDIO");
                data.getContextManager().add(existing);
                return true;
            });
            editor(panel).setText("Do work @Studio");
            shortcut(panel);
            assertEquals(1, data.getContextManager().list().stream().filter(c -> c.hasName("Studio")).count());
            assertTrue(lastAction(data).getContext().hasName("Studio"));
        });
    }

    @Test
    public void changingDataDuringConfirmationKeepsTheDraftWithoutCreatingAnything() throws Exception {
        withData(data -> {
            Data replacement = new Data();
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> fail("Must not save"), name -> {
                DataLookup.instance().setData(replacement);
                return true;
            });
            editor(panel).setText("Do work @Studio");
            shortcut(panel);
            assertEquals("Do work @Studio", editor(panel).getText());
            assertEquals(NbBundle.getMessage(QuickAddNextActionPanel.class, "quickadd.data.changed"),
                    status(panel).getText());
            assertTrue(data.getContextManager().list().stream().noneMatch(c -> c.hasName("Studio")));
            assertTrue(replacement.getContextManager().list().stream().noneMatch(c -> c.hasName("Studio")));
            assertEquals(0, data.getRootActions().size());
            assertEquals(0, replacement.getRootActions().size());
        });
    }

    @Test
    public void savingUsesCurrentDataAndReportsMissingData() throws Exception {
        withData(data -> {
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> {});
            editor(panel).setText("New action");
            DataLookup.instance().setData(null);
            shortcut(panel);
            assertEquals("New action", editor(panel).getText());
            assertEquals(NbBundle.getMessage(QuickAddNextActionPanel.class, "quickadd.no.data"),
                    status(panel).getText());
            Data replacement = new Data();
            DataLookup.instance().setData(replacement);
            shortcut(panel);
            assertEquals(0, data.getRootActions().size());
            assertEquals(0, replacement.getRootActions().size());
            assertEquals(1, replacement.getThoughtManager().size());
        });
    }

    @Test
    public void multilineBatchCreatesIndependentActionsAndThoughtsAndIgnoresBlankLines() throws Exception {
        withData(data -> {
            int[] refreshes = {0};
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> refreshes[0]++);
            editor(panel).setText("Buy milk @Errands\r\n\r\n"
                    + "Call tomorrow @Home -tomorrow\r\n"
                    + "Something to process -today\r\n"
                    + "Write report -2028-02-29 @Office\r\n"
                    + "Another thought\n  \n");
            shortcut(panel);

            List<Action> actions = data.getRootActions().getChildren(Action.class);
            assertEquals(3, actions.size());
            assertEquals("Buy milk", actions.get(0).getDescription());
            assertTrue(actions.get(0).getContext().hasName("Errands"));
            assertTrue(actions.get(0).getState() instanceof ActionStateASAP);
            assertEquals("Call tomorrow", actions.get(1).getDescription());
            assertTrue(actions.get(1).getContext().hasName("Home"));
            assertEquals(LocalDate.now().plusDays(1), ((ActionStateScheduled) actions.get(1).getState())
                    .getDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate());
            assertEquals("Write report", actions.get(2).getDescription());
            assertTrue(actions.get(2).getContext().hasName("Office"));
            assertEquals(LocalDate.of(2028, 2, 29), ((ActionStateScheduled) actions.get(2).getState())
                    .getDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate());
            assertEquals(2, data.getThoughtManager().size());
            assertEquals("Something to process -today", data.getThoughtManager().get(0).getDescription());
            assertEquals("Another thought", data.getThoughtManager().get(1).getDescription());
            assertTrue(data.getThoughtManager().list().stream().noneMatch(thought -> thought.isProcessed()));
            assertEquals("", editor(panel).getText());
            assertEquals(1, refreshes[0]);
        });
    }

    @Test
    public void invalidBatchLinePreventsAllAddsAndKeepsWholeDraftForCorrection() throws Exception {
        withData(data -> {
            int[] refreshes = {0};
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(() -> refreshes[0]++);
            for (String invalid : List.of("Bad @Home -2027-02-29",
                    "Bad @Home @Errands", "Bad @Home -today -tomorrow", "@Home")) {
                String draft = "First thought\n\nValid action @Home\n" + invalid + "\nLast thought";
                editor(panel).setText(draft);
                saveButton(panel).doClick();
                assertEquals(draft, editor(panel).getText());
                assertTrue(status(panel).getText().startsWith("Line 4: "));
                assertEquals(0, data.getRootActions().size());
                assertEquals(0, data.getThoughtManager().size());
                assertEquals(0, refreshes[0]);
            }
            editor(panel).setText("First thought\nValid action @Home\nLast thought");
            shortcut(panel);
            assertEquals(1, data.getRootActions().size());
            assertEquals(2, data.getThoughtManager().size());
            assertEquals(1, refreshes[0]);
        });
    }

    @Test
    public void activatingOverviewDoesNotRemoveAPressedDashboardLink() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        withData(data -> {
            Action action = new Action(data);
            action.setDescription("Keep this dashboard link attached");
            data.getRootActions().add(action);
            OverviewTopComponent overview = OverviewTopComponent.getDefault();
            JFrame frame = new JFrame();
            try {
                frame.add(overview);
                frame.setSize(1100, 800);
                frame.setVisible(true);
                DashboardPanel dashboard = find(overview, DashboardPanel.class).get(0);
                dashboard.refresh();
                JLabel link = find(dashboard, JLabel.class).stream()
                        .filter(label -> label.getText().contains(action.getDescription()))
                        .findFirst().orElseThrow();
                link.dispatchEvent(new MouseEvent(link, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 1, 1, 1, false, MouseEvent.BUTTON1));
                overview.componentActivated();
                assertTrue("Activation must not replace the link before the mouse is released",
                        SwingUtilities.isDescendingFrom(link, dashboard));
            } finally {
                frame.dispose();
            }
        });
    }

    @Test
    public void initialCaptureShowsSixLinesInDashboardColumn() throws Exception {
        withData(data -> {
            OverviewTopComponent overview = OverviewTopComponent.getDefault();
            find(overview, DashboardPanel.class).get(0).refresh();
            JSplitPane column = find(overview, JSplitPane.class).stream()
                    .filter(split -> split.getBottomComponent() instanceof QuickAddNextActionPanel)
                    .findFirst().orElseThrow();
            QuickAddNextActionPanel panel = (QuickAddNextActionPanel) column.getBottomComponent();
            column.setSize(480, 700);
            layout(column);
            JTextArea editor = editor(panel);
            int lineHeight = editor.getFontMetrics(editor.getFont()).getHeight();
            int visibleHeight = ((JViewport) editor.getParent()).getExtentSize().height;
            assertTrue("Initial capture should show at least six lines",
                    visibleHeight >= 6 * lineHeight);
            column.setDividerLocation(column.getTopComponent().getHeight() - 50);
            layout(column);
            assertTrue("Dragging the divider should still enlarge capture",
                    ((JViewport) editor.getParent()).getExtentSize().height > visibleHeight);
        });
    }

    @Test
    public void draftSurvivesRefreshAndPanelFitsNarrowAndShortDashboardColumns() throws Exception {
        withData(data -> {
            DashboardPanel dashboard = new DashboardPanel();
            dashboard.refresh();
            QuickAddNextActionPanel panel = new QuickAddNextActionPanel(dashboard::refresh);
            editor(panel).setText("An unfinished draft that wraps onto several lines in a narrow column");
            String draft = editor(panel).getText();
            dashboard.refresh();
            assertEquals(draft, editor(panel).getText());
            assertTrue(editor(panel).getLineWrap());
            JScrollPane scroll = new JScrollPane(dashboard);
            scroll.setMinimumSize(new java.awt.Dimension(0, 0));
            JSplitPane column = new JSplitPane(JSplitPane.VERTICAL_SPLIT, scroll, panel);
            column.setResizeWeight(1);
            for (int[] size : List.of(new int[]{480, 700}, new int[]{280, 320}, new int[]{240, 220})) {
                column.setSize(size[0], size[1]);
                layout(column);
                assertTrue("Capture must remain visible", panel.getHeight() >= 180);
                assertTrue(panel.getWidth() <= column.getWidth());
                assertTrue(panel.getY() + panel.getHeight() <= column.getHeight());
                JTextArea editor = editor(panel);
                assertTrue(editor.getVisibleRect().width > 0);
                assertTrue(editor.getVisibleRect().height > 0);
                JButton save = saveButton(panel);
                assertTrue(save.getWidth() >= save.getPreferredSize().width);
                assertTrue(status(panel).getWidth() >= panel.getWidth() - 30);
            }
        });
    }

    private static void withData(Consumer<Data> test) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data original = DataLookup.instance().lookup(Data.class);
            try {
                Data data = new Data();
                DataLookup.instance().setData(data);
                test.accept(data);
            } finally {
                DataLookup.instance().setData(original);
            }
        });
    }

    private static Action lastAction(Data data) {
        return (Action) data.getRootActions().getChildren().get(data.getRootActions().size() - 1);
    }

    private static void shortcut(QuickAddNextActionPanel panel) {
        KeyStroke key = KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK);
        Object binding = panel.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(key);
        assertNotNull(binding);
        assertNull(panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(key));
        panel.getActionMap().get(binding).actionPerformed(new ActionEvent(panel, 0, "save"));
    }

    private static JTextArea editor(QuickAddNextActionPanel panel) {
        return find(panel, JTextArea.class).stream().filter(JTextArea::isEditable).findFirst().orElseThrow();
    }

    private static JTextArea status(QuickAddNextActionPanel panel) {
        return find(panel, JTextArea.class).stream().filter(area -> !area.isEditable()).findFirst().orElseThrow();
    }

    private static JButton saveButton(QuickAddNextActionPanel panel) {
        String label = NbBundle.getMessage(QuickAddNextActionPanel.class, "quickadd.save");
        return find(panel, JButton.class).stream().filter(button -> label.equals(button.getText()))
                .findFirst().orElseThrow();
    }

    private static <T extends Component> List<T> find(Container parent, Class<T> type) {
        List<T> result = new ArrayList<>();
        for (Component component : parent.getComponents()) {
            if (type.isInstance(component)) {
                result.add(type.cast(component));
            }
            if (component instanceof Container container) {
                result.addAll(find(container, type));
            }
        }
        return result;
    }

    private static void layout(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container container) {
                layout(container);
            }
        }
    }
}
