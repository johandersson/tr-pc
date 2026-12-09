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
package au.com.trgtd.tr.cal.view;

import au.com.trgtd.tr.cal.model.CalEvent;
import au.com.trgtd.tr.cal.utils.Fonts;
import au.com.trgtd.tr.services.Services;
import java.awt.*;
import java.awt.event.*;
import java.beans.PropertyChangeEvent;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.SwingConstants;

/**
 * Calendar event component for an all day event.
 *
 * @author Jeremy Moore
 */
public final class EventLabel extends JLabel {

    private final static Font FONT = Fonts.EVENT_TEXT.deriveFont(Font.BOLD);

    private static final JLabel SIZE_LABEL = new JLabel("Ag");
    static {
        SIZE_LABEL.setFont(FONT);
    }

    public static int getEventLabelHeight() {
        return SIZE_LABEL.getPreferredSize().height + 8;
    }
    
    private final CalEvent event;
    
    
    public EventLabel(CalEvent event) {
        super();
        
        if (null == event) {
            throw new IllegalArgumentException("Event can not be null.");
        }
        
        init();

        this.event = event;
        this.event.addPropertyChangeListener((PropertyChangeEvent pce) -> {
            initValues();
        });

        initValues();
    }

    public CalEvent getEvent() {
        return event;
    }

    private void init() {
        setOpaque(false);
        setFocusable(false);
        
        setFont(FONT);
        setBorder(BorderFactory.createEmptyBorder(4, 9, 4, 5));
        setHorizontalAlignment(SwingConstants.LEFT);
        setVerticalAlignment(SwingConstants.TOP);
        setVerticalTextPosition(SwingConstants.TOP);

        // mouse click or press causes focus
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent me) {
                EventLabel.this.requestFocusInWindow();
                if (me.getClickCount() == 2) {
                    event.edit();
                }
            }
            @Override
            public void mousePressed(MouseEvent me) {
                EventLabel.this.requestFocusInWindow();
            }
        });
        // focus gain or loss causes background transparency change 
        addFocusListener(new FocusListener() {
            @Override
            public void focusGained(FocusEvent fe) {
                validate();
                repaint();
            }
            @Override
            public void focusLost(FocusEvent fe) {
                validate();
                repaint();
            }
        });
    }

    private void initValues() {
        setForeground(event.getCalEventFg());
        setBackground(CalendarStyle.eventBackground(event));
        
        setText(getTextString());
        setToolTipText(getToolTipString());
    }

    private String getTextString() {
        if (event.isDone()) {
            return "<html><s>" + event.getCalEventText() + "</s></html>";
        } else {
            return event.getCalEventText();            
        }        
    }

    private String getToolTipString() {
        String pathStr = Services.instance.getPath(event.getAction());
        return "<html><b>" + event.getCalEventText() + "</b><br>" + pathStr + "</html>";
    }
    
    @Override
    protected void paintComponent(Graphics g) {
        CalendarStyle.paintEvent(g, getWidth(), getHeight(), event, hasFocus());
        super.paintComponent(g);
    }
}