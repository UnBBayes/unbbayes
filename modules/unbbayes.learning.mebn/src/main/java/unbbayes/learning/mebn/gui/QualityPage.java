package unbbayes.learning.mebn.gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.LayoutManager;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumn;

import unbbayes.draw.CanvasPalette;
import unbbayes.learning.mebn.gui.HeldOutResults.Column;
import unbbayes.learning.mebn.gui.HeldOutResults.Gain;
import unbbayes.learning.mebn.gui.HeldOutResults.Label;
import unbbayes.learning.mebn.gui.QualityWords.Card;

/**
 * How well the learned model predicts rows it hadn't seen (#3021; pictures 08, 09, 18 and 19 of docs/design/mebn-learning-0.3.md): the answer in one
 * sentence, the columns with their gains, what not to rely on, and a few questions. All its words and numbers are {@link QualityWords}'.
 */
final class QualityPage extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What the user has open, kept when the page is built again for a new theme. */
	static final class Open {
		/** The column and the value picked by. */
		int column, value;
		/** Whether every untested column is named. */
		boolean all;
	}

	private static final int ROW = 34;

	private final QualityWords say;
	private final Open open;
	private final JPanel cards = Ui.panel(new BorderLayout());

	QualityPage(QualityWords say, Open open) {
		super(new BorderLayout());
		this.say = say;
		this.open = open;
		setOpaque(false);
		setName("qualityPage");
		CanvasPalette p = Ui.palette();
		JLabel headline = Ui.flowing(QualityWords.html(say.headline()), Font.BOLD, Ui.TITLE, p.text());
		headline.setName("qualityHeadline");
		List<JComponent> parts = new ArrayList<JComponent>(Arrays.asList(headline, Ui.gap(3), Ui.flowing(QualityWords.html(say.line()), Font.PLAIN, Ui.BODY, p.mutedText()), Ui.gap(12)));
		if (say.waiting(false) != null) {
			JPanel card = Ui.card(true, texts(say.waiting(false)));
			card.setName("qualityWaiting");
			parts.add(card);
			parts.add(Ui.gap(12));
		}
		if (!say.strip().isEmpty()) {
			parts.add(strip(say.strip()));
			parts.add(Ui.gap(12));
		}
		if (!say.results.tested().isEmpty()) {
			parts.add(table());
			parts.add(Ui.gap(12));
		}
		Card message = say.message();
		if (message != null) {
			JPanel card = Ui.card(say.isWarning(), texts(message));
			card.setName("qualityMessage");
			parts.add(card);
			parts.add(Ui.gap(12));
		}
		cards.setName("qualityCards");
		parts.add(cards);
		for (String note : say.notes()) {
			if (note.equals(say.status())) {
				continue; // it is at the bottom of the window
			}
			parts.add(Ui.flowing(QualityWords.html(note), Font.PLAIN, Ui.SMALL, p.mutedText()));
			parts.add(Ui.gap(4));
		}
		showCards();
		JPanel sheet = Ui.pad(new StartPage.Sheet(), 16, 18, 14, 18);
		sheet.add(Ui.column(parts.toArray(new JComponent[0])), BorderLayout.NORTH);
		JScrollPane page = new JScrollPane(sheet);
		page.setBorder(BorderFactory.createEmptyBorder());
		page.getVerticalScrollBar().setUnitIncrement(16);
		add(page);
	}

	private static JComponent[] texts(Card card) {
		List<JComponent> parts = new ArrayList<JComponent>();
		if (card.title != null) {
			parts.add(Ui.text(card.title, Font.BOLD, Ui.SECTION, Ui.palette().text()));
		}
		for (String text : card.text) {
			if (!parts.isEmpty()) {
				parts.add(Ui.gap(6));
			}
			parts.add(Ui.flowing(QualityWords.html(text), Font.PLAIN, Ui.BODY, Ui.palette().text()));
		}
		return parts.toArray(new JComponent[0]);
	}

	// ---- the strip of periods

	private JComponent strip(final List<Card> parts) {
		final double learn = say.results.dates.learn.size(), test = say.results.dates.test.size();
		final double share = Math.min(.68, Math.max(.4, learn / (learn + test))); // in proportion, as far as the words fit
		JPanel strip = new JPanel(null) {
			private static final long serialVersionUID = 1L;

			@Override
			public void doLayout() {
				int left = (int) ((getWidth() - 6) * share);
				getComponent(0).setBounds(0, 0, left, getHeight());
				getComponent(1).setBounds(left + 6, 0, getWidth() - left - 6, getHeight());
			}

			@Override
			public Dimension getPreferredSize() {
				return new Dimension(400, Math.max(getComponent(0).getPreferredSize().height, getComponent(1).getPreferredSize().height));
			}

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		strip.setOpaque(false);
		strip.setName("qualityStrip");
		CanvasPalette p = Ui.palette();
		boolean again = say.isUsedAgain();
		strip.add(period(parts.get(0), p.nodeFill(), p.mutedText(), p.text(), 1f));
		strip.add(period(parts.get(1), again ? p.warningFill() : tint(p.accent(), p.nodeFill()), again ? p.warning() : p.accent(), again ? p.warning() : p.text(), 2f));
		return strip;
	}

	private static Color tint(Color c, Color over) {
		return new Color((c.getRed() + 6 * over.getRed()) / 7, (c.getGreen() + 6 * over.getGreen()) / 7, (c.getBlue() + 6 * over.getBlue()) / 7);
	}

	private static JPanel period(Card part, final Color fill, final Color line, Color title, final float width) {
		JPanel box = new JPanel(new BorderLayout()) {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = Ui.smooth(g0);
				RoundRectangle2D r = new RoundRectangle2D.Double(width / 2, width / 2, getWidth() - width, getHeight() - width, 10, 10);
				g.setColor(fill);
				g.fill(r);
				g.setColor(line);
				g.setStroke(new BasicStroke(width));
				g.draw(r);
				g.dispose();
			}
		};
		box.setOpaque(false);
		box.add(Ui.column(Ui.flowing(QualityWords.html(part.title), Font.BOLD, Ui.BODY, title), Ui.gap(3),
				Ui.flowing(QualityWords.html(part.text.get(0)), Font.PLAIN, Ui.SMALL, Ui.palette().text())), BorderLayout.NORTH);
		return Ui.pad(box, 10, 12, 10, 12);
	}

	// ---- the table

	private JComponent table() {
		boolean random = !say.results.randomDays.isEmpty();
		List<String> heads = new ArrayList<String>(Arrays.asList(say.head("column"), say.head("prediction"), say.gainHead(), say.head("testedOn"), say.head("chart")));
		if (random) {
			heads.add(say.head("random"));
		}
		final Gains gains = new Gains(say, heads);
		JPanel all = new JPanel(new BorderLayout()) {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		all.add(gains.getTableHeader(), BorderLayout.NORTH);
		all.add(gains);
		all.setBorder(BorderFactory.createLineBorder(Ui.palette().nodeBorder()));
		return all;
	}

	/** The columns, the largest gain first. Its keyboard focus is an outline, as the list of runs has. */
	private static final class Gains extends JTable {
		private static final long serialVersionUID = 1L;
		private static final int CHART = 4;

		private final List<Column> rows;
		private final QualityWords say;
		/** The least and the largest gain of the chart, with zero between them. */
		private final double least, most;

		Gains(final QualityWords say, final List<String> heads) {
			this.say = say;
			this.rows = say.results.tested();
			double min = 0, max = 0;
			for (Column c : rows) {
				if (c.label != Label.NO_BETTER && c.given != null) {
					min = Math.min(min, c.given.low == null ? c.given.mean : c.given.low);
					max = Math.max(max, c.given.high == null ? c.given.mean : c.given.high);
				}
			}
			least = min;
			most = max;
			setModel(new AbstractTableModel() {
				private static final long serialVersionUID = 1L;

				public int getRowCount() {
					return rows.size();
				}

				public int getColumnCount() {
					return heads.size();
				}

				@Override
				public String getColumnName(int column) {
					return heads.get(column);
				}

				public Object getValueAt(int row, int column) {
					Column c = rows.get(row);
					return column == 0 ? say.name(c.name) : column == 1 ? say.label(c) : column == 2 ? say.gain(c) : column == 3 ? say.testedOn(c) : column == CHART ? "" : say.random(c);
				}
			});
			setName("qualityTable");
			setRowHeight(ROW);
			setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
			setShowGrid(false);
			setIntercellSpacing(new Dimension(0, 0));
			setBackground(Ui.palette().nodeFill());
			setFillsViewportHeight(false);
			getTableHeader().setReorderingAllowed(false);
			getTableHeader().setDefaultRenderer(new Head());
			setDefaultRenderer(Object.class, new Cell());
			putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
			addFocusListener(Ui.repainter(this));
			// Tab leaves the table: it has nothing to edit
			setFocusTraversalKeys(java.awt.KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
			setFocusTraversalKeys(java.awt.KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
			getAccessibleContext().setAccessibleName(say.headline());
			for (int i = 0; i < heads.size(); i++) {
				if (i != CHART) { // the chart takes the rest
					TableColumn column = getColumnModel().getColumn(i);
					int width = getFontMetrics(Ui.font(Font.BOLD, Ui.SMALL)).stringWidth(heads.get(i));
					for (int row = 0; row < rows.size(); row++) {
						width = Math.max(width, getFontMetrics(Ui.font(i == 0 ? Font.BOLD : Font.PLAIN, Ui.BODY)).stringWidth(String.valueOf(getValueAt(row, i))));
					}
					column.setPreferredWidth(Math.min(width + 24, 280));
					column.setMinWidth(60);
					column.setMaxWidth(Math.min(width + 24, 280));
				} else {
					getColumnModel().getColumn(i).setMinWidth(110);
				}
			}
		}

		@Override
		public boolean isCellEditable(int row, int column) {
			return false;
		}

		@Override
		protected void paintComponent(Graphics g0) {
			super.paintComponent(g0);
			if (isFocusOwner()) {
				Graphics2D g = Ui.smooth(g0);
				g.setColor(Ui.palette().text());
				g.setStroke(new BasicStroke(2f));
				g.draw(new RoundRectangle2D.Double(1, Math.max(0, getSelectedRow()) * ROW + 1, getWidth() - 2, ROW - 2, 6, 6));
				g.dispose();
			}
		}

		private static final class Head extends DefaultTableCellRenderer {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
				super.getTableCellRendererComponent(table, value, false, false, row, column);
				setFont(Ui.font(Font.BOLD, Ui.SMALL));
				setForeground(Ui.palette().text());
				setBackground(Ui.palette().tableHeader());
				setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.palette().divider()), BorderFactory.createEmptyBorder(6, 10, 6, 6)));
				return this;
			}
		}

		private final class Cell extends DefaultTableCellRenderer {
			private static final long serialVersionUID = 1L;
			/** The column whose range is drawn, or null in a cell with words. */
			private transient Column drawn;

			@Override
			public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
				putClientProperty("html.disable", Boolean.TRUE); // a column can be named like a tag
				super.getTableCellRendererComponent(table, value, false, false, row, column);
				CanvasPalette p = Ui.palette();
				Column c = rows.get(row);
				drawn = column == CHART ? c : null;
				setFont(Ui.font(column == 0 || column == 1 && c.label == Label.WORSE ? Font.BOLD : Font.PLAIN, Ui.BODY));
				setForeground(column == 1 && c.label == Label.WORSE ? p.warning() : column > CHART ? p.mutedText() : p.text());
				setBackground(p.nodeFill());
				setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, row + 1 < rows.size() ? 1 : 0, 0, p.divider()), BorderFactory.createEmptyBorder(0, 10, 0, 6)));
				setToolTipText(column == 0 ? c.name : column == CHART ? null : String.valueOf(value));
				getAccessibleContext().setAccessibleName(column == 0 ? say.spoken(c) : column == CHART ? say.gain(c) : String.valueOf(value));
				return this;
			}

			@Override
			protected void paintComponent(Graphics g0) {
				super.paintComponent(g0);
				if (drawn == null) {
					return;
				}
				Graphics2D g = Ui.smooth(g0);
				CanvasPalette p = Ui.palette();
				double room = getWidth() - 40, scale = most > least ? room / (most - least) : 0, zero = most > least ? 20 - least * scale : getWidth() / 2.0, y = getHeight() / 2.0;
				g.setColor(p.mutedText());
				g.setStroke(new BasicStroke(1f));
				g.draw(new Line2D.Double(zero, 0, zero, getHeight()));
				if (drawn.label == Label.NO_BETTER || drawn.given == null) {
					Ellipse2D ring = new Ellipse2D.Double(zero - 5, y - 5, 10, 10);
					g.setColor(p.nodeFill());
					g.fill(ring);
					g.setColor(p.mutedText());
					g.setStroke(new BasicStroke(1.8f));
					g.draw(ring);
				} else {
					Gain gain = drawn.given;
					g.setColor(drawn.label == Label.BETTER ? p.accent() : drawn.label == Label.WORSE ? p.warning() : p.mutedText());
					g.setStroke(Ui.line(2.6f));
					if (gain.low != null && gain.high != null) {
						g.draw(new Line2D.Double(zero + gain.low * scale, y, zero + gain.high * scale, y));
					}
					g.fill(new Ellipse2D.Double(zero + gain.mean * scale - 5, y - 5, 10, 10));
				}
				g.dispose();
			}
		}
	}

	// ---- the cards

	/** Builds the cards; <i>and 9 more</i> opens the whole list of untested columns in place. */
	private void showCards() {
		boolean focused = Ui.focusedIn(cards) != null;
		cards.removeAll();
		List<JComponent> rows = new ArrayList<JComponent>();
		List<List<Card>> all = new ArrayList<List<Card>>(say.cards(open.all));
		boolean picks = !say.pickColumns().isEmpty();
		for (int i = 0; i < all.size(); i++) {
			List<JPanel> row = new ArrayList<JPanel>();
			if (picks && i == all.size() - 1) { // the last row has the questions
				row.add(pickCard());
			}
			for (Card card : all.get(i)) {
				List<JComponent> parts = new ArrayList<JComponent>(Arrays.asList(texts(card)));
				if (!open.all && say.notNamed() > 0 && card.title.equals(untestedTitle())) {
					JButton more = Ui.link(say.say("more", String.valueOf(say.notNamed())));
					more.setName("moreUntested");
					more.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 4)); // in line with the names above it
					more.addActionListener(new ActionListener() {
						public void actionPerformed(ActionEvent e) {
							open.all = true;
							showCards();
						}
					});
					parts.add(3, more); // under the names
				}
				row.add(Ui.card(false, parts.toArray(new JComponent[0])));
			}
			JPanel line = new Row(new GridLayout(1, 0, 12, 0));
			for (JPanel card : row) {
				line.add(card);
			}
			rows.add(line);
			rows.add(Ui.gap(12));
		}
		cards.add(Ui.column(rows.toArray(new JComponent[0])));
		cards.revalidate();
		cards.repaint();
		if (focused) {
			Component next = afterTheList();
			if (next != null) {
				next.requestFocusInWindow();
			}
		}
	}

	/** @return what gets the keyboard when the link to the whole list is gone: the next control, or the table when there is none */
	Component afterTheList() {
		Component pick = Ui.named(this, "pickColumn");
		return pick != null ? pick : Ui.named(this, "qualityTable");
	}

	private String untestedTitle() {
		return say.say(say.results.isLater() ? "untested.title." + say.results.dates.unit : "untested.title");
	}

	/** As wide as the page and as high as its highest card. */
	private static final class Row extends JPanel {
		private static final long serialVersionUID = 1L;

		Row(LayoutManager layout) {
			super(layout);
			setOpaque(false);
		}

		@Override
		public Dimension getMaximumSize() {
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}

	private JPanel pickCard() {
		final List<Column> columns = say.pickColumns();
		open.column = Math.min(open.column, columns.size() - 1);
		final JComboBox<String> column = combo("pickColumn", "pick.column"), value = combo("pickValue", "pick.value");
		for (Column c : columns) {
			column.addItem(say.name(c.name));
		}
		final JLabel answer = Ui.flowing(" ", Font.PLAIN, Ui.BODY, Ui.palette().text()), limit = Ui.flowing(" ", Font.PLAIN, Ui.SMALL, Ui.palette().mutedText());
		answer.setName("pickAnswer");
		limit.setName("pickLimit");
		final Runnable tell = new Runnable() {
			public void run() {
				Column c = columns.get(open.column);
				Ui.flow(answer, QualityWords.html(say.pick(c, open.value)));
				Ui.flow(limit, QualityWords.hasGroups(c) ? QualityWords.html(say.say("pick.limit")) : "");
				limit.setVisible(QualityWords.hasGroups(c));
			}
		};
		final Runnable fill = new Runnable() {
			public void run() {
				List<String> names = say.values(columns.get(open.column));
				int wanted = Math.min(open.value, names.size() - 1);
				value.setModel(new javax.swing.DefaultComboBoxModel<String>(names.toArray(new String[0])));
				value.setSelectedIndex(wanted);
				open.value = wanted;
				tell.run();
			}
		};
		column.setSelectedIndex(open.column);
		fill.run();
		column.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				if (column.getSelectedIndex() != open.column) {
					open.column = column.getSelectedIndex();
					open.value = 0;
					fill.run();
				}
			}
		});
		value.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				open.value = Math.max(0, value.getSelectedIndex());
				tell.run();
			}
		});
		JPanel card = Ui.card(false, Ui.text(say.say("pick.title"), Font.BOLD, Ui.SECTION, Ui.palette().text()), Ui.gap(6), column, Ui.gap(6), Ui.row(6, Ui.body("="), value), Ui.gap(8), answer,
				Ui.gap(4), limit);
		card.setName("pickCard");
		return card;
	}

	private JComboBox<String> combo(String name, String spoken) {
		JComboBox<String> box = new JComboBox<String>() {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getMaximumSize() {
				return new Dimension(260, getPreferredSize().height);
			}

			@Override
			public Dimension getMinimumSize() { // a long value must not make the page wider
				return new Dimension(80, getPreferredSize().height);
			}
		};
		box.setName(name);
		box.setFont(Ui.font(Font.PLAIN, Ui.BODY));
		box.getAccessibleContext().setAccessibleName(say.say(spoken));
		box.setRenderer(new javax.swing.DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index, boolean selected, boolean focus) {
				putClientProperty("html.disable", Boolean.TRUE);
				return super.getListCellRendererComponent(list, value, index, selected, focus);
			}
		});
		return box;
	}
}
