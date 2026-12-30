package unbbayes.gui;

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;
import java.util.ResourceBundle;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JToolTip;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.ui.FlatUIUtils;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.BeliefCard;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeBeliefs;
import unbbayes.draw.NodeStyle;
import unbbayes.gui.util.Shortcuts;
import unbbayes.prs.Node;
import unbbayes.util.PercentText;

/**
 * The states of one node, for the panel beside a {@link BeliefCanvas}: each with its number and its bar, the largest in
 * bold (MEBN editor 2.0, #2881; Core 5.0, #3001). A mark on a bar shows where it was before, if there is something to compare with.
 * <p>
 * A click on a state tells the observer, as on a card. <b>Keyboard:</b> the up and down arrows go from state to state,
 * and Space or Enter does what a click does.
 * <p>
 * Use it on the interface thread, like every Swing component.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public class NodeBars extends JComponent {

	private static final long serialVersionUID = 1L;

	private static final int ROW = 35;
	private static final int BAR = 7;
	/** Room at each side, for the outline that shows the focus. */
	private static final int SIDE = 5;

	private transient IntPredicate filter;
	private final transient NodeBeliefs beliefs;
	private transient PercentText percent;
	private transient BeliefCanvas.Observer observer;
	private transient BeliefCanvas.StateMenu menu;
	private transient Node node;
	private int current;
	private int pressed = -1;
	private int hovered = -1;
	private final String observedWord, ruledOutWord;
	private boolean focused;

	/** @param percent writes the numbers */
	public NodeBars(NodeBeliefs beliefs, PercentText percent) {
		this(beliefs, percent, unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.gui.resources.GuiResources.class.getName()));
	}

	/** @param resource the words, from {@code unbbayes.gui.resources.GuiResources} */
	NodeBars(NodeBeliefs beliefs, PercentText percent, ResourceBundle resource) {
		observedWord = resource.getString("nodeObserved");
		ruledOutWord = resource.getString("nodeRuledOut");
		this.beliefs = beliefs;
		this.percent = percent;
		setToolTipText(""); // registers it for tooltips; the text is decided when one is asked for
		addFocusListener(new FocusListener() {
			@Override
			public void focusGained(FocusEvent e) {
				focused = true;
				repaint();
			}

			@Override
			public void focusLost(FocusEvent e) {
				focused = false;
				repaint();
			}
		});
		onKey(KeyEvent.VK_UP, () -> move(-1));
		onKey(KeyEvent.VK_DOWN, () -> move(1));
		onKey(KeyEvent.VK_SPACE, () -> click(current));
		onKey(KeyEvent.VK_ENTER, () -> click(current));
		MouseAdapter mouse = new MouseAdapter() {
			@Override
			public void mouseMoved(MouseEvent e) {
				hover(rowAt(e.getY()));
			}

			@Override
			public void mouseExited(MouseEvent e) {
				hover(-1);
			}

			@Override
			public void mousePressed(MouseEvent e) {
				if (opensMenu(e)) {
					pressed = -1;
					return;
				}
				if (observer instanceof BeliefCanvas.ExcludingObserver && SwingUtilities.isLeftMouseButton(e) && Shortcuts.isMenuShortcutDown(e)) {
					pressed = -1;
					int row = rowAt(e.getY());
					if (e.getClickCount() == 2 && isLive() && row >= 0) {
						((BeliefCanvas.ExcludingObserver) observer).stateExcluded(node, states().get(row));
					}
					return;
				}
				// a double-click counts as one click
				pressed = SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 1 ? rowAt(e.getY()) : -1;
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				if (opensMenu(e)) {
					pressed = -1;
				} else if (pressed >= 0 && contains(e.getPoint()) && rowAt(e.getY()) == pressed) {
					click(pressed);
				}
			}
		};
		addMouseListener(mouse);
		addMouseMotionListener(mouse);
	}

	/** @param menu opens with a right-click on a state, and with the menu key for the one with the focus */
	void setMenu(BeliefCanvas.StateMenu menu) {
		this.menu = menu;
		BeliefCanvas.StateMenu.onKeys(this, () -> {
			if (isLive() && current < states().size()) {
				Rectangle row = rowBounds(current);
				menu.open(this, new Point(UIScale.scale(12), row.y + row.height), node, states().get(current));
			}
		});
	}

	private boolean opensMenu(MouseEvent e) {
		if (menu == null || !e.isPopupTrigger()) {
			return false;
		}
		int row = rowAt(e.getY());
		if (isLive() && row >= 0) {
			menu.open(this, e.getPoint(), node, states().get(row));
		}
		return true;
	}

	private void hover(int row) {
		if (row != hovered) {
			hovered = row;
			repaint();
		}
	}

	private void onKey(int key, Runnable run) {
		getInputMap().put(KeyStroke.getKeyStroke(key, 0), "bars" + key);
		getActionMap().put("bars" + key, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				run.run();
			}
		});
	}

	/** @param filter which states have a bar; null for all of them */
	void setFilter(IntPredicate filter) {
		this.filter = filter;
		hovered = -1;
		current = Math.max(0, Math.min(current, states().size() - 1));
		describe();
		revalidate();
		repaint();
	}

	/** Shows a node, or its new numbers. @param node null for none */
	public void setNode(Node node) {
		if (node != this.node) {
			current = 0;
		}
		this.node = node;
		current = Math.max(0, Math.min(current, states().size() - 1));
		look();
		revalidate();
		repaint();
	}

	/** @param observer is told that a state was clicked; null if the numbers can only be read */
	public void setObserver(BeliefCanvas.Observer observer) {
		this.observer = observer;
		look();
	}

	void setPercentText(PercentText percent) {
		this.percent = percent;
		describe();
		repaint();
	}

	private void look() {
		setFocusable(isLive());
		setCursor(isLive() ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null);
		describe();
	}

	private boolean isLive() {
		return node != null && observer != null && beliefs.isObservable(node);
	}

	private List<Integer> states() {
		if (node == null) {
			return Collections.<Integer>emptyList();
		}
		List<Integer> all = beliefs.getStates(node);
		return filter == null ? all : all.stream().filter(filter::test).collect(Collectors.toList());
	}

	private void move(int step) {
		current = Math.max(0, Math.min(current + step, states().size() - 1));
		scrollRectToVisible(rowBounds(current));
		describe();
		repaint();
	}

	/** A screen reader hears the state that has the focus. */
	private void describe() {
		List<Integer> states = states();
		getAccessibleContext().setAccessibleName(node == null ? null : beliefs.getName(node));
		getAccessibleContext().setAccessibleDescription(
				current < states.size() ? textOf(states.get(current)) : null);
	}

	private String textOf(int state) {
		return node.getStateAt(state) + " " + percent.format(beliefs.getBelief(node, state))
				+ (beliefs.isObserved(node, state) ? ", " + observedWord : beliefs.isRuledOut(node, state) ? ", " + ruledOutWord : "");
	}

	private void click(int row) {
		if (isLive() && row >= 0 && row < states().size()) {
			current = row;
			observer.stateClicked(node, states().get(row));
		}
	}

	private int rowAt(int y) {
		int row = y / UIScale.scale(ROW);
		return row < states().size() ? row : -1;
	}

	private Rectangle rowBounds(int row) {
		return new Rectangle(0, row * UIScale.scale(ROW), getWidth(), UIScale.scale(ROW));
	}

	@Override
	public Dimension getPreferredSize() {
		return new Dimension(UIScale.scale(160), states().size() * UIScale.scale(ROW));
	}

	@Override
	public Dimension getMinimumSize() {
		return new Dimension(0, getPreferredSize().height);
	}

	@Override
	public Dimension getMaximumSize() {
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}

	/** @return the state and its number, when the name doesn't fit */
	@Override
	public String getToolTipText(MouseEvent e) {
		int row = rowAt(e.getY());
		if (row < 0) {
			return null;
		}
		int state = states().get(row);
		FontMetrics metrics = getFontMetrics(PartButton.font(Font.BOLD, 13));
		return metrics.stringWidth(node.getStateAt(state) + percent.format(beliefs.getBelief(node, state)))
				+ UIScale.scale(12 + 2 * SIDE + (beliefs.isObserved(node, state) ? 15 : 0)) > getWidth() ? textOf(state) : null;
	}

	@Override
	public JToolTip createToolTip() {
		JToolTip tip = super.createToolTip();
		tip.putClientProperty("html.disable", true);
		return tip;
	}

	@Override
	protected void paintComponent(Graphics g0) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		CanvasPalette palette = CanvasPalette.current();
		int side = UIScale.scale(SIDE), wide = getWidth() - 2 * side;
		g.translate(side, 0);
		List<Integer> states = states();
		int mostLikely = node == null ? -1 : beliefs.getMostLikely(node);
		for (int row = 0; row < states.size(); row++) {
			int state = states.get(row);
			Rectangle bounds = rowBounds(row);
			boolean observed = beliefs.isObserved(node, state);
			boolean warning = beliefs.isWarning(node, state);
			if (row == hovered && isLive()) { // as on a card, because a click observes it
				g.setColor(NodeStyle.withAlpha(palette.accent(), palette.isDarkPalette() ? 40 : 30));
				g.fillRoundRect(-side, bounds.y, getWidth(), bounds.height, UIScale.scale(12), UIScale.scale(12));
			}
			g.setFont(PartButton.font(observed || state == mostLikely ? Font.BOLD : Font.PLAIN, 13));
			g.setColor(warning ? palette.warning() : palette.text());
			FontMetrics metrics = g.getFontMetrics();
			int base = bounds.y + UIScale.scale(3) + metrics.getAscent();
			String number = percent.format(beliefs.getBelief(node, state));
			int left = wide - metrics.stringWidth(number);
			FlatUIUtils.drawString(this, g, number, left, base);
			Tick tick = new Tick(palette.observed());
			int forTick = observed ? UIScale.scale(5) + tick.getIconWidth() : 0;
			String name = NodeStyle.fitInTheMiddle(metrics, node.getStateAt(state), left - UIScale.scale(12) - forTick);
			FlatUIUtils.drawString(this, g, name, 0, base);
			if (observed) { // the most likely state is bold too, so the name alone doesn't say it
				tick.paintIcon(this, g, metrics.stringWidth(name) + UIScale.scale(5), base - tick.getIconHeight());
			}
			int height = UIScale.scale(BAR), top = bounds.y + bounds.height - UIScale.scale(6) - height;
			BeliefCard.paintBar(g, palette, 0, top, wide, height, beliefs.getBelief(node, state),
					BeliefCard.barColor(palette, observed, state == mostLikely));
			double before = beliefs.getBeliefBefore(node, state);
			if (!Double.isNaN(before)) {
				g.setColor(palette.text());
				int thick = UIScale.scale(2);
				g.fillRect((int) Math.round(before * (wide - thick)), top - UIScale.scale(3), thick, height + UIScale.scale(6));
			}
		}
		g.dispose();
		if (focused && current < states.size()) {
			PartRow.paintOutline(g0, rowBounds(current), -UIScale.scale(1f));
		}
	}

	@Override
	public AccessibleContext getAccessibleContext() {
		if (accessibleContext == null) {
			accessibleContext = new AccessibleJComponent() {
				private static final long serialVersionUID = 1L;

				@Override
				public AccessibleRole getAccessibleRole() {
					return AccessibleRole.LIST;
				}
			};
		}
		return accessibleContext;
	}
}
