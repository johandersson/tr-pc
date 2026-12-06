/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.calendar.ical4j.impl;

import com.eclipsesource.json.Json;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;
import tr.model.Data;
import tr.model.action.Action;
import tr.model.action.ActionStateScheduled;

public class GoogleCalendarClientTest {
    @Test
    public void importsPagedEventsAndOnlyNextRecurringInstance() throws Exception {
        List<String> urls = new ArrayList<>();
        var calendar = GoogleCalendarClient.fetch("primary", LocalDate.of(2026, 11, 5), url -> {
            urls.add(url);
            if (urls.size() == 1) {
                return Json.parse("""
                    {"nextPageToken":"next+page","items":[
                      {"id":"one","iCalUID":"one@example.test","summary":"One-off",
                       "start":{"dateTime":"2026-11-06T09:00:00+01:00"},
                       "end":{"dateTime":"2026-11-06T10:00:00+01:00"}},
                      {"id":"series_1","recurringEventId":"series","iCalUID":"series@example.test",
                       "originalStartTime":{"dateTime":"2026-11-07T10:00:00Z"},
                       "start":{"dateTime":"2026-11-07T11:00:00Z"},
                       "end":{"dateTime":"2026-11-07T11:30:00Z"},"summary":"Moved"}
                    ]}
                    """).asObject();
            }
            return Json.parse("""
                {"items":[
                  {"id":"series_2","recurringEventId":"series","iCalUID":"series@example.test",
                   "originalStartTime":{"dateTime":"2026-11-14T10:00:00Z"},
                   "start":{"dateTime":"2026-11-14T10:00:00Z"},
                   "end":{"dateTime":"2026-11-14T10:30:00Z"},"summary":"Later"},
                  {"id":"all-day","iCalUID":"all-day@example.test","summary":"Holiday",
                   "start":{"date":"2026-11-08"},"end":{"date":"2026-11-09"}},
                  {"id":"deleted","status":"cancelled"}
                ]}
                """).asObject();
        });
        assertEquals(2, urls.size());
        assertTrue(urls.get(0).contains("singleEvents=true"));
        assertTrue(urls.get(1).contains("pageToken=next%2Bpage"));
        String query = URLDecoder.decode(URI.create(urls.get(0)).getRawQuery(), StandardCharsets.UTF_8);
        OffsetDateTime start = LocalDate.of(2026, 11, 5).atStartOfDay(ZoneId.systemDefault()).toOffsetDateTime();
        OffsetDateTime end = LocalDate.of(2027, 11, 5).atStartOfDay(ZoneId.systemDefault()).toOffsetDateTime();
        assertTrue(query.contains("timeMin=" + DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(start)));
        assertTrue(query.contains("timeMax=" + DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(end)));
        Data data = new Data();
        Date now = Date.from(Instant.parse("2026-11-05T12:00:00Z"));
        var first = ICalendarImporter.importCalendar(data, calendar, now, false);
        assertEquals(3, first.imported());
        assertEquals(3, ICalendarImporter.importCalendar(data, calendar, now, false).duplicates());
        List<Action> actions = data.getRootActions().getChildren(Action.class);
        Action moved = actions.stream().filter(a -> a.getDescription().equals("Moved")).findFirst().orElseThrow();
        assertEquals(Date.from(Instant.parse("2026-11-07T11:00:00Z")),
                ((ActionStateScheduled) moved.getState()).getDate());
        assertTrue(actions.stream().noneMatch(a -> a.getDescription().equals("Later")));
    }

