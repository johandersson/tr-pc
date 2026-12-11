/*
 * Copyright (C) 2026 Johan Andersson
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package au.com.trgtd.tr.appl;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.ActionEvent;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import org.openide.util.NbBundle;

public final class AboutAction extends AbstractAction {

    public AboutAction() {
        super(NbBundle.getMessage(AboutAction.class, "AboutAction.name"));
    }

    @Override
    public void actionPerformed(ActionEvent event) {
        Window owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
        JDialog dialog = new JDialog(owner,
                NbBundle.getMessage(AboutAction.class, "AboutAction.title"),
                Dialog.ModalityType.APPLICATION_MODAL);
        dialog.getRootPane().putClientProperty("nb.about.dialog", Boolean.TRUE);
        JButton close = new JButton(NbBundle.getMessage(AboutAction.class, "AboutAction.close"));
        close.addActionListener(e -> dialog.dispose());
        dialog.setContentPane(createContent(close));
        dialog.getRootPane().setDefaultButton(close);
        dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
                KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    static JPanel createContent(JButton close) {
        JPanel background = new JPanel(new BorderLayout()) {
            private final ImageIcon image = new ImageIcon(AboutAction.class.getResource("about-ocean.jpg"));

            @Override
            protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                graphics.drawImage(image.getImage(), 0, 0, getWidth(), getHeight(), this);
            }
        };
        background.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
        JPanel card = new JPanel(new BorderLayout(0, 12)) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setColor(new Color(255, 255, 255, 230));
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        card.setOpaque(false);
        card.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
        JLabel text = new JLabel(NbBundle.getMessage(AboutAction.class, "AboutAction.text",
                Constants.TITLE, Constants.VERSION));
        text.setForeground(new Color(18, 39, 51));
        card.add(text, BorderLayout.CENTER);
        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        buttons.add(close);
        card.add(buttons, BorderLayout.SOUTH);
        background.add(card);
        Dimension preferred = background.getPreferredSize();
        background.setPreferredSize(new Dimension(Math.max(620, preferred.width),
                Math.max(410, preferred.height)));
        return background;
    }
}
