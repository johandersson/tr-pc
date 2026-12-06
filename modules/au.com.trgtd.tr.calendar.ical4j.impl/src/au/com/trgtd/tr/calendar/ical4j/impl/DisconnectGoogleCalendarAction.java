/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.calendar.ical4j.impl;

import org.openide.util.HelpCtx;
import org.openide.util.actions.CallableSystemAction;

public final class DisconnectGoogleCalendarAction extends CallableSystemAction {
    @Override public void performAction() { GoogleCalendarActions.disconnect(); }
    @Override public String getName() { return GoogleCalendarActions.text("GoogleCalendar.disconnect"); }
    @Override public HelpCtx getHelpCtx() { return HelpCtx.DEFAULT_HELP; }
    @Override protected boolean asynchronous() { return false; }
}
