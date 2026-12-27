package unbbayes.gui.table;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.text.DecimalFormatSymbols;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;
import javax.swing.table.JTableHeader;

import unbbayes.draw.CanvasPalette;
import unbbayes.prs.bn.TableCheck;

/**
 * The look of the CPT editor (issue #50): a table drawn like the canvas cards, in the
 * light and dark palettes of {@link CanvasPalette}.
 * <ul>
 * <li>the card surface for values, with hairline row and column dividers instead of the
 * look and feel's grid;</li>
 * <li>a faint header tint for the parent-state rows and for the state-name column, with
 * the parent names muted on the left ({@link GroupableTableCellRenderer},
 * {@link CptHeaderRenderer});</li>
 * <li>values right-aligned in tabular figures, on the decimal point
 * ({@link CptValueRenderer});</li>
 * <li>the accent colour for hover (the cell and, lighter, its column), the selection, the
 * focused cell and the cell being edited ({@link #styleEditor});</li>
 * <li>an orange outline, tint, header icon and tooltip on a column whose probabilities do
 * not sum to 1, with the same test that compiling the network applies
 * ({@link #isNormalized(float[])}).</li>
 * </ul>
 * Only looks change. The table model, its listeners, the cell editors and how an edit is
 * committed are left as the factories set them up; {@link #install} adds a mouse listener
 * for hover and a model listener that only repaints the header.
 * <p>
 * Colours are read from {@link CanvasPalette#current()} when a cell paints, and the
 * table's own colours are set again whenever its UI is replaced, so a live theme switch
 * restyles a table that is already open.
 */
public final class CptTableStyle {

	/** Height of a value row and of each header row, in pixels. */
	public static final int ROW_HEIGHT = 24;

	/** Space left and right of the text in every cell, in pixels. */
	public static final int PADDING_X = 8;

	/** Client property of a styled table that holds its {@link State}. */
	static final String STATE_KEY = "unbbayes.gui.table.CptTableStyle.state";

	/** How far the selected cell's background moves towards the accent (light, dark). */
	static final double SELECTION_MIX_LIGHT = 0.16, SELECTION_MIX_DARK = 0.22;

	/** How far the hovered cell's background moves towards the accent (light, dark). */
	static final double HOVER_MIX_LIGHT = 0.07, HOVER_MIX_DARK = 0.14;

	/** How far the rest of the hovered column moves towards the accent (light, dark). */
	static final double COLUMN_MIX_LIGHT = 0.03, COLUMN_MIX_DARK = 0.06;

	/** Width of the accent ring around the focused and the edited cell. */
	static final float FOCUS_WIDTH = 1.5f;

	private static ResourceBundle resource;

	/**
	 * Supplies the values a value column holds in the table being edited, so the style can
	 * tell whether they sum to 1.
	 */
	public interface ColumnValues {
		/**
		 * @param modelColumn a value column of the table model (1 or more: column 0 holds
		 *                    the state names)
		 * @return the stored values of that column, top to bottom
		 */
		float[] valuesOf(int modelColumn);
	}

	/** What the style keeps per table: where the sums come from, and the hovered cell. */
	static final class State {
		final ColumnValues values;
		int hoverRow = -1;
		int hoverColumn = -1;

		State(ColumnValues values) {
			this.values = values;
		}
	}

	private CptTableStyle() {
	}

	// ------------------------------------------------------------------ install

