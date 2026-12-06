/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.calendar.ical4j.impl;

import com.eclipsesource.json.Json;
import com.eclipsesource.json.JsonArray;
import com.eclipsesource.json.JsonObject;
import com.eclipsesource.json.JsonValue;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fortuna.ical4j.model.DateTime;
import net.fortuna.ical4j.model.component.VEvent;
import net.fortuna.ical4j.model.property.Description;
import net.fortuna.ical4j.model.property.Location;
import net.fortuna.ical4j.model.property.RecurrenceId;
import net.fortuna.ical4j.model.property.Uid;

final class GoogleCalendarClient {
    private static final String API_URL = "https://www.googleapis.com/calendar/v3/";

    record CalendarInfo(String id, String name, boolean primary) {
    }

    static List<CalendarInfo> calendars(String accessToken) throws IOException {
        return calendars(url -> get(url, accessToken));
    }

    static List<CalendarInfo> calendars(PageFetcher fetcher) throws IOException {
        String base = API_URL + "users/me/calendarList?maxResults=250&minAccessRole=reader&showHidden=true";
        List<CalendarInfo> calendars = new ArrayList<>();
        Set<String> pageTokens = new HashSet<>();
        String token = null;
        do {
            JsonObject response = fetcher.get(base + (token == null ? "" : "&pageToken=" + encode(token)));
            JsonValue items = response.get("items");
            if (items == null && !"calendar#calendarList".equals(response.getString("kind", ""))) {
                throw new IOException("Google returned an invalid calendar list.");
            }
            if (items != null) {
                if (!items.isArray()) {
                    throw new IOException("Google returned an invalid calendar list.");
                }
                try {
                    for (JsonValue item : items.asArray()) {
                        JsonObject calendar = item.asObject();
                        String id = calendar.getString("id", "");
                        if (id.isBlank()) {
                            throw new IOException("Google returned a calendar without an ID.");
                        }
                        String name = calendar.getString("summaryOverride", calendar.getString("summary", id));
                        calendars.add(new CalendarInfo(id, name.isBlank() ? id : name,
                                calendar.getBoolean("primary", false)));
                    }
                } catch (IllegalArgumentException | UnsupportedOperationException ex) {
                    throw new IOException("Google returned an invalid calendar list.", ex);
                }
            }
            token = nextPageToken(response, pageTokens);
        } while (token != null);
        return calendars;
    }

    static net.fortuna.ical4j.model.Calendar fetch(String accessToken,
            List<CalendarInfo> calendars, LocalDate today)
            throws IOException {
        return fetch(calendars, today, url -> get(url, accessToken));
    }

    static net.fortuna.ical4j.model.Calendar fetch(List<CalendarInfo> calendars,
            LocalDate today, PageFetcher fetcher) throws IOException {
        net.fortuna.ical4j.model.Calendar result = new net.fortuna.ical4j.model.Calendar();
        for (CalendarInfo calendar : calendars) {
            result.getComponents().addAll(fetch(calendar.id(), today, fetcher).getComponents());
        }
        return result;
    }

    interface PageFetcher {
        JsonObject get(String url) throws IOException;
    }

    static net.fortuna.ical4j.model.Calendar fetch(String calendarId, LocalDate today, PageFetcher fetcher)
            throws IOException {
        ZonedDateTime start = today.atStartOfDay(ZoneId.systemDefault());
        String base = API_URL + "calendars/" + encode(calendarId).replace("+", "%20")
                + "/events?singleEvents=true&showDeleted=false&orderBy=startTime&maxResults=2500"
                + "&timeMin=" + encode(DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(start))
                + "&timeMax=" + encode(DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(start.plusYears(1)));
        net.fortuna.ical4j.model.Calendar result = new net.fortuna.ical4j.model.Calendar();
        Set<String> pageTokens = new HashSet<>();
        String token = null;
        do {
            String url = base + (token == null ? "" : "&pageToken=" + encode(token));
            JsonObject response = fetcher.get(url);
            JsonValue items = response.get("items");
            if (items == null && !"calendar#events".equals(response.getString("kind", ""))) {
                throw new IOException("Google returned an invalid calendar response.");
            }
            if (items != null) {
                if (!items.isArray()) {
                    throw new IOException("Google returned an invalid calendar response.");
                }
                addEvents(result, items.asArray());
            }
            token = nextPageToken(response, pageTokens);
        } while (token != null);
        return result;
    }

