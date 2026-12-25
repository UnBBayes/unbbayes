package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;

import unbbayes.draw.CanvasPalette;
import unbbayes.learning.mebn.gui.CompareResults.Attribute;
import unbbayes.learning.mebn.gui.CompareResults.Question;
import unbbayes.learning.mebn.gui.CompareWords.Card;

/**
 * How close the learned model came to the original (#3024; picture 16 of docs/design/mebn-learning-0.3.md): four answers, and under them every arc, every
 * attribute and every question. All its words and numbers are {@link CompareWords}'.
 */
final class ComparePage extends JPanel {
	private static final long serialVersionUID = 1L;

	private static final int ROW = 28;
	/** The distance that fills a bar's whole width, unless one is larger. One scale for most runs, so that their bars can be compared. */
	private static final double FULL = .2;

	private final CompareWords say;
	/** The distance that fills a bar in both lists. */
	private final double full;

	ComparePage(CompareWords say) {
		super(new BorderLayout());
		this.say = say;
		double most = FULL;
		for (Attribute a : say.results.attributes) {
			most = a.mean == null ? most : Math.max(most, a.mean);
		}
		for (Question q : say.results.questions) {
			most = q.apart == null ? most : Math.max(most, q.apart);
		}
		full = most;
		setOpaque(false);
		setName("comparePage");
		CanvasPalette p = Ui.palette();
		JLabel headline = Ui.flowing(PageWords.html(say.headline()), Font.BOLD, Ui.TITLE, p.text());
		headline.setName("compareHeadline");
		JLabel line = Ui.flowing(PageWords.html(say.line()), Font.PLAIN, Ui.BODY, p.mutedText());
		line.setName("compareLine");
		List<JComponent> parts = new ArrayList<JComponent>(Arrays.asList(headline, Ui.gap(3), line, Ui.gap(12), cards(), Ui.gap(12)));
		List<List<String>> arcs = say.arcRows();
		if (!arcs.isEmpty()) {
			parts.add(framed(new Rows("compareArcs", say.say("section.arcs"), Arrays.asList(say.say("head.arc"), say.say("head.result"), say.say("head.means")), arcs, null, null, null, full)));
			parts.add(Ui.gap(6));
		}
		notes(parts, say.arcNotes());
		List<Rows> bars = new ArrayList<Rows>();
		List<Attribute> compared = say.compared();
		if (!compared.isEmpty()) {
			List<List<String>> rows = new ArrayList<List<String>>();
			List<Double> shares = new ArrayList<Double>();
			List<String> tips = new ArrayList<String>();
			for (Attribute a : compared) {
				rows.add(Arrays.asList(a.name, say.percent(a.mean, 1), ""));
				shares.add(a.mean);
				tips.add(say.worst(a));
			}
			bars.add(new Rows("compareProbabilities", say.say("probabilities"), Arrays.asList(say.say("head.probabilitiesOf"), say.say("head.away"), ""), rows, shares, tips, say.say("tip"), full));
			parts.add(framed(bars.get(bars.size() - 1)));
			parts.add(Ui.gap(6));
		}
		notes(parts, say.probabilityNotes());
		if (!say.results.questions.isEmpty()) {
			List<List<String>> rows = new ArrayList<List<String>>();
			List<Double> shares = new ArrayList<Double>();
			List<String> tips = new ArrayList<String>();
			for (Question q : say.results.questions) {
				String none = q.apart == null ? say.noAnswer(q) : null;
				rows.add(Arrays.asList(CompareWords.question(q), none != null ? "–" : say.percent(q.apart, 1), none != null ? none : ""));
				shares.add(q.apart);
				tips.add(none);
			}
			bars.add(new Rows("compareAnswers", say.say("answers"), Arrays.asList(say.say("head.answersTo"), say.say("head.apart"), ""), rows, shares, tips, say.say("tip"), full));
			parts.add(framed(bars.get(bars.size() - 1)));
			parts.add(Ui.gap(6));
		}
		notes(parts, say.answerNotes());
		for (int column = 0; column < 2; column++) { // the bars of both lists start at the same place
			int width = 0;
			for (Rows list : bars) {
				width = Math.max(width, list.getColumnModel().getColumn(column).getPreferredWidth());
			}
			for (Rows list : bars) {
				list.getColumnModel().getColumn(column).setMaxWidth(width);
				list.getColumnModel().getColumn(column).setPreferredWidth(width);
			}
		}
		JPanel sheet = Ui.pad(new StartPage.Sheet(), 16, 18, 14, 18);
		sheet.add(Ui.column(parts.toArray(new JComponent[0])), BorderLayout.NORTH);
		JScrollPane page = new JScrollPane(sheet);
		page.setBorder(BorderFactory.createEmptyBorder());
		page.getVerticalScrollBar().setUnitIncrement(16);
		add(page);
	}