	/**
	 * Styles a CPT table built by {@link GUIPotentialTableFactoryImpl} or
	 * {@link PagedGUIPotentialTableFactoryImpl}. Call it once, after the renderers are set.
	 *
	 * @param table  the table
	 * @param values where to read a column's values to check that it sums to 1, or
	 *               {@code null} for a table whose columns need not (likelihoods)
	 */
	public static void install(final JTable table, ColumnValues values) {
		if (table == null || table.getClientProperty(STATE_KEY) != null) {
			return;
		}
		final State state = new State(values);
		table.putClientProperty(STATE_KEY, state);

		// dividers are painted by the renderers, in the palette's colour
		table.setShowGrid(false);
		table.setIntercellSpacing(new Dimension(0, 0));
		table.setRowHeight(ROW_HEIGHT);
		if (table.getTableHeader() != null) {
			table.getTableHeader().setDefaultRenderer(new CptHeaderRenderer());
		}
		applyColours(table);

		// a new UI (theme switch) resets the colours to the look and feel's: set them again
		table.addPropertyChangeListener("UI", e -> applyColours(table));
		// the viewport only exists once the table is put in a scroll pane
		// later, because FlatLaf's scroll pane copies the view's background to the
		// viewport when the table is added, after this listener runs
		table.addHierarchyListener(e -> {
			if ((e.getChangeFlags() & HierarchyEvent.PARENT_CHANGED) != 0) {
				SwingUtilities.invokeLater(() -> applyColours(table));
			}
		});

		MouseAdapter hover = new MouseAdapter() {
			@Override
			public void mouseMoved(MouseEvent e) {
				Point p = e.getPoint();
				setHover(table, state, table.rowAtPoint(p), table.columnAtPoint(p));
			}

			@Override
			public void mouseDragged(MouseEvent e) {
				mouseMoved(e);
			}

			@Override
			public void mouseExited(MouseEvent e) {
				setHover(table, state, -1, -1);
			}
		};
		table.addMouseListener(hover);
		table.addMouseMotionListener(hover);

		if (values != null) {
			// the warning on a column's header follows its values; the body repaints itself
			table.getModel().addTableModelListener(e -> {
				JTableHeader header = table.getTableHeader();
				if (header != null) {
					header.repaint();
				}
			});
		}
	}

	/** Narrowest a column of a state list may be, in pixels. */
	public static final int STATE_LIST_MIN_WIDTH = 120;

	/**
	 * Styles a list of state names, such as a decision node's states (issue #79), like the
	 * cells of a CPT: the card surface (the names are what is edited here, so they do not
	 * take the header tint), left-aligned names with the cell padding, hairline dividers, a
	 * firm edge on the right, the accent for hover, selection, focus and editing. Each column is made
	 * wide enough for its longest name, and widens again when a name is edited.
	 * <p>
	 * Only looks change: the model, its listeners and the cell editors are left as they are.
	 *
	 * @param table a table whose cells are state names
	 */
	public static void installStateList(final JTable table) {
		if (table == null || table.getClientProperty(STATE_KEY) != null) {
			return;
		}
		StateListRenderer renderer = new StateListRenderer();
		for (int i = 0; i < table.getColumnModel().getColumnCount(); i++) {
			table.getColumnModel().getColumn(i).setCellRenderer(renderer);
		}
		install(table, null);
		fitColumns(table, STATE_LIST_MIN_WIDTH);
		table.getModel().addTableModelListener(e -> fitColumns(table, STATE_LIST_MIN_WIDTH));
		// a theme switch may change the font, and so the widths
		table.addPropertyChangeListener("UI", e -> fitColumns(table, STATE_LIST_MIN_WIDTH));
	}

	/**
	 * Makes each column as wide as its widest rendered cell, and at least {@code min}.
	 *
	 * @param table the table
	 * @param min   the narrowest a column may be, in pixels
	 */
	static void fitColumns(JTable table, int min) {
		for (int c = 0; c < table.getColumnCount(); c++) {
			int width = min;
			for (int r = 0; r < table.getRowCount(); r++) {
				Component cell = table.prepareRenderer(table.getCellRenderer(r, c), r, c);
				width = Math.max(width, cell.getPreferredSize().width + 2);
			}
			javax.swing.table.TableColumn column = table.getColumnModel().getColumn(c);
			column.setPreferredWidth(width);
			column.setWidth(width);
		}
	}

	/** Draws a cell of a state list ({@link #installStateList}). */
	static final class StateListRenderer extends javax.swing.table.DefaultTableCellRenderer {
		private static final long serialVersionUID = 1L;
		private Color divider;
		private Color edge;
		private Color accent;
		private boolean focused;

