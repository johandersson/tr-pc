package au.com.trgtd.tr.calendar.ical4j.impl;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;
import org.junit.Test;
import static org.junit.Assert.*;
import tr.model.Data;
import tr.model.DataLookup;
import tr.model.action.Action;
import tr.model.action.ActionStateScheduled;
import tr.model.action.ImportedCalendarOccurrences;
import tr.model.action.ImportedCalendarOccurrences.Occurrence;

public class ImportedCalendarOccurrencesTest {
    private static Date date(String value) {
        return Date.from(Instant.parse(value));
    }

    private static Action importSeries(String events) throws Exception {
        Data data = new Data();
        String ics = "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//Test//EN\r\n"
                + events.replace("\n", "\r\n") + "END:VCALENDAR\r\n";
        assertEquals(1, ICalendarImporter.importCalendar(data,
                new ByteArrayInputStream(ics.getBytes(StandardCharsets.UTF_8)),
                date("2026-03-01T00:00:00Z")).imported());
        return data.getRootActions().getChildren(Action.class).get(0);
    }

    @Test
    public void expandsRulesExceptionsMovesAndDoneSeriesThroughLookup() throws Exception {
        Action action = importSeries("""
                BEGIN:VEVENT
                UID:series@test
                DTSTART;TZID=Europe/Stockholm:20260327T100000
                DTEND;TZID=Europe/Stockholm:20260327T110000
                RRULE:FREQ=DAILY;COUNT=5
                EXDATE;TZID=Europe/Stockholm:20260328T100000
                RDATE;TZID=Europe/Stockholm:20260403T100000
                SUMMARY:Original
                END:VEVENT
                BEGIN:VEVENT
                UID:series@test
                RECURRENCE-ID;TZID=Europe/Stockholm:20260329T100000
                DTSTART;TZID=Europe/Stockholm:20260402T120000
                DTEND;TZID=Europe/Stockholm:20260402T130000
                SUMMARY:Moved
                END:VEVENT
                BEGIN:VEVENT
                UID:series@test
                RECURRENCE-ID;TZID=Europe/Stockholm:20260330T100000
                STATUS:CANCELLED
                END:VEVENT
                """);
        assertTrue(ImportedCalendarOccurrences.isSeries(action));
        List<Occurrence> occurrences = ImportedCalendarOccurrences.between(action,
                date("2026-03-27T09:30:00Z"), date("2026-04-04T00:00:00Z"));
        assertEquals(4, occurrences.size());
        assertEquals(date("2026-03-27T09:00:00Z"), occurrences.get(0).start());
        assertEquals(date("2026-03-31T08:00:00Z"), occurrences.get(1).start());
        assertEquals(date("2026-04-02T10:00:00Z"), occurrences.get(2).start());
        assertEquals("Moved", occurrences.get(2).description());
        assertEquals("series@test|" + date("2026-03-29T08:00:00Z").getTime(),
                occurrences.get(2).identity());
        assertEquals(date("2026-04-03T08:00:00Z"), occurrences.get(3).start());
        assertFalse(occurrences.get(0).allDay());
        assertNotNull(action.getRecurrence());
        assertTrue(ImportedCalendarOccurrences.between(action, date("2026-03-27T10:00:00Z"),
                date("2026-03-31T08:00:00Z")).isEmpty());
    }

