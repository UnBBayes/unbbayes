package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.geom.Line2D;
import java.util.ResourceBundle;

import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * The panel at the right of the canvas, with everything about what is selected (Core 5.0, #2981): a shape and a title,
 * a <b>✕</b> that closes it, and below them the caller's component, which scrolls. {@link EditorColumns} gives it its
 * place and its width.
 * <p>
 * It needs nothing from the main window, and it follows a change of theme while it is open. Use it on the interface
 * thread, like every Swing component.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public class SidePanel extends JPanel {

	private static final long serialVersionUID = 1L;

	private final JLabel title = new CutLabel();
	private final PartRow head = new PartRow(new BorderLayout());
	private final PartButton close;
	private final Body body = new Body();
	/** What a plug-in adds below the content; empty and hidden without one. */
	private final PanelSectionBox section = new PanelSectionBox();
	private final JScrollPane scroll = new JScrollPane(body, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
			JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

	/** An empty panel. */
	public SidePanel() {
		this(unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.gui.resources.GuiResources.class.getName()));
	}

	/** @param resource the words, from {@code unbbayes.gui.resources.GuiResources} */
	SidePanel(ResourceBundle resource) {
		super(new BorderLayout());
		close = new CloseButton();
		close.setToolTipText(resource.getString("sidePanelClose"));
		close.getAccessibleContext().setAccessibleName(resource.getString("sidePanelClose"));
		close.setName("closePanel"); // the same in every language, for tests and picture scenarios
		close.addActionListener(e -> fireClose());
		head.add(title, BorderLayout.CENTER);
		head.add(close, BorderLayout.EAST);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		add(head, BorderLayout.NORTH);
		add(scroll, BorderLayout.CENTER);
		getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
		getActionMap().put("close", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				fireClose();
			}
		});
		applyTheme();
	}

	/**
	 * Says what the panel is about.
	 *
	 * @param shape the element's shape, or null; it is painted anew every time, so it can follow the theme
	 */
	public void setTitle(Icon shape, String text) {
		title.setIcon(shape);
		title.setText(text == null || text.isEmpty() ? " " : text);
		getAccessibleContext().setAccessibleName(title.getText().trim());
	}

	/** @return the title's text; empty if there is none */
	public String getTitle() {
		return title.getText().trim();
	}

	/** Changes what is below the title, and scrolls to its top. */
	public void setContent(Component content) {
		body.removeAll();
		if (content != null) {
			body.add(content, BorderLayout.NORTH);
		}
		JPanel below = new JPanel(new BorderLayout()); // keeps the section at its own height, right below the content
		below.setOpaque(false);
		below.add(section, BorderLayout.NORTH);
		body.add(below, BorderLayout.CENTER);
		body.revalidate();
		body.repaint();
		scroll.getVerticalScrollBar().setValue(0);
	}

	/** @return the place below the content where a plug-in's section goes */
	PanelSectionBox getSectionBox() {
		return section;
	}

	/** @param listener is told when the user closes the panel, with ✕ or Esc. The panel doesn't hide itself */
	public void addCloseListener(ActionListener listener) {
		listenerList.add(ActionListener.class, listener);
	}

	public void removeCloseListener(ActionListener listener) {
		listenerList.remove(ActionListener.class, listener);
	}

	private void fireClose() {
		ActionEvent event = new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "close");
		for (ActionListener listener : listenerList.getListeners(ActionListener.class)) {
			listener.actionPerformed(event);
		}
	}

	/** @return the ✕, for tests */
	PartButton getCloseButton() {
		return close;
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (scroll != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		setBackground(palette.nodeFill());
		head.setBackground(palette.nodeFill());
		body.setBackground(palette.nodeFill());
		scroll.getViewport().setBackground(palette.nodeFill());
		title.setFont(PartButton.font(Font.BOLD, 14f));
		title.setForeground(palette.text());
		title.setIconTextGap(UIScale.scale(8));
		int sides = UIScale.scale(14);
		int right = UIScale.scale(8); // the button has 6 px of its own
		head.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(10), sides, UIScale.scale(6), right));
		body.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(6), sides, sides, sides));
	}

	/** The ✕. Drawn, because not every font has the character. */
	private static class CloseButton extends PartButton {

		private static final long serialVersionUID = 1L;

		CloseButton() {
			super(null, new Cross(), 13f, 6, 6, AccessibleRole.PUSH_BUTTON);
		}

		@Override
		void paintState(Graphics2D g, CanvasPalette palette) {
			if (isHovered()) {
				paintBox(g, palette.canvas(), null, 6);
			}
		}

		@Override
		Color wordColor(CanvasPalette palette) {
			return palette.text();
		}
	}

	static class Cross implements Icon {

		@Override
		public void paintIcon(Component c, Graphics g0, int x, int y) {
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g.setColor(CanvasPalette.current().mutedText());
			g.setStroke(new BasicStroke(UIScale.scale(1.4f)));
			float size = getIconWidth();
			g.draw(new Line2D.Float(x + 1, y + 1, x + size - 1, y + size - 1));
			g.draw(new Line2D.Float(x + size - 1, y + 1, x + 1, y + size - 1));
			g.dispose();
		}

		@Override
		public int getIconWidth() {
			return UIScale.scale(10);
		}

		@Override
		public int getIconHeight() {
			return UIScale.scale(10);
		}
	}

	/** Holds the caller's component, as wide as the panel, so that only its height scrolls. */
	static class Body extends JPanel implements Scrollable {

		private static final long serialVersionUID = 1L;

		Body() {
			super(new BorderLayout());
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
			return UIScale.scale(16);
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
			return visible.height;
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return getParent() != null && getPreferredSize().height < getParent().getHeight();
		}
	}
}
