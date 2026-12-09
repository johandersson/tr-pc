/*
 * ThinkingRock, a project management tool for Personal Computers.
 * Copyright (C) 2006 Avente Pty Ltd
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
package au.com.trgtd.tr.find;

import au.com.trgtd.tr.find.ui.FoundItem;
import au.com.trgtd.tr.find.ui.FoundItems;
import au.com.trgtd.tr.services.Services;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import tr.model.action.ActionStateDelegated;
import tr.model.goals.ctrl.GoalCtrl;
import tr.model.goals.ctrl.GoalsCtrlLookup;

/**
 * Searches model items off the EDT and publishes the completed result set.
 *
 * @author Jeremy Moore
 */
public class FindProcess extends Thread {
    private final FoundItems items;
    private final String text;
    private final DoneState state;
    private final long search;
    private final TextMatcher matcher;
    private final List<FoundItem> results = new ArrayList<>();

    public FindProcess(FoundItems items, String text, DoneState state) {
        this.items = Objects.requireNonNull(items, "items");
        this.text = text == null ? "" : text.trim();
        this.state = Objects.requireNonNull(state, "state");
        search = items.beginSearch(this.text);
        matcher = new TextMatcher(this.text, this::stopped);
    }

    @Override
    public void run() {
        results.clear();
        if (text.isEmpty() || stopped()) {
            return;
        }
        find(Services.instance::getSingleActions, action -> new FoundItem(action, FoundItem.Group.SingleActions));
        find(Services.instance::getProjectActions, action -> new FoundItem(action, FoundItem.Group.Projects));
        find(Services.instance::getProjects, project -> new FoundItem(project, FoundItem.Group.Projects));
        if (!stopped()) {
            findGoals(GoalsCtrlLookup.getGoalsCtrl().getRootGoal());
        }
        find(Services.instance::getFutureActions, action -> new FoundItem(action, FoundItem.Group.Futures));
        find(Services.instance::getFutureProjects, project -> new FoundItem(project, FoundItem.Group.Futures));
        if (state != DoneState.DONE) {
            find(Services.instance::getThoughtsUnprocessed, FoundItem::new);
            find(Services.instance::getReferences, FoundItem::new);
            find(Services.instance::getSomedayMaybes, FoundItem::new);
        }
        if (!stopped()) {
            items.completeSearch(search, results);
        }
        results.clear();
    }

    private boolean stopped() {
        return isInterrupted() || !items.isCurrent(search);
    }

    private <T> void find(Supplier<? extends Iterable<T>> source, Function<T, FoundItem> factory) {
        if (stopped()) {
            return;
        }
        for (T value : source.get()) {
            if (stopped()) {
                return;
            }
            consider(factory.apply(value));
        }
    }

    private void findGoals(GoalCtrl parent) {
        for (GoalCtrl goal : parent.getSubgoals()) {
            if (stopped()) {
                return;
            }
            consider(new FoundItem(goal));
            findGoals(goal);
        }
    }

    private void consider(FoundItem item) {
        boolean done = item.type == FoundItem.Type.Goal ? item.goalCtrl.isAchieved() : item.isDone();
        if (state == DoneState.DONE && !done || state == DoneState.NOT_DONE && done) {
            return;
        }
        boolean ordinaryMatch = matcher.matches(item.toString(), false);
        if (!ordinaryMatch && item.type == FoundItem.Type.Action && item.action.isStateDelegated()) {
            ActionStateDelegated delegated = (ActionStateDelegated) item.action.getState();
            ordinaryMatch = matcher.matches(delegated.getTo(), false);
        }
        if (!ordinaryMatch) {
            if (!matcher.matches(item.getNotes(), true)) {
                return;
            }
            item.notesMatch = true;
        }
        results.add(item);
    }
}
