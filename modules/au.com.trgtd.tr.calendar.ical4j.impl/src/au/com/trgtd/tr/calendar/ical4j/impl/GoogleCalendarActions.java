/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.calendar.ical4j.impl;

import java.io.IOException;
import java.text.MessageFormat;
import java.time.LocalDate;
import java.util.Date;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import org.openide.util.NbBundle;
import org.openide.windows.WindowManager;
import tr.model.Data;
import tr.model.DataLookup;

final class GoogleCalendarActions {
    private static final Logger LOG = Logger.getLogger(GoogleCalendarActions.class.getName());
    private static final AtomicBoolean BUSY = new AtomicBoolean();

    static void connect() {
        run(new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws IOException {
                GoogleAuthorization.connect(GoogleAuthorization.client());
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    message("GoogleCalendar.connected");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    error(ex);
                } catch (ExecutionException ex) {
                    error(ex.getCause());
                } finally {
                    BUSY.set(false);
                }
            }
        });
    }

    static void disconnect() {
        run(new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws IOException {
                GoogleAuthorization.disconnect(GoogleAuthorization.client());
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    message("GoogleCalendar.disconnected");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    error(ex);
                } catch (ExecutionException ex) {
                    error(ex.getCause());
                } finally {
                    BUSY.set(false);
                }
            }
        });
    }

    static void sync() {
        Data data = DataLookup.instance().lookup(Data.class);
        if (data == null) {
            message("GoogleCalendar.noData");
            return;
        }
        run(new SwingWorker<net.fortuna.ical4j.model.Calendar, Void>() {
            @Override
            protected net.fortuna.ical4j.model.Calendar doInBackground() throws IOException {
                GoogleAuthorization.Client client = GoogleAuthorization.client();
                return GoogleCalendarClient.fetch(GoogleAuthorization.accessToken(client), LocalDate.now());
            }

            @Override
            protected void done() {
                try {
                    net.fortuna.ical4j.model.Calendar calendar = get();
                    if (DataLookup.instance().lookup(Data.class) != data) {
                        message("GoogleCalendar.dataChanged");
                        return;
                    }
                    ICalendarImporter.ImportResult result =
                            ICalendarImporter.importCalendar(data, calendar, new Date(), false);
                    JOptionPane.showMessageDialog(WindowManager.getDefault().getMainWindow(),
                            MessageFormat.format(text("GoogleCalendar.result"),
                                    result.imported(), result.duplicates(), result.skipped()),
                            text("GoogleCalendar.title"), JOptionPane.INFORMATION_MESSAGE);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    error(ex);
                } catch (ExecutionException ex) {
                    error(ex.getCause());
                } finally {
                    BUSY.set(false);
                }
            }
        });
    }

    private static void run(SwingWorker<?, ?> worker) {
        if (!BUSY.compareAndSet(false, true)) {
            message("GoogleCalendar.busy");
            return;
        }
        worker.execute();
    }

    private static void message(String key) {
        JOptionPane.showMessageDialog(WindowManager.getDefault().getMainWindow(),
                text(key), text("GoogleCalendar.title"), JOptionPane.INFORMATION_MESSAGE);
    }

    private static void error(Throwable ex) {
        LOG.log(Level.WARNING, "Google Calendar operation failed: {0}", ex.getMessage());
        JOptionPane.showMessageDialog(WindowManager.getDefault().getMainWindow(),
                MessageFormat.format(text("GoogleCalendar.error"), ex.getMessage()),
                text("GoogleCalendar.title"), JOptionPane.ERROR_MESSAGE);
    }

    static String text(String key) {
        return NbBundle.getMessage(GoogleCalendarActions.class, key);
    }

    private GoogleCalendarActions() {
    }
}
