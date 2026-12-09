package au.com.trgtd.tr.calendar.ical4j.impl;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fortuna.ical4j.data.ParserException;
import net.fortuna.ical4j.model.Component;
import net.fortuna.ical4j.model.ComponentList;
import net.fortuna.ical4j.model.DateTime;
import net.fortuna.ical4j.model.Parameter;
import net.fortuna.ical4j.model.Period;
import net.fortuna.ical4j.model.Property;
import net.fortuna.ical4j.model.component.VEvent;
import net.fortuna.ical4j.model.property.RDate;
import net.fortuna.ical4j.util.TimeZones;
import tr.model.action.Action;
import tr.model.action.ActionStateScheduled;
import tr.model.action.ImportedCalendarOccurrences.Occurrence;
import tr.model.action.ImportedCalendarOccurrences.Provider;

public final class ImportedCalendarOccurrencesProvider implements Provider {
    @Override
    public boolean isSeries(Action action) {
        return action != null && action.getState() instanceof ActionStateScheduled state
                && state.getImportedCalendarSeries() != null;
    }

    @Override
    public List<Occurrence> between(Action action, Date from, Date to) {
        if (!isSeries(action) || from == null || to == null || !from.before(to)) {
            return List.of();
        }
        String raw = ((ActionStateScheduled) action.getState()).getImportedCalendarSeries();
        try {
            List<Occurrence> occurrences = expand(ICalendarImporter.readCalendar(
                    new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8))), from, to);
            Date scheduled = ((ActionStateScheduled) action.getState()).getDate();
            return action.getRecurrence() != null && scheduled != null
                    ? occurrences.stream().filter(occurrence -> !occurrence.start().before(scheduled)).toList()
                    : occurrences;
        } catch (IOException | ParserException ex) {
            throw new IllegalStateException("Cannot parse imported calendar series", ex);
        }
    }

    static void validateOverrides(ComponentList components) {
        for (Object item : components) {
            if (item instanceof VEvent event && event.getRecurrenceId() != null
                    && event.getRecurrenceId().getParameter(Parameter.RANGE) != null) {
                throw new IllegalArgumentException("RECURRENCE-ID RANGE overrides are not supported");
            }
        }
    }

    static List<Occurrence> expand(net.fortuna.ical4j.model.Calendar calendar, Date from, Date to) {
        ComponentList events = calendar.getComponents(Component.VEVENT);
        validateOverrides(events);
        VEvent master = null;
        Set<Long> overridden = new HashSet<>();
        for (Object item : events) {
            VEvent event = (VEvent) item;
            if (event.getRecurrenceId() == null) {
                master = event;
            } else {
                overridden.add(event.getRecurrenceId().getDate().getTime());
            }
        }
        if (master == null || master.getStartDate() == null) {
            throw new IllegalStateException("Imported calendar series has no master event");
        }
        List<Occurrence> result = new ArrayList<>();
        boolean allDay = !(master.getStartDate().getDate() instanceof DateTime);
        long duration = duration(master, allDay);
        long lookback = duration + 2 * 86400000L;
        for (Object item : master.getProperties(Property.RDATE)) {
            RDate rdate = (RDate) item;
            if (rdate.getPeriods() != null) {
                for (Object value : rdate.getPeriods()) {
                    Period period = (Period) value;
                    lookback = Math.max(lookback,
                            period.getEnd().getTime() - period.getStart().getTime() + 2 * 86400000L);
                }
            }
        }
        long startMillis = from.getTime() < Long.MIN_VALUE + lookback
                ? Long.MIN_VALUE : from.getTime() - lookback;
        long endMillis = to.getTime() > Long.MAX_VALUE - 2 * 86400000L
                ? Long.MAX_VALUE : to.getTime() + 2 * 86400000L;
        Period range = new Period(new DateTime(new Date(startMillis)), new DateTime(new Date(endMillis)));
        String uid = master.getUid() == null ? "" : master.getUid().getValue();
        for (Object item : master.calculateRecurrenceSet(range)) {
            Period period = (Period) item;
            if (!overridden.contains(period.getStart().getTime())) {
                add(result, master, master, uid, period.getStart(), period.getEnd(), from, to);
            }
        }
        for (Object item : events) {
            VEvent event = (VEvent) item;
            if (event.getRecurrenceId() == null || event.getStartDate() == null
                    || (event.getStatus() != null
                    && "CANCELLED".equalsIgnoreCase(event.getStatus().getValue()))) {
                continue;
            }
            Date start = event.getStartDate().getDate();
            boolean overrideAllDay = !(start instanceof DateTime);
            Date end = new Date(start.getTime() + duration(event, overrideAllDay));
            add(result, event, master, uid, start, end, from, to);
        }
        result.sort(Comparator.comparing(Occurrence::start).thenComparing(Occurrence::identity));
        return result;
    }

    private static long duration(VEvent event, boolean allDay) {
        Date start = event.getStartDate().getDate();
        var end = event.getEndDate(true);
        long duration = end == null || end.getDate() == null ? 0 : end.getDate().getTime() - start.getTime();
        return duration > 0 ? duration : allDay ? 86400000L : 15 * 60000L;
    }

    private static void add(List<Occurrence> result, VEvent event, VEvent master, String uid,
            Date rawStart, Date rawEnd, Date from, Date to) {
        boolean allDay = !(event.getStartDate().getDate() instanceof DateTime);
        Date start = allDay ? localDate(rawStart) : new Date(rawStart.getTime());
        Date end = allDay ? localDate(rawEnd) : new Date(rawEnd.getTime());
        if (!end.after(start)) {
            end = new Date(start.getTime() + duration(event, allDay));
        }
        if (!start.before(to) || !end.after(from)) {
            return;
        }
        String description = event.getSummary() != null ? event.getSummary().getValue()
                : master.getSummary() != null ? master.getSummary().getValue() : "Imported calendar event";
        long identity = event.getRecurrenceId() == null ? rawStart.getTime()
                : event.getRecurrenceId().getDate().getTime();
        result.add(new Occurrence(start, end, description, uid + "|" + identity, allDay));
    }

    static Date localDate(Date value) {
        Calendar source = Calendar.getInstance(TimeZones.getDateTimeZone());
        source.setTime(value);
        Calendar local = Calendar.getInstance();
        local.clear();
        local.set(source.get(Calendar.YEAR), source.get(Calendar.MONTH), source.get(Calendar.DAY_OF_MONTH));
        return local.getTime();
    }
}