		@Override
		public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
				boolean hasFocus, int row, int column) {
			super.getTableCellRendererComponent(table, value, selected, hasFocus, row, column);
			CanvasPalette p = CanvasPalette.current();
			setBackground(cellBackground(p, false, false, selected, isHoveredCell(table, row, column), false));
			setForeground(p.text());
			setHorizontalAlignment(SwingConstants.LEFT);
			setBorder(cellPadding());
			divider = p.divider();
			edge = p.nodeBorder();
			accent = p.accent();
			focused = selected && hasFocus;
			return this;
		}

		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			paintDividers(g, getWidth(), getHeight(), edge, divider);
			if (focused) {
				paintFocusRing(g, getWidth(), getHeight(), accent);
			}
		}
	}

	/** Sets the table's, header's and viewport's colours from the current palette. */
	static void applyColours(JTable table) {
		CanvasPalette p = CanvasPalette.current();
		// the cells paint the card surface themselves; the table's own background shows
		// only around them, and FlatLaf fills the viewport with it, so make it the canvas
		table.setBackground(p.canvas());
		table.setForeground(p.text());
		table.setSelectionBackground(selectionBackground(p, p.nodeFill()));
		table.setSelectionForeground(p.text());
		table.setGridColor(p.divider());
		JTableHeader header = table.getTableHeader();
		if (header != null) {
			// the header cells paint their own tint; right of the last column is canvas
			header.setBackground(p.canvas());
			header.setForeground(p.tableHeaderText());
			if (header.getParent() instanceof JViewport) {
				header.getParent().setBackground(p.canvas());
			}
		}
		if (table.getParent() instanceof JViewport) {
			// the table sits like a card on the canvas colour, as the nodes below it do
			table.getParent().setBackground(p.canvas());
		}
	}

	private static void setHover(JTable table, State state, int row, int column) {
		if (row == state.hoverRow && column == state.hoverColumn) {
			return;
		}
		int oldColumn = state.hoverColumn;
		state.hoverRow = row;
		state.hoverColumn = column;
		// the whole column is tinted, and its header cell
		repaintColumn(table, oldColumn);
		repaintColumn(table, column);
	}

	private static void repaintColumn(JTable table, int column) {
		if (column < 0 || column >= table.getColumnCount()) {
			return;
		}
		Rectangle r = table.getCellRect(0, column, true);
		table.repaint(r.x, 0, r.width, table.getHeight());
		JTableHeader header = table.getTableHeader();
		if (header != null) {
			header.repaint(r.x, 0, r.width, header.getHeight());
		}
	}

	// ------------------------------------------------------------------ state

	static State state(JTable table) {
		Object s = table == null ? null : table.getClientProperty(STATE_KEY);
		return s instanceof State ? (State) s : null;
	}

	/** True if the mouse is over the cell. */
	static boolean isHoveredCell(JTable table, int row, int column) {
		State s = state(table);
		return s != null && s.hoverRow == row && s.hoverColumn == column && row >= 0;
	}

	/** True if the mouse is over a value cell of this column (view index). */
	static boolean isHoveredColumn(JTable table, int column) {
		State s = state(table);
		return s != null && column > 0 && s.hoverColumn == column && s.hoverRow >= 0;
	}

	/**
	 * The values of a column, or {@code null} if the table is not styled, does not check
	 * sums, or the column is the state-name column.
	 *
	 * @param column view index
	 */
	static float[] columnValues(JTable table, int column) {
		State s = state(table);
		if (s == null || s.values == null || column < 0 || column >= table.getColumnCount()) {
			return null;
		}
		int modelColumn = table.convertColumnIndexToModel(column);
		if (modelColumn < 1) {
			return null;
		}
		try {
			return s.values.valuesOf(modelColumn);
		} catch (RuntimeException e) {
			// a table that no longer matches its potential table: show no warning
			return null;
		}
	}

	/** True if the column (view index) holds probabilities that do not sum to 1. */
	public static boolean isColumnWarned(JTable table, int column) {
		float[] v = columnValues(table, column);
		return v != null && !isNormalized(v);
	}

	// ------------------------------------------------------------------ column sums

	/**
	 * True if the column is a distribution, as {@link TableCheck} sees it, so the editor warns about exactly the columns that
	 * compiling refuses (#4250).
	 *
	 * @param values a column of a CPT
	 */
	public static boolean isNormalized(float[] values) {
		return TableCheck.kindOf(values) == null;
	}

	/** The tooltip of a column that isn't a distribution: what is wrong with it. */
	static String warningText(float[] values) {
		TableCheck.Kind kind = TableCheck.kindOf(values);
		return kind == TableCheck.Kind.NEGATIVE ? resources().getString("cptColumnNegativeWarning")
				: kind == TableCheck.Kind.NOT_A_NUMBER ? resources().getString("cptColumnNoNumberWarning") : warningText(sum(values));
	}

	/** The sum of the values as a percentage, added up in float as compiling does. */
	static float sumPercent(float[] values) {
		float sum = 0f;
		for (float v : values) {
			sum += v * 100;
		}
		return sum;
	}

	/** The sum of the values, for showing: the percentage sum divided by 100. */
	public static float sum(float[] values) {
		return sumPercent(values) / 100f;
	}

	/**
	 * The tooltip of a column that does not sum to 1, e.g. "This column sums to 0.9, not 1."
	 *
	 * @param sum the column's sum
	 */
	public static String warningText(float sum) {
		NumberFormat f = NumberFormat.getInstance(Locale.getDefault());
		f.setMaximumFractionDigits(4);
		String pattern;
		try {
			pattern = resources().getString("cptColumnSumWarning");
		} catch (RuntimeException e) {
			pattern = "This column sums to {0}, not 1.";
		}
		return MessageFormat.format(pattern, f.format(sum));
	}

	private static ResourceBundle resources() {
		if (resource == null) {
			resource = unbbayes.util.ResourceController.newInstance().getBundle(
					unbbayes.gui.resources.GuiResources.class.getName(), Locale.getDefault(),
					CptTableStyle.class.getClassLoader());
		}
		return resource;
	}

	// ------------------------------------------------------------------ colours

	/** {@code a} moved towards {@code b} by {@code t} (0 = a, 1 = b); opaque. */
	public static Color mix(Color a, Color b, double t) {
		double u = Math.max(0, Math.min(1, t));
		return new Color(
				(int) Math.round(a.getRed() + u * (b.getRed() - a.getRed())),
				(int) Math.round(a.getGreen() + u * (b.getGreen() - a.getGreen())),
				(int) Math.round(a.getBlue() + u * (b.getBlue() - a.getBlue())));
	}

	/** Background of a selected cell whose normal background is {@code base}. */
	static Color selectionBackground(CanvasPalette p, Color base) {
		return mix(base, p.accent(), p.isDarkPalette() ? SELECTION_MIX_DARK : SELECTION_MIX_LIGHT);
	}

	/**
	 * Background of a cell. In order: selection wins over hover, which wins over the hovered
	 * column; each tints the base towards the accent. The base is the warning tint for a
	 * column that does not sum to 1, the header tint for the state-name column, else the
	 * card surface.
	 *
	 * @param p             the palette
	 * @param header        whether the cell is in the state-name column
	 * @param warned        whether the cell's column does not sum to 1
	 * @param selected      whether the cell is selected
	 * @param hoveredCell   whether the mouse is over the cell
	 * @param hoveredColumn whether the mouse is over another cell of its column
	 * @return an opaque colour
	 */
	public static Color cellBackground(CanvasPalette p, boolean header, boolean warned, boolean selected,
			boolean hoveredCell, boolean hoveredColumn) {
		Color base = header ? p.tableHeader() : warned ? p.warningFill() : p.nodeFill();
		boolean dark = p.isDarkPalette();
		if (selected) {
			return selectionBackground(p, base);
		}
		if (hoveredCell) {
			return mix(base, p.accent(), dark ? HOVER_MIX_DARK : HOVER_MIX_LIGHT);
		}
		if (hoveredColumn) {
			return mix(base, p.accent(), dark ? COLUMN_MIX_DARK : COLUMN_MIX_LIGHT);
		}
		return base;
	}

	/**
	 * Text colour of a value: the theme's text, or the muted text for an exact zero, so
	 * the non-zero entries of a mostly deterministic table stand out. A selected zero is
	 * not muted: the selection tint is where the user looks.
	 *
	 * @param p        the palette
	 * @param value    the cell's text
	 * @param selected whether the cell is selected
	 */
	public static Color valueForeground(CanvasPalette p, Object value, boolean selected) {
		return isZero(value) && !selected ? p.mutedText() : p.text();
	}

	/** True if the text is a number equal to zero ("0", "0.0", "0,00"). */
	static boolean isZero(Object value) {
		if (value == null) {
			return false;
		}
		String s = value.toString().trim();
		if (s.isEmpty()) {
			return false;
		}
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c != '0' && c != '.' && c != ',' && c != '-') {
				return false;
			}
		}
		return s.indexOf('0') >= 0;
	}

	// ------------------------------------------------------------------ painting helpers

	/**
	 * Paints the hairlines on the right and bottom edges of a cell.
	 *
	 * @param right  colour of the right edge, or null for none
	 * @param bottom colour of the bottom edge, or null for none
	 */
	static void paintDividers(Graphics g, int w, int h, Color right, Color bottom) {
		if (bottom != null) {
			g.setColor(bottom);
			g.fillRect(0, h - 1, w, 1);
		}
		if (right != null) {
			g.setColor(right);
			g.fillRect(w - 1, 0, 1, h);
		}
	}

	/** Paints the accent ring of the focused cell, just inside its bounds. */
	static void paintFocusRing(Graphics g, int w, int h, Color accent) {
		Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g2.setColor(accent);
			g2.setStroke(new BasicStroke(FOCUS_WIDTH));
			float inset = 1 + FOCUS_WIDTH / 2;
			g2.draw(new RoundRectangle2D.Float(inset, inset, w - 2 * inset - 1, h - 2 * inset - 1, 4, 4));
		} finally {
			g2.dispose();
		}
	}

	/**
	 * Sets the desktop's text anti-aliasing on {@code g} (as Swing does for labels), or
	 * plain anti-aliasing where the desktop has no setting (e.g. headless).
	 */
	static void textHints(Graphics2D g) {
		Object hints = java.awt.Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
		if (hints instanceof java.util.Map) {
			g.addRenderingHints((java.util.Map<?, ?>) hints);
		} else {
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		}
	}

	// ------------------------------------------------------------------ tabular figures

	/** Width of a digit slot: the widest digit of the font, so all digits take the same room. */
	static int digitSlot(FontMetrics fm) {
		int w = 0;
		for (char c = '0'; c <= '9'; c++) {
			w = Math.max(w, fm.charWidth(c));
		}
		return w;
	}

	/** Width of {@code text} with every digit in a {@link #digitSlot} slot. */
	static int tabularWidth(String text, FontMetrics fm) {
		int slot = digitSlot(fm), w = 0;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			w += Character.isDigit(c) ? slot : fm.charWidth(c);
		}
		return w;
	}

	/** The decimal separator the CPT factories format values with. */
	static char decimalSeparator() {
		return DecimalFormatSymbols.getInstance(Locale.getDefault()).getDecimalSeparator();
	}

	/** Number of digits after the decimal separator (0 if there is none). */
	static int fractionDigits(String text, char separator) {
		int i = text.lastIndexOf(separator);
		if (i < 0) {
			return 0;
		}
		int n = 0;
		for (int k = i + 1; k < text.length() && Character.isDigit(text.charAt(k)); k++) {
			n++;
		}
		return n;
	}

	/**
	 * The room to leave right of a value so that its decimal point lines up with the
	 * column's: one digit slot per fraction digit it lacks, plus the separator if it has
	 * none and others do.
	 *
	 * @param text         the value
	 * @param maxFraction  the most fraction digits of any value in its column
	 * @param separator    the decimal separator
	 * @param fm           the metrics of the font
	 */
	static int decimalPad(String text, int maxFraction, char separator, FontMetrics fm) {
		int own = fractionDigits(text, separator);
		if (own >= maxFraction) {
			return 0;
		}
		int pad = (maxFraction - own) * digitSlot(fm);
		if (text.indexOf(separator) < 0) {
			pad += fm.charWidth(separator);
		}
		return pad;
	}

	/**
	 * Draws {@code text} ending at {@code right} with tabular figures: each digit centred in
	 * a slot of the same width, so the digits of a column line up whatever the font.
	 */
	static void drawTabular(Graphics g, String text, int right, int baseline, FontMetrics fm) {
		int slot = digitSlot(fm);
		int x = right - tabularWidth(text, fm);
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			String s = String.valueOf(c);
			if (Character.isDigit(c)) {
				int cw = fm.charWidth(c);
				g.drawString(s, x + (slot - cw) / 2, baseline);
				x += slot;
			} else {
				g.drawString(s, x, baseline);
				x += fm.charWidth(c);
			}
		}
	}

	/** Most fraction digits among the values of a column (view index), for {@link #decimalPad}. */
	static int maxFractionDigits(JTable table, int column, char separator) {
		int max = 0;
		for (int r = 0; r < table.getRowCount(); r++) {
			Object v = table.getValueAt(r, column);
			if (v != null) {
				max = Math.max(max, fractionDigits(v.toString(), separator));
			}
		}
		return max;
	}

	// ------------------------------------------------------------------ editor

	/**
	 * Styles the text field that edits a cell: the table's font, aligned like the cell
	 * (state names left, values right), on the card surface with an accent ring, so the
	 * cell being edited stands out. Only looks change; the field's text and its editor are
	 * untouched.
	 *
	 * @param field  the editor's text field
	 * @param table  the table being edited
	 * @param column the view column being edited
	 */
	public static void styleEditor(JTextField field, JTable table, int column) {
		if (field == null || table == null) {
			return;
		}
		CanvasPalette p = CanvasPalette.current();
		field.setFont(table.getFont());
		field.setHorizontalAlignment(table.convertColumnIndexToModel(column) == 0
				? SwingConstants.LEFT : SwingConstants.RIGHT);
		field.setBackground(p.nodeFill());
		field.setForeground(p.text());
		field.setCaretColor(p.accent());
		field.setSelectionColor(selectionBackground(p, p.nodeFill()));
		field.setSelectedTextColor(p.text());
		field.setBorder(BorderFactory.createCompoundBorder(new FocusRingBorder(),
				BorderFactory.createEmptyBorder(0, PADDING_X - 2, 0, PADDING_X - 2)));
		// FlatLaf paints its own focus outline on text fields; the ring above replaces it
		field.putClientProperty("JComponent.outline", null);
		field.putClientProperty("JTextField.showClearButton", Boolean.FALSE);
	}

	/** The accent ring of the edited cell, read from the palette when painted. */
	static final class FocusRingBorder extends AbstractBorder {
		private static final long serialVersionUID = 1L;

		@Override
		public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
			Graphics g2 = g.create(x, y, width, height);
			try {
				paintFocusRing(g2, width, height, CanvasPalette.current().accent());
			} finally {
				g2.dispose();
			}
		}

		@Override
		public Insets getBorderInsets(Component c, Insets insets) {
			insets.set(2, 2, 2, 2);
			return insets;
		}
	}

	/** Empty padding around a cell's text; header and value renderers share it. */
	static Border cellPadding() {
		return BorderFactory.createEmptyBorder(0, PADDING_X, 0, PADDING_X);
	}
}
