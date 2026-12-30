package unbbayes.gui.table;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.text.NumberFormat;

import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.table.JTableHeader;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * The line under a table of probabilities that says what each column adds up to, in the warning colour where the column is no
 * distribution (#2987). It stays under its columns while the table scrolls sideways. A table whose columns need not add up, such
 * as one of likelihoods, has no numbers here.
 */
public class ColumnTotals extends JComponent {

	private static final long serialVersionUID = 1L;

	private final JTable table;
	private final JViewport viewport;
	private final JScrollPane scroll;
	private final String word;

	/**
	 * @param table  a table that {@link CptTableStyle} styled
	 * @param scroll the scroll pane that the table is in
	 * @param word   the word in front of the numbers
	 */
	public ColumnTotals(JTable table, JScrollPane scroll, String word) {
		this.table = table;
		this.viewport = scroll.getViewport();
		this.scroll = scroll;
		this.word = word;
		setName("modelTableTotals");
		JTableHeader header = table.getTableHeader();
		if (header != null) { // the name of a group of columns stays in view as long as one of them is (#2987)
			header.putClientProperty(GroupableTableHeaderUI.NAMES_IN_VIEW, Boolean.TRUE);
		}
		viewport.addChangeListener(e -> {
			repaint();
			if (header != null) {
				header.repaint(); // a viewport only moves what was painted, but a group's name has moved within it
			}
		});
		table.getModel().addTableModelListener(e -> SwingUtilities.invokeLater(this::repaint));
	}

	/**
	 * @param column view index
	 * @return the total under this column as it is shown, or null if there is none
	 */
	public String totalOf(int column) {
		float[] values = CptTableStyle.columnValues(table, column);
		if (values == null) {
			return null;
		}
		NumberFormat format = NumberFormat.getInstance();
		format.setMaximumFractionDigits(4);
		return format.format(CptTableStyle.sum(values));
	}

	/** @return the column of names that stays beside the table while it scrolls, or null if the table has none */
	private JViewport keptNames() {
		JViewport names = scroll.getRowHeader();
		return names != null && names.getView() != null && names.getWidth() > 0 ? names : null;
	}

	/** @return where the word starts: under the names of the states, wherever they are */
	public int wordLeft() {
		JViewport names = keptNames();
		int left = names == null
				? SwingUtilities.convertPoint(viewport, new Point(0, 0), this).x - viewport.getViewPosition().x
						+ table.getCellRect(0, 0, true).x
				: SwingUtilities.convertPoint(names, new Point(0, 0), this).x;
		return left + UIScale.scale(8);
	}

	@Override
	public Dimension getPreferredSize() {
		return new Dimension(0, UIScale.scale(22));
	}

	@Override
	protected void paintComponent(Graphics g) {
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g2.setFont(table.getFont());
		CanvasPalette palette = CanvasPalette.current();
		int baseline = (getHeight() + g2.getFontMetrics().getAscent() - g2.getFontMetrics().getDescent()) / 2;
		boolean kept = keptNames() != null; // then the table's own first column has no width
		if (kept) {
			g2.setColor(palette.tableHeaderText());
			g2.drawString(word, wordLeft(), baseline);
		}
		int edge = SwingUtilities.convertPoint(viewport, new Point(0, 0), this).x;
		g2.clipRect(edge, 0, viewport.getWidth(), getHeight()); // nothing beside the table, when it is scrolled sideways
		int left = edge - viewport.getViewPosition().x;
		for (int column = 0; column < table.getColumnCount(); column++) {
			Rectangle cell = table.getCellRect(0, column, true);
			String text = column == 0 ? (kept ? null : word) : totalOf(column);
			if (text == null) {
				continue;
			}
			boolean warned = CptTableStyle.isColumnWarned(table, column);
			g2.setColor(warned ? palette.warning() : palette.tableHeaderText());
			int width = g2.getFontMetrics().stringWidth(text);
			int x = left + cell.x + (column == 0 ? UIScale.scale(8) : cell.width - width - UIScale.scale(8));
			g2.drawString(text, x, baseline);
		}
		g2.dispose();
	}
}
