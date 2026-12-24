package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.KeyEvent;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.KeyStroke;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.gui.mebn.cpt.OpenTables;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ResidentNode;

/**
 * The canvas, and the probability table that is open under it (#2883), with a border between them that can be dragged. One table is
 * open at a time. It stays while the user looks at another MFrag, because a parent's home is often one. Leaving it with changes that
 * aren't in the model asks first.
 */
class TableDock extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What to do with the changes that aren't in the model. */
	enum Typed {
		APPLY, DISCARD, CANCEL
	}

	/** What the table asks of the editor. */
	interface Host {

		/** Changes the model, unless editing is paused. @param said what the status line says then; null for nothing. @return whether it was changed */
		boolean edit(Runnable change, String said);

		void say(String text);

		/** Selects a node and shows its MFrag. */
		void go(ResidentNode node);

		/**
		 * Asks what to do with the changes before the table is left.
		 *
		 * @param problem why they can't be applied, or null if they can
		 */
		Typed ask(String node, String problem);

		/** The table was closed, and what had the focus is gone. */
		void closed();
	}

	/** So much of the height is the canvas's at first. */
	private static final double CANVAS = 0.42;

	private final Component canvas;
	private final Words words;
	private final transient Host host;
	/** Where the table is; it isn't shown while there is none, so F6 goes past it. */
	private final JPanel place = new JPanel(new BorderLayout());
	private final JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT) {

		private static final long serialVersionUID = 1L;

		private boolean placed;

		/** The border has no place before there is a height. */
		@Override
		public void doLayout() {
			if (!placed && getHeight() > 0) {
				placed = true;
				setDividerLocation((int) (getHeight() * CANVAS));
			}
			super.doLayout();
		}
	};
	private TablePanel table;
	private String paused;

	TableDock(Component canvas, Words words, Host host) {
		super(new BorderLayout());
		this.canvas = canvas;
		this.words = words;
		this.host = host;
		setOpaque(false);
		split.setName("tableHeight");
		split.getAccessibleContext().setAccessibleName(words.get("tableHeight"));
		split.setContinuousLayout(true);
		split.setResizeWeight(CANVAS);
		split.setOpaque(false);
		// F6 goes from part to part in the whole editor; F8 still takes the border, for the arrow keys
		split.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_F6, 0), "none");
		place.setMinimumSize(new Dimension(0, UIScale.scale(120)));
		canvas.setMinimumSize(new Dimension(0, UIScale.scale(80)));
		applyTheme();
		add(canvas, BorderLayout.CENTER);
	}

	/** @return the open table, or null */
	TablePanel getTable() {
		return table;
	}

	/** @return where a table is when one is open, for F6 */
	JComponent getPlace() {
		return place;
	}

	/**
	 * Opens a node's table, in the place of the one that is open. One that is open already keeps what was typed.
	 *
	 * @return whether it is open; not if the user wants to go on with the other one
	 */
	boolean open(ResidentNode node) {
		if (table != null && table.getNode() == node) {
			return true;
		}
		if (!leave()) {
			return false;
		}
		boolean docked = table != null;
		place.removeAll();
		table = new TablePanel(node, words, host, this::close);
		if (paused != null) {
			table.setPaused(paused);
		}
		place.add(table);
		if (!docked) {
			removeAll();
			split.setTopComponent(canvas);
			split.setBottomComponent(place);
			add(split, BorderLayout.CENTER);
		}
		revalidate();
		repaint();
		return true;
	}

	/** Asks about changes that aren't in the model, if there are any, and does what the user wants. @return whether the table may go */
	boolean leave() {
		if (!hasTyped()) {
			return true;
		}
		Typed answer = host.ask(table.getNode().getName(), table.getProblem());
		return answer == Typed.DISCARD || answer == Typed.APPLY && table.apply();
	}

	/** Closes the table, unless the user wants to keep the changes in it. */
	void close() {
		if (leave()) {
			closeNow();
			host.closed();
		}
	}

	/** Closes the table and loses what isn't in the model. */
	void closeNow() {
		if (table == null) {
			return;
		}
		table = null;
		place.removeAll();
		removeAll();
		add(canvas, BorderLayout.CENTER);
		revalidate();
		repaint();
	}

	/** @return whether the table has changes that aren't in the model */
	boolean hasTyped() {
		return table != null && table.hasTyped();
	}

	/**
	 * @return what the new name of a node or a variable changes in what was typed, or null if nothing was: then the table reads the model's
	 *         script again, which has the new name. Made before it gets the name
	 */
	OpenTables tableWith(Node renamed, String newName) {
		return !hasTyped() ? null : new OpenTables(table.getScript(), table.getNode(), renamed, newName);
	}

	/** @param selected what the canvas and the side bar have selected */
	void showSelection(Object selected) {
		if (table != null) {
			table.setAway(selected != table.getNode());
		}
	}

	/** Reads the model again. */
	void refresh() {
		if (table != null) {
			table.refresh();
		}
	}

	/** @param why why nothing can be edited now; null turns it on again */
	void setPaused(String why) {
		paused = why;
		if (table != null) {
			table.setPaused(why);
		}
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (split != null) { // null while JPanel's constructor calls this
			applyTheme();
			if (split.getParent() == null) { // a theme only reaches what shows
				javax.swing.SwingUtilities.updateComponentTreeUI(split);
			}
		}
	}

	private void applyTheme() {
		split.setBorder(BorderFactory.createEmptyBorder());
		split.setDividerSize(UIScale.scale(7));
	}
}
