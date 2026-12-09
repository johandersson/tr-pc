/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.find;

import au.com.trgtd.tr.find.ui.FoundItems;
import au.com.trgtd.tr.find.ui.FoundItem;
import au.com.trgtd.tr.util.Observer;
import java.lang.ref.Reference;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import org.junit.Test;
import tr.model.Data;
import tr.model.DataLookup;
import tr.model.action.Action;
import static org.junit.Assert.*;

public class SearchPerformanceTest {
    @Test(timeout = 15_000)
    public void supersededSearchCannotPublishOverNewerResultsAndNotificationsUseEdt() throws Exception {
        Data original = DataLookup.instance().lookup(Data.class);
        CountDownLatch oldReadyToPublish = new CountDownLatch(1);
        CountDownLatch releaseOldSearch = new CountDownLatch(1);
        FindProcess old = null;
        try {
            Data data = new Data();
            FoundItems found = new FoundItems() {
                @Override
                public boolean completeSearch(long search, List<FoundItem> results) {
                    if ("slow-notes-search".equals(Thread.currentThread().getName())) {
                        oldReadyToPublish.countDown();
                        try {
                            assertTrue(releaseOldSearch.await(5, TimeUnit.SECONDS));
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                            throw new AssertionError(ex);
                        }
                    }
                    return super.completeSearch(search, results);
                }
            };
            Action older = new Action(data);
            older.setDescription("First task");
            older.setNotes("older");
            Action current = new Action(data);
            current.setDescription("Second task");
            current.setNotes("current");
            data.getRootActions().add(older);
            data.getRootActions().add(current);
            DataLookup.instance().setData(data);
            AtomicBoolean offEdt = new AtomicBoolean();
            Observer observer = (observable, argument) -> {
                if (!SwingUtilities.isEventDispatchThread()) {
                    offEdt.set(true);
                }
            };
            found.addObserver(observer);
            old = new FindProcess(found, "older", DoneState.ANY);
            old.setName("slow-notes-search");
            AtomicReference<Throwable> failure = new AtomicReference<>();
            old.setUncaughtExceptionHandler((thread, error) -> failure.set(error));
            old.start();
            assertTrue(oldReadyToPublish.await(5, TimeUnit.SECONDS));
            new FindProcess(found, "current", DoneState.ANY).run();
            releaseOldSearch.countDown();
            old.join(5_000);
            assertFalse("Superseded work must stop promptly", old.isAlive());
            assertNull("The older search must exit normally", failure.get());
            SwingUtilities.invokeAndWait(() -> {});
            assertEquals("current", found.getText());
            assertEquals(1, found.size());
            assertSame(current, found.getItems().get(0).action);
            assertFalse("Search result observers must run on the Swing event thread", offEdt.get());
            current.setNotes("replacement");
            new FindProcess(found, "replacement", DoneState.ANY).run();
            assertSame("Edited notes must be searchable immediately", current, found.getItems().get(0).action);
            new FindProcess(found, "current", DoneState.ANY).run();
            assertEquals("Do not retain a stale normalized-note cache", 0, found.size());
            Reference.reachabilityFence(observer);
        } finally {
            releaseOldSearch.countDown();
            if (old != null) {
                old.join(5_000);
            }
            DataLookup.instance().setData(original);
        }
    }

    @Test(timeout = 30_000)
    public void searchingThousandsOfLongNotesPublishesResultsInBatches() throws Exception {
        Data original = DataLookup.instance().lookup(Data.class);
        try {
            Data data = new Data();
            String prefix = "A large amount of searchable reference text. ".repeat(190);
            for (int i = 0; i < 5_000; i++) {
                Action action = new Action(data);
                action.setDescription("Task " + i);
                action.setNotes(prefix + " [b]BRASS[/b] lantern " + i);
                data.getRootActions().add(action);
            }
            DataLookup.instance().setData(data);
            new FindProcess(new FoundItems(), "not present anywhere", DoneState.ANY).run();
            FoundItems found = new FoundItems();
            AtomicInteger updates = new AtomicInteger();
            Observer observer = (observable, argument) -> {
                updates.incrementAndGet();
                // FoundChildren obtains this complete snapshot on every update.
                found.getItems();
            };
            found.addObserver(observer);
            long start = System.nanoTime();
            new FindProcess(found, "brass lantern", DoneState.ANY).run();
            SwingUtilities.invokeAndWait(() -> {});
            Reference.reachabilityFence(observer);
            long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            System.out.println("Search benchmark: 5,000 long notes, "
                    + (long) prefix.length() * 5_000 + " characters, "
                    + elapsedMillis + " ms, " + updates.get() + " observer updates");
            assertEquals(5_000, found.size());
            assertTrue(found.getItems().stream().allMatch(item -> item.notesMatch));
            assertTrue("Result publication must not rebuild the UI once per hit: " + updates.get(),
                    updates.get() <= 2);
            assertTrue("The warmed full scan and publication should finish within 3 seconds: " + elapsedMillis,
                    elapsedMillis < 3_000);
        } finally {
            DataLookup.instance().setData(original);
        }
    }
}