    private static String nextPageToken(JsonObject response, Set<String> pageTokens) throws IOException {
        String token = response.getString("nextPageToken", null);
        if (token != null && (token.isEmpty() || !pageTokens.add(token))) {
            throw new IOException("Google returned an invalid calendar page token.");
        }
        return token;
    }

    private static JsonObject get(String url, String accessToken) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) URI.create(url).toURL().openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Authorization", "Bearer " + accessToken);
        try {
            int status = connection.getResponseCode();
            if (status != 200) {
                throw new IOException("Google Calendar request failed (HTTP " + status + ").");
            }
            try (InputStream input = connection.getInputStream()) {
                return Json.parse(new InputStreamReader(input, StandardCharsets.UTF_8)).asObject();
            } catch (IllegalArgumentException | UnsupportedOperationException ex) {
                throw new IOException("Google returned an invalid calendar response.", ex);
            }
        } finally {
            connection.disconnect();
        }
    }

    static void addEvents(net.fortuna.ical4j.model.Calendar calendar, JsonArray items)
            throws IOException {
        try {
            for (JsonValue item : items) {
                JsonObject event = item.asObject();
                if ("cancelled".equals(event.getString("status", ""))) {
                    continue;
                }
                String id = event.getString("iCalUID", "");
                if (id.isEmpty()) {
                    id = event.getString("recurringEventId", event.getString("id", ""));
                }
                if (id.isEmpty()) {
                    throw new IOException("Google returned an event without an ID.");
                }
                net.fortuna.ical4j.model.Date start = eventDate(event.get("start"));
                net.fortuna.ical4j.model.Date end = eventDate(event.get("end"));
                VEvent converted = new VEvent(start, end, event.getString("summary", "Imported calendar event"));
                converted.getProperties().add(new Uid(id));
                String description = event.getString("description", "");
                if (!description.isEmpty()) {
                    converted.getProperties().add(new Description(description));
                }
                String location = event.getString("location", "");
                if (!location.isEmpty()) {
                    converted.getProperties().add(new Location(location));
                }
                if (event.get("recurringEventId") != null) {
                    converted.getProperties().add(new RecurrenceId(eventDate(event.get("originalStartTime"))));
                }
                calendar.getComponents().add(converted);
            }
        } catch (IllegalArgumentException | UnsupportedOperationException | NullPointerException ex) {
            throw new IOException("Google returned an invalid calendar event.", ex);
        }
    }

    private static net.fortuna.ical4j.model.Date eventDate(JsonValue value) throws IOException {
        if (value == null || !value.isObject()) {
            throw new IOException("Google returned an event without a date.");
        }
        JsonObject object = value.asObject();
        String date = object.getString("date", null);
        String dateTime = object.getString("dateTime", null);
        try {
            if (date != null) {
                return new net.fortuna.ical4j.model.Date(
                        LocalDate.parse(date).format(DateTimeFormatter.BASIC_ISO_DATE));
            }
            if (dateTime != null) {
                java.time.Instant instant;
                try {
                    instant = OffsetDateTime.parse(dateTime).toInstant();
                } catch (DateTimeParseException ex) {
                    String zone = object.getString("timeZone", "");
                    if (zone.isEmpty()) {
                        throw ex;
                    }
                    instant = LocalDateTime.parse(dateTime).atZone(ZoneId.of(zone)).toInstant();
                }
                DateTime result = new DateTime(java.util.Date.from(instant));
                result.setUtc(true);
                return result;
            }
        } catch (java.time.DateTimeException | ParseException ex) {
            throw new IOException("Google returned an invalid event date.", ex);
        }
        throw new IOException("Google returned an event without a date.");
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private GoogleCalendarClient() {
    }
}
