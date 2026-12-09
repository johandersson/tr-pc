/*
 * Copyright (C) 2026 ThinkingRock contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.view.cal;

import au.com.trgtd.tr.cal.model.CalEvent;
import au.com.trgtd.tr.cal.view.EventLabel;
import au.com.trgtd.tr.cal.view.EventPanel;
import au.com.trgtd.tr.cal.view.MonthDayPanel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.event.ComponentEvent;
import java.awt.image.BufferedImage;
import java.util.Date;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.*;
import tr.model.Data;
import tr.model.DataLookup;
import tr.model.action.Action;
import tr.model.action.ActionStateScheduled;
import tr.model.topic.Topic;

public class CalendarAppearanceTest {
    @Test
    public void roundedCardsHaveTransparentCornersAndPreserveCustomColors() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data original = DataLookup.instance().lookup(Data.class);
            Data data = new Data();
            DataLookup.instance().setData(data);
            try {
                Action action = new Action(data);
                action.setDescription("Calendar event");
                ActionStateScheduled scheduled = new ActionStateScheduled();
                scheduled.setDate(new Date());
                action.setState(scheduled);
                data.getRootActions().add(action);
                CalEvent event = new CalModelImp().getEventsScheduled().get(0);
                EventLabel label = new EventLabel(event);
                label.setSize(200, EventLabel.getEventLabelHeight());
                BufferedImage image = paint(label);
                assertEquals("Rounded corners must not be filled by the label UI",
                        0, image.getRGB(0, 0) >>> 24);
                assertNotEquals("Uncolored events need a visible card background",
                        Color.WHITE.getRGB(), image.getRGB(190, 10));
                EventPanel timed = new EventPanel(new Date(), event);
                timed.setSize(140, EventLabel.getEventLabelHeight());
                timed.doLayout();
                for (Component child : timed.getComponents()) {
                    assertTrue("Text must stay inside narrow week columns",
                            child.getX() >= 0 && child.getX() + child.getWidth() <= timed.getWidth());
                }

                Topic topic = new Topic(data.getNextID());
                topic.setName("Sample area");
                topic.setBackground(new Color(36, 76, 110));
                topic.setForeground(Color.WHITE);
                action.setTopic(topic);
                EventLabel custom = new EventLabel(event);
                custom.setSize(label.getSize());
                assertEquals(topic.getBackground().getRGB(), paint(custom).getRGB(190, 10));
                assertEquals(topic.getForeground(), custom.getForeground());
            } finally {
                DataLookup.instance().setData(original);
            }
        });
    }

    @Test
    public void denseMonthCellsReserveSpaceForLargerCardsAndOverflowLabel() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Data original = DataLookup.instance().lookup(Data.class);
            Data data = new Data();
            DataLookup.instance().setData(data);
            try {
                Action action = new Action(data);
                action.setDescription("Calendar event");
                ActionStateScheduled scheduled = new ActionStateScheduled();
                scheduled.setDate(new Date());
                action.setState(scheduled);
                data.getRootActions().add(action);
                CalEvent event = new CalModelImp().getEventsScheduled().get(0);
                MonthDayPanel panel = new MonthDayPanel(List.of(event, event, event, event));
                panel.setSize(200, 2 * (EventLabel.getEventLabelHeight() + 2) + 4);
                panel.dispatchEvent(new ComponentEvent(panel, ComponentEvent.COMPONENT_RESIZED));
                panel.doLayout();
                assertEquals(2, panel.getComponentCount());
                assertTrue(panel.getComponent(0) instanceof EventLabel);
                assertTrue(((JLabel) panel.getComponent(1)).getText().contains("3 more"));
                for (Component child : panel.getComponents()) {
                    assertTrue("Larger text must fit within its row",
                            child.getHeight() >= child.getPreferredSize().height);
                    assertTrue(child.getY() + child.getHeight() <= panel.getHeight());
                }
            } finally {
                DataLookup.instance().setData(original);
            }
        });
    }

    private static BufferedImage paint(EventLabel label) {
        BufferedImage image = new BufferedImage(label.getWidth(), label.getHeight(),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            label.paint(graphics);
        } finally {
            graphics.dispose();
        }
        return image;
    }
}
