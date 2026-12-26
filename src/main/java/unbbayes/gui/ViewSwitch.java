package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

import javax.accessibility.AccessibleRole;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * Chooses one of a few views of the same document, such as <i>Model</i> and <i>Beliefs</i> (Core 5.0, #2981). One
 * view is chosen, or none if what is shown is none of them. A view can be off for now, with a tooltip that says why.
 * <p>
 * It needs nothing from the main window, and it follows a change of theme while it is open. Use it on the interface
 * thread, like every Swing component.
 * <p>
 * <b>Not yet public API:</b> in Core 4.x only the choice <i>Values</i> of a node uses it (#2804), and it may change until MEBN 2.0 ships.
 */
public class ViewSwitch extends PartRow {

	private static final long serialVersionUID = 1L;

	/** The space between the group's line and a view, in pixels at 100%. */
	private static final int INSIDE = 3;

	private final List<View> views = new ArrayList<View>();
	private final ButtonGroup group = new ButtonGroup();
	private int selected;

	/**
	 * A switch with its first view chosen.
	 *
	 * @param accessibleName what a screen reader calls the group, such as "View"
	 * @param names          the views' names, in the program's language
	 */
	public ViewSwitch(String accessibleName, String... names) {
		super(null);
		if (names.length == 0) {
			throw new IllegalArgumentException("a switch needs a view");
		}
		setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
		setOpaque(false);
		for (String name : names) {
			final int index = views.size();
			View view = new View(name);
			view.addActionListener(e -> setSelectedIndex(index));
			group.add(view);
			views.add(view);
			add(view);
		}
		views.get(0).setSelected(true);
		getAccessibleContext().setAccessibleName(accessibleName);
		applyTheme();
	}

	/** @return the index of the view that is chosen, or -1 for none */
	public int getSelectedIndex() {
		return selected;
	}

	/**
	 * Chooses a view and tells the listeners, if it wasn't chosen already. The program can choose one that is off for
	 * the user.
	 */
	public void setSelectedIndex(int index) {
		views.get(index).setSelected(true);
		if (index != selected) {
			selected = index;
			ChangeEvent event = new ChangeEvent(this);
			for (ChangeListener listener : listenerList.getListeners(ChangeListener.class)) {
				listener.stateChanged(event);
			}
		}
	}

	/** Chooses no view, because what is shown is none of them. The listeners aren't told, as nothing else changes. */
	void selectNone() {
		group.clearSelection();
		selected = -1;
	}

	/**
	 * Lets the user choose a view or not.
	 *
	 * @param toolTip why it is off, or what it does; null for none
	 */
	public void setEnabledAt(int index, boolean enabled, String toolTip) {
		View view = views.get(index);
		view.setEnabled(enabled);
		view.setToolTipText(toolTip);
	}

	/** Gives a view's button a name that doesn't change with the language, for tests and picture scenarios. */
	public void setNameAt(int index, String name) {
		views.get(index).setName(name);
	}

	/** @return whether the user can choose this view */
	public boolean isEnabledAt(int index) {
		return views.get(index).isEnabled();
	}

	/** @param listener is told after every change of view, by the user or by the program; it may change it back */
	public void addChangeListener(ChangeListener listener) {
		listenerList.add(ChangeListener.class, listener);
	}

	public void removeChangeListener(ChangeListener listener) {
		listenerList.remove(ChangeListener.class, listener);
	}

	/** @return the button of a view, for tests */
	PartButton getButton(int index) {
		return views.get(index);
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (views != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		int room = UIScale.scale(ROOM);
		setBorder(BorderFactory.createEmptyBorder(room, room, room, room));
	}

	@Override
	public Dimension getMaximumSize() {
		return getPreferredSize();
	}

	@Override
	protected void paintComponent(Graphics g0) {
		CanvasPalette palette = CanvasPalette.current();
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE); // whole lines
		float line = UIScale.scale(1f);
		float out = UIScale.scale(ROOM - INSIDE) + line / 2;
		float arc = UIScale.scale(18f);
		RoundRectangle2D box = new RoundRectangle2D.Float(out, out, getWidth() - 2 * out, getHeight() - 2 * out, arc,
				arc);
		g.setColor(palette.canvas());
		g.fill(box);
		g.setColor(palette.nodeBorder());
		g.setStroke(new BasicStroke(line));
		g.draw(box);
		g.dispose();
	}

	/** One view. */
	private static class View extends PartButton {

		private static final long serialVersionUID = 1L;

		View(String name) {
			super(name, null, 13f, 14, 4, AccessibleRole.RADIO_BUTTON);
		}

		@Override
		void paintState(Graphics2D g, CanvasPalette palette) {
			if (isSelected()) {
				paintBox(g, palette.nodeFill(), palette.controlOutline(), 7);
			}
		}

		@Override
		Color wordColor(CanvasPalette palette) {
			return isSelected() || isHovered() ? palette.text() : palette.mutedText();
		}
	}
}
