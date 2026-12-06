package tr.model.action;

import java.util.Date;
import java.util.List;
import org.openide.util.Lookup;

/** Projection of imported calendar series. Intervals are half-open. */
public final class ImportedCalendarOccurrences {
    private ImportedCalendarOccurrences() {
    }

    public static boolean isSeries(Action action) {
        return Lookup.getDefault().lookupAll(Provider.class).stream()
                .anyMatch(provider -> provider.isSeries(action));
    }

    /** Returns occurrences overlapping [from, to), including for completed actions. */
    public static List<Occurrence> between(Action action, Date from, Date to) {
        if (from == null || to == null || !from.before(to)) {
            return List.of();
        }
        for (Provider provider : Lookup.getDefault().lookupAll(Provider.class)) {
            if (provider.isSeries(action)) {
                return provider.between(action, from, to);
            }
        }
        return List.of();
    }

    /** All-day start/end are local midnights; end is exclusive. */
    public record Occurrence(Date start, Date end, String description, String identity,
            boolean allDay) {
    }

    public interface Provider {
        boolean isSeries(Action action);
        List<Occurrence> between(Action action, Date from, Date to);
    }
}