    @Test
    public void rejectsRepeatedPageTokens() throws Exception {
        try {
            GoogleCalendarClient.fetch("primary", LocalDate.of(2026, 11, 5),
                    url -> Json.parse("{\"items\":[],\"nextPageToken\":\"same\"}").asObject());
            fail("Expected an error for repeated page tokens");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("page token"));
        }
    }

    @Test
    public void acceptsAnEmptyCalendarWithoutAnItemsField() throws Exception {
        var calendar = GoogleCalendarClient.fetch("primary", LocalDate.of(2026, 11, 5),
                url -> Json.parse("{\"kind\":\"calendar#events\"}").asObject());
        assertTrue(calendar.getComponents().isEmpty());
    }

    @Test
    public void convertsDateTimesWithAZoneInsteadOfAnOffset() throws Exception {
        var calendar = GoogleCalendarClient.fetch("primary", LocalDate.of(2026, 11, 5),
                url -> Json.parse("""
                    {"items":[{"id":"local","summary":"Local time",
                    "start":{"dateTime":"2026-11-06T10:00:00","timeZone":"Europe/Stockholm"},
                    "end":{"dateTime":"2026-11-06T11:00:00","timeZone":"Europe/Stockholm"}}]}
                    """).asObject());
        Data data = new Data();
        ICalendarImporter.importCalendar(data, calendar,
                Date.from(Instant.parse("2026-11-05T12:00:00Z")), false);
        ActionStateScheduled state = (ActionStateScheduled)
                data.getRootActions().getChildren(Action.class).get(0).getState();
        assertEquals(Date.from(Instant.parse("2026-11-06T09:00:00Z")), state.getDate());
    }

    @Test
    public void rejectsEventsWithoutDatesInsteadOfPartialImport() throws Exception {
        try {
            GoogleCalendarClient.fetch("primary", LocalDate.of(2026, 11, 5),
                    url -> Json.parse("{\"items\":[{\"id\":\"bad\"}]}").asObject());
            fail("Expected an error for missing date");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("date"));
        }
    }

    @Test
    public void listsAllCalendarPagesAndUsesDisplayNames() throws Exception {
        List<String> urls = new ArrayList<>();
        var calendars = GoogleCalendarClient.calendars(url -> {
            urls.add(url);
            return Json.parse(urls.size() == 1
                    ? "{\"nextPageToken\":\"next+page\",\"items\":[{\"id\":\"one\",\"summary\":\"Home\",\"primary\":true}]}"
                    : "{\"items\":[{\"id\":\"two\",\"summary\":\"Original\",\"summaryOverride\":\"Work\"}]}").asObject();
        });
        assertEquals(List.of(new GoogleCalendarClient.CalendarInfo("one", "Home", true),
                new GoogleCalendarClient.CalendarInfo("two", "Work", false)), calendars);
        assertTrue(urls.get(0).contains("minAccessRole=reader"));
        assertTrue(urls.get(0).contains("showHidden=true"));
        assertTrue(urls.get(1).contains("pageToken=next%2Bpage"));
    }

    @Test
    public void importsSelectedCalendarsAndAvoidsDuplicateEventsAcrossThem() throws Exception {
        List<String> urls = new ArrayList<>();
        var calendar = GoogleCalendarClient.fetch(List.of(
                new GoogleCalendarClient.CalendarInfo("a+b@example.test", "One", true),
                new GoogleCalendarClient.CalendarInfo("shared/id", "Two", false)),
                LocalDate.of(2026, 11, 5), url -> {
                    urls.add(url);
                    return Json.parse("""
                        {"items":[{"id":"one","iCalUID":"same@example.test","summary":"Shared event",
                        "start":{"dateTime":"2026-11-06T09:00:00Z"},
                        "end":{"dateTime":"2026-11-06T10:00:00Z"}}]}
                        """).asObject();
                });
        assertEquals(2, urls.size());
        assertTrue(urls.get(0).contains("/calendars/a%2Bb%40example.test/events?"));
        assertTrue(urls.get(1).contains("/calendars/shared%2Fid/events?"));
        Data data = new Data();
        var imported = ICalendarImporter.importCalendar(data, calendar,
                Date.from(Instant.parse("2026-11-05T12:00:00Z")), false);
        assertEquals(1, imported.imported());
        assertEquals(1, imported.duplicates());
    }

    @Test
    public void rejectsRepeatedCalendarListPages() throws Exception {
        try {
            GoogleCalendarClient.calendars(
                    url -> Json.parse("{\"items\":[],\"nextPageToken\":\"same\"}").asObject());
            fail("Expected an error for repeated page tokens");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("page token"));
        }
    }
}
