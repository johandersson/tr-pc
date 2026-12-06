/*
 * ThinkingRock, a project management tool for Personal Computers.
 * Copyright (C) 2026 Johan Andersson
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
package au.com.trgtd.tr.view.cal;

import au.com.trgtd.tr.cal.ctlr.DateCtlr;
import au.com.trgtd.tr.cal.ctlr.WeekPanelCtlr;
import au.com.trgtd.tr.cal.model.CalEvent;
import au.com.trgtd.tr.cal.model.Day;
import au.com.trgtd.tr.cal.view.MonthPanel;
import au.com.trgtd.tr.cal.view.YearPanel;
import java.awt.Color;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Map;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.*;

public class CalendarVisibilityTest {

    @Test
    public void hiddenMonthDoesNotRebuildAndRefreshesWhenShownAgain() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DateCtlr dates = new DateCtlr();
            CountingModel model = new CountingModel();
            verifyVisibility(new MonthPanel(dates, model, date -> {}), dates, model);
        });
    }

    @Test
    public void hiddenYearDoesNotRebuildAndRefreshesWhenShownAgain() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DateCtlr dates = new DateCtlr();
            CountingModel model = new CountingModel();
            verifyVisibility(new YearPanel(dates, model, date -> {}, date -> {}, Color.WHITE),
                    dates, model);
        });
    }

    @Test
    public void hiddenWeekDoesNotQueryEventsAndRefreshesWhenShownAgain() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DateCtlr dates = new DateCtlr();
            CountingModel model = new CountingModel();
            verifyVisibility(new WeekPanelCtlr(model, dates, 0, 23).getWeekPanel(), dates, model);
        });
    }

    @Test
    public void monthAndYearRequestTheDisplayedDateRange() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DateCtlr dates = new DateCtlr();
            dates.setDate(date(2041, 5, 15));
            CountingModel month = new CountingModel();
            new MonthPanel(dates, month, day -> {});
            assertTrue(month.from.compareTo(date(2041, 5, 1)) <= 0);
            assertTrue(month.to.compareTo(date(2041, 5, 31)) > 0);

            CountingModel year = new CountingModel();
            new YearPanel(dates, year, day -> {}, week -> {}, Color.WHITE);
            assertEquals(date(2041, 1, 1), year.from);
            assertEquals(date(2042, 1, 1), year.to);
        });
    }

    private static Date date(int year, int month, int day) {
        return Date.from(LocalDate.of(year, month, day)
                .atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    private static void verifyVisibility(JPanel panel, DateCtlr dates, CountingModel model) {
        int initial = model.queries;
        panel.addNotify();
        try {
            assertTrue(panel.isShowing());
            assertTrue(model.queries > initial);
            int shown = model.queries;
            dates.fireChange();
            assertTrue(model.queries > shown);

            panel.setVisible(false);
            int hidden = model.queries;
            dates.fireChange();
            dates.setDate(dates.getDay().addDays(8).getDate());
            assertEquals("Hidden views must perform zero event queries", hidden, model.queries);

            panel.setVisible(true);
            assertTrue("Reopened views must refresh", model.queries > hidden);
        } finally {
            panel.removeNotify();
        }
        int removed = model.queries;
        dates.fireChange();
        assertEquals("Removed views must remain detached", removed, model.queries);
    }

    private static class CountingModel extends CalModelImp {
        private int queries;
        private Date from;
        private Date to;

        @Override
        public Map<Date, List<CalEvent>> getEventsMap() {
            queries++;
            return Map.of();
        }

        @Override
        public Map<Date, List<CalEvent>> getEventsMap(Date from, Date to) {
            queries++;
            this.from = from;
            this.to = to;
            return Map.of();
        }

        @Override
        public List<CalEvent> getEventsScheduledTime(Day day) {
            queries++;
            return List.of();
        }

        @Override
        public List<CalEvent> getEventsScheduledAllDay(Day day) {
            queries++;
            return List.of();
        }
    }
}
