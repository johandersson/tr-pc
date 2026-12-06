package au.com.trgtd.tr.view.overview.dashboard;

import java.util.Date;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import tr.model.action.Action;
import tr.model.action.ImportedCalendarOccurrences.Occurrence;
import tr.model.action.ImportedCalendarOccurrences.Provider;

public class TestOccurrencesProvider implements Provider {
    static final Map<Action, List<Occurrence>> SERIES = new IdentityHashMap<>();

    @Override
    public boolean isSeries(Action action) {
        return SERIES.containsKey(action);
    }

    @Override
    public List<Occurrence> between(Action action, Date from, Date to) {
        return SERIES.get(action).stream()
                .filter(o -> o.start().before(to) && o.end().after(from))
                .toList();
    }
}
