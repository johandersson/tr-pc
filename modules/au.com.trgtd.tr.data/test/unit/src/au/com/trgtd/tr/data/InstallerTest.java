/*
 * Copyright (C) 2026 Johan Andersson
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.data;

import au.com.trgtd.tr.datastore.AbstractDataStore;
import au.com.trgtd.tr.datastore.DataStore;
import au.com.trgtd.tr.datastore.DataStoreLookup;
import java.io.IOException;
import org.junit.After;
import org.junit.Test;
import tr.model.Data;
import tr.model.DataLookup;
import static org.junit.Assert.*;

public class InstallerTest {

    private final Data originalData = DataLookup.instance().lookup(Data.class);

    @After
    public void restoreDataLookup() {
        DataLookup.instance().setData(originalData);
    }

    @Test
    public void successfulExitSaveDoesNotPrompt() {
        TestStore store = new TestStore();
        assertTrue(Installer.saveBeforeClosing(store, failure -> {
            fail("A successful save must not prompt");
            return false;
        }));
        assertEquals(1, store.saves);
        assertFalse(store.hasChanged());
        assertFalse("Autosave must stay available if another module vetoes exit", store.stopped);
    }

    @Test
    public void failedExitSaveVetoesExitAndCanBeRetried() {
        TestStore store = new TestStore();
        store.failure = new IOException("Disk full");
        assertFalse(Installer.saveBeforeClosing(store, failure -> {
            assertSame(store.failure, failure);
            return false;
        }));
        assertTrue(store.hasChanged());
        assertFalse(store.stopped);

        store.failure = null;
        assertTrue(Installer.saveBeforeClosing(store, failure -> {
            fail("Retry succeeded");
            return false;
        }));
        assertEquals(2, store.saves);
        assertFalse(store.hasChanged());
    }

    @Test
    public void onlyExplicitDiscardAllowsExitAfterFailure() {
        TestStore store = new TestStore();
        store.failure = new IOException("Permission denied");
        assertTrue(Installer.saveBeforeClosing(store, failure -> true));
        assertTrue("Discard must not pretend that saving succeeded", store.hasChanged());
        assertEquals(1, store.saves);
    }

    @Test
    public void committedExitDoesNotRetryAnExplicitlyDiscardedSave() {
        DataStore originalStore = DataStoreLookup.instance().lookup(DataStore.class);
        TestStore store = new TestStore();
        store.failure = new IOException("Permission denied");
        try {
            DataStoreLookup.instance().setDataStore(store);
            assertTrue(Installer.saveBeforeClosing(store, failure -> true));
            new Installer().close();
            assertTrue(store.stopped);
            assertEquals("The irrevocable close phase must not save again", 1, store.saves);
        } finally {
            DataStoreLookup.instance().setDataStore(originalStore);
        }
    }

    @Test
    public void editsDuringSaveCannotBeSilentlyLostOnExit() {
        TestStore store = new TestStore();
        store.changeDuringSave = true;
        assertFalse(Installer.saveBeforeClosing(store, failure -> false));
        assertTrue(store.hasChanged());
    }

    @Test
    public void noLoadedDataNeedsNoExitSave() {
        TestStore store = new TestStore();
        store.setData(null);
        assertTrue(Installer.saveBeforeClosing(store, failure -> false));
        assertEquals(0, store.saves);
        assertTrue(Installer.saveBeforeClosing(null, failure -> false));
    }

    private static final class TestStore extends AbstractDataStore {
        private IOException failure;
        private int saves;
        private boolean stopped;
        private boolean changeDuringSave;

        TestStore() {
            setData(new Data());
            setChanged(true);
        }

        @Override
        public String getPath() {
            return "test.trx";
        }

        @Override
        public void setPath(String path) {
        }

        @Override
        public void load() {
        }

        @Override
        public void store() throws IOException {
            saves++;
            if (failure != null) {
                throw failure;
            }
            setChanged(changeDuringSave);
        }

        @Override
        public void startDaemon() {
        }

        @Override
        public void stopDaemon() {
            stopped = true;
        }
    }
}