	private static void notes(List<JComponent> parts, List<String> notes) {
		for (String note : notes) {
			JLabel label = Ui.flowing(PageWords.html(note), Font.PLAIN, Ui.SMALL, Ui.palette().mutedText());
			label.setName("compareNote");
			parts.add(label);
			parts.add(Ui.gap(6));
		}
		parts.add(Ui.gap(6));
	}

	private JComponent cards() {
		JPanel row = new JPanel(new GridLayout(1, 0, 12, 0)) {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		row.setOpaque(false);
		row.setName("compareCards");
		CanvasPalette p = Ui.palette();
		for (Card c : say.cards()) {
			JLabel title = Ui.flowing(PageWords.html(c.title), Font.PLAIN, Ui.SMALL, p.mutedText()), value = Ui.flowing(PageWords.html(c.value), Font.BOLD, Ui.HEADLINE, p.text());
			JPanel card = Ui.card(false, title, Ui.gap(3), value, Ui.gap(3), Ui.flowing(PageWords.html(c.text), Font.PLAIN, Ui.SMALL, p.mutedText()));
			if (c.distance) {
				String tip = say.say("tip");
				card.setToolTipText(tip);
				value.setToolTipText(tip); // a tooltip belongs to the innermost part that has one
				value.getAccessibleContext().setAccessibleDescription(tip);
			}
			row.add(card);
		}
		return row;
	}

	private static JComponent framed(Rows table) {
		JPanel all = new JPanel(new BorderLayout()) {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		all.add(table.getTableHeader(), BorderLayout.NORTH);
		all.add(table);
		all.setBorder(BorderFactory.createLineBorder(Ui.palette().nodeBorder()));
		return all;
	}

	/** One of the three lists, and that of {@link CheckReviewPage}. The last column takes the rest of the width; with {@code shares} it is a bar. */
	static final class Rows extends Ui.RowTable {
		private static final long serialVersionUID = 1L;

		private final transient List<List<String>> cells;
		private final transient List<Double> shares;
		private final transient List<String> tips;
		private final double full;

		/** @param tips what the last cell of each row says besides its bar, or null; @param distance the tooltip of the column with the distance */
		Rows(String name, String spoken, final List<String> heads, List<List<String>> cells, List<Double> shares, List<String> tips, final String distance, double full) {
			super(new DefaultTableModel(heads.toArray(), cells.size()) {
				private static final long serialVersionUID = 1L;

				@Override
				public boolean isCellEditable(int row, int column) {
					return false;
				}
			});
			this.cells = cells;
			this.shares = shares;
			this.tips = tips;
			this.full = full;
			for (int row = 0; row < cells.size(); row++) {
				for (int column = 0; column < heads.size(); column++) {
					setValueAt(cells.get(row).get(column), row, column);
				}
			}
			style(name, spoken, ROW);
			setDefaultRenderer(Object.class, new Cell());
			for (int column = 0; column + 1 < heads.size(); column++) {
				int width = getFontMetrics(Ui.font(Font.BOLD, Ui.SMALL)).stringWidth(heads.get(column));
				for (List<String> row : cells) {
					width = Math.max(width, getFontMetrics(Ui.font(Font.PLAIN, Ui.BODY)).stringWidth(row.get(column)));
				}
				TableColumn c = getColumnModel().getColumn(column);
				c.setMinWidth(50);
				c.setMaxWidth(Math.min(width + 28, 300));
				c.setPreferredWidth(Math.min(width + 28, 300));
			}
			if (distance != null) {
				final javax.swing.table.TableCellRenderer head = getTableHeader().getDefaultRenderer();
				getTableHeader().setDefaultRenderer(new javax.swing.table.TableCellRenderer() {
					public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
						Component c = head.getTableCellRendererComponent(table, value, selected, focus, row, column);
						((JComponent) c).setToolTipText(column == 1 ? distance : null);
						return c;
					}
				});
			}
		}

		private final class Cell extends DefaultTableCellRenderer {
			private static final long serialVersionUID = 1L;
			/** Null in a cell with words. */
			private transient Double bar;

			@Override
			public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
				putClientProperty("html.disable", Boolean.TRUE); // a name can look like a tag
				super.getTableCellRendererComponent(table, value, selected, false, row, column);
				boolean last = column + 1 == getColumnCount();
				bar = last && shares != null ? shares.get(row) : null;
				String text = cells.get(row).get(column), tip = last && tips != null && tips.get(row) != null ? tips.get(row) : text;
				setFont(Ui.font(Font.PLAIN, Ui.BODY));
				setForeground(Ui.palette().text());
				setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 6));
				setToolTipText(Ui.escaped(tip));
				getAccessibleContext().setAccessibleName(tip);
				return this;
			}

			@Override
			protected void paintComponent(Graphics g0) {
				super.paintComponent(g0);
				if (bar != null && bar > 0) {
					Graphics2D g = Ui.smooth(g0);
					g.setColor(Ui.palette().arc());
					g.fill(new RoundRectangle2D.Double(10, getHeight() / 2.0 - 4, Math.max(3, (getWidth() - 26) * bar / full), 8, 6, 6));
					g.dispose();
				}
			}
		}
	}
}
