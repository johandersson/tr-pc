/*
 * Copyright (C) 2026 Johan Andersson
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.datastore.xstream;

import au.com.trgtd.tr.datastore.DataStore;
import java.awt.EventQueue;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.UIManager;
import org.openide.awt.Notification;
import org.openide.awt.NotificationDisplayer;
import org.openide.util.NbBundle;

/** Keeps one non-modal save warning visible until saving succeeds. */
public final class SaveFailureNotifier {

    private static final Logger LOG = Logger.getLogger(SaveFailureNotifier.class.getName());
    private static Notification notification;

    private SaveFailureNotifier() {
    }

    public static void failed(DataStore store, Exception failure) {
        LOG.log(Level.SEVERE, "Could not save data to " + store.getPath(), failure);
        String details = NbBundle.getMessage(SaveFailureNotifier.class, "save.failure.message",
                store.getPath(), failure.getLocalizedMessage());
        EventQueue.invokeLater(() -> {
            if (notification != null) {
                notification.clear();
            }
            notification = NotificationDisplayer.getDefault().notify(
                    NbBundle.getMessage(SaveFailureNotifier.class, "save.failure.title"),
                    UIManager.getIcon("OptionPane.errorIcon"), details, null,
                    NotificationDisplayer.Priority.HIGH, NotificationDisplayer.Category.ERROR);
        });
    }

    public static void saved() {
        EventQueue.invokeLater(() -> {
            if (notification != null) {
                notification.clear();
                notification = null;
            }
        });
    }
}
