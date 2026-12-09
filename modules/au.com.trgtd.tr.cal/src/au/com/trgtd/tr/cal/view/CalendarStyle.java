/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.cal.view;

import au.com.trgtd.tr.cal.model.CalEvent;
import au.com.trgtd.tr.cal.utils.DateUtils;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Calendar;
import java.util.Date;

final class CalendarStyle {
    static final Color SURFACE = new Color(248, 250, 254);
    static final Color WEEKEND = new Color(242, 240, 252);
    static final Color TODAY = new Color(231, 240, 255);
    static final Color HEADER = new Color(232, 237, 248);
    static final Color LINE = new Color(216, 224, 238);
    static final Color TEXT = new Color(47, 62, 89);
    static final Color MUTED = new Color(97, 112, 137);
    static final Color ACCENT = new Color(42, 91, 190);
    static final Color EVENT = new Color(219, 234, 254);

    private CalendarStyle() {
    }

    static Color dayBackground(Date date) {
        if (DateUtils.isToday(date)) {
            return TODAY;
        }
        Calendar day = Calendar.getInstance();
        day.setTime(date);
        int weekday = day.get(Calendar.DAY_OF_WEEK);
        return weekday == Calendar.SATURDAY || weekday == Calendar.SUNDAY ? WEEKEND : SURFACE;
    }

    static Color eventBackground(CalEvent event) {
        return Color.WHITE.equals(event.getCalEventBg()) ? EVENT : event.getCalEventBg();
    }

    static void paintEvent(Graphics graphics, int width, int height, CalEvent event, boolean focused) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color background = eventBackground(event);
            Color accent = Color.WHITE.equals(event.getCalEventBg()) ? ACCENT : background.darker();
            g.setColor(background);
            g.fillRoundRect(1, 1, width - 3, height - 3, 10, 10);
            g.setColor(focused ? ACCENT : accent);
            g.setStroke(new BasicStroke(focused ? 2f : 1f));
            g.drawRoundRect(1, 1, width - 3, height - 3, 10, 10);
            g.fillRoundRect(3, 4, 3, Math.max(0, height - 8), 3, 3);
        } finally {
            g.dispose();
        }
    }
}