    @Test
    public void completionGeneratesOneNextActionUntilSeriesEnds() throws Exception {
        Data original = DataLookup.instance().lookup(Data.class);
        Data data = new Data();
        DataLookup.instance().setData(data);
        try {
            String ics = """
                    BEGIN:VCALENDAR
                    VERSION:2.0
                    BEGIN:VEVENT
                    UID:completion@test
                    DTSTART;TZID=Europe/Stockholm:20260327T100000
                    DTEND;TZID=Europe/Stockholm:20260327T110000
                    RRULE:FREQ=DAILY;COUNT=4
                    EXDATE;TZID=Europe/Stockholm:20260328T100000
                    SUMMARY:Recurring
                    END:VEVENT
                    END:VCALENDAR
                    """;
            ICalendarImporter.importCalendar(data, new ByteArrayInputStream(ics.getBytes(StandardCharsets.UTF_8)),
                    date("2026-03-01T00:00:00Z"));
            Action first = data.getRootActions().getChildren(Action.class).get(0);
            var recurrence = first.getRecurrence();
            assertNotNull(recurrence);
            first.setDone(true);
            var actions = data.getRootActions().getChildren(Action.class);
            assertEquals(2, actions.size());
            Action second = actions.get(1);
            assertSame(recurrence, second.getRecurrence());
            assertEquals(date("2026-03-29T08:00:00Z"), ((ActionStateScheduled) second.getState()).getDate());
            assertEquals(2, ImportedCalendarOccurrences.between(second,
                    date("2026-03-01T00:00:00Z"), date("2026-04-01T00:00:00Z")).size());
            second.setDone(true);
            Action third = data.getRootActions().getChildren(Action.class).get(2);
            assertEquals(date("2026-03-30T08:00:00Z"), ((ActionStateScheduled) third.getState()).getDate());
            third.setDone(true);
            assertEquals(3, data.getRootActions().getChildren(Action.class).size());
            assertTrue(data.getRootActions().getChildren(Action.class).stream().allMatch(Action::isDone));
        } finally {
            DataLookup.instance().setData(original);
        }
    }

    @Test
    public void projectsMultidayAllDayAndOverrideWithExclusiveEndAcrossDst() throws Exception {
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
            Action action = importSeries("""
                    BEGIN:VEVENT
                    UID:days@test
                    DTSTART;VALUE=DATE:20260307
                    DTEND;VALUE=DATE:20260309
                    RRULE:FREQ=WEEKLY;COUNT=2
                    SUMMARY:Days
                    END:VEVENT
                    BEGIN:VEVENT
                    UID:days@test
                    RECURRENCE-ID;VALUE=DATE:20260314
                    DTSTART;VALUE=DATE:20260315
                    DTEND;VALUE=DATE:20260317
                    SUMMARY:Moved days
                    END:VEVENT
                    """);
            ZoneId zone = ZoneId.systemDefault();
            Date from = Date.from(LocalDate.of(2026, 3, 8).atStartOfDay(zone).toInstant());
            Date to = Date.from(LocalDate.of(2026, 3, 17).atStartOfDay(zone).toInstant());
            var occurrences = ImportedCalendarOccurrences.between(action, from, to);
            assertEquals(2, occurrences.size());
            assertTrue(occurrences.get(0).allDay());
            assertTrue(occurrences.get(1).allDay());
            assertEquals(LocalDate.of(2026, 3, 7), occurrences.get(0).start().toInstant().atZone(zone).toLocalDate());
            assertEquals(LocalDate.of(2026, 3, 9), occurrences.get(0).end().toInstant().atZone(zone).toLocalDate());
            assertEquals(LocalDate.of(2026, 3, 17), occurrences.get(1).end().toInstant().atZone(zone).toLocalDate());
            assertTrue(ImportedCalendarOccurrences.between(action, to,
                    Date.from(LocalDate.of(2026, 3, 18).atStartOfDay(zone).toInstant())).isEmpty());
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    public void serializedDefinitionIsRetainedAndOrdinaryActionsAreNotSeries() throws Exception {
        Action action = importSeries("""
                BEGIN:VEVENT
                UID:stored@test
                DTSTART:20260327T100000Z
                DTEND:20260327T110000Z
                RRULE:FREQ=MONTHLY;COUNT=3;BYDAY=-1FR
                END:VEVENT
                """);
        String raw = ((ActionStateScheduled) action.getState()).getImportedCalendarSeries();
        Action restored = new Action(new Data());
        ActionStateScheduled state = new ActionStateScheduled();
        state.setImportedCalendarSeries(raw);
        restored.setState(state);
        assertTrue(ImportedCalendarOccurrences.isSeries(restored));
        assertEquals(3, ImportedCalendarOccurrences.between(restored,
                date("2026-03-01T00:00:00Z"), date("2026-06-01T00:00:00Z")).size());
        assertFalse(ImportedCalendarOccurrences.isSeries(new Action(new Data())));
    }
}
