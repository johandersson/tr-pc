/*
 * Copyright (C) 2026 Johan Andersson
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package au.com.trgtd.tr.appl;

import java.awt.Container;
import java.awt.image.BufferedImage;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.junit.Test;
import static org.junit.Assert.*;

public class AboutActionTest {

    @Test
    public void aboutContentShowsCreditsOverOceanWithoutClipping() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JButton close = new JButton("Close");
            JPanel background = AboutAction.createContent(close);
            background.setSize(background.getPreferredSize());
            layout(background);
            JPanel card = (JPanel) background.getComponent(0);
            JLabel text = (JLabel) card.getComponent(0);
            assertTrue(text.getText().contains("Mind Like Water 1.0"));
            assertTrue(text.getText().contains("fork of ThinkingRock"));
            assertTrue(text.getText().contains("Jeremy Moore"));
            assertTrue(text.getText().contains("contributors"));
            assertTrue(text.getText().contains("GNU GPL"));
            assertTrue(text.getWidth() >= text.getPreferredSize().width);
            assertTrue(text.getHeight() >= text.getPreferredSize().height);

            BufferedImage rendered = new BufferedImage(background.getWidth(), background.getHeight(),
                    BufferedImage.TYPE_INT_RGB);
            background.paint(rendered.getGraphics());
            assertNotEquals(rendered.getRGB(0, 0), rendered.getRGB(50, 50));
        });
    }

    private static void layout(Container container) {
        container.doLayout();
        for (java.awt.Component child : container.getComponents()) {
            if (child instanceof Container) {
                layout((Container) child);
            }
        }
    }
}
