package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import unbbayes.draw.CanvasPalette;
import unbbayes.learning.mebn.gui.ReviewModel.Joined;
import unbbayes.learning.mebn.gui.ReviewModel.Row;
import unbbayes.learning.mebn.gui.ReviewModel.Table;
import unbbayes.learning.mebn.gui.ReviewModel.Way;

/**
 * What a run learned, and why (#3022; pictures 10, 11, 22 and 23 of docs/design/mebn-learning-0.3.md): the model as a picture or as a list, and beside it what
 * supports the chosen arc, with its table. All its words and numbers are {@link ReviewWords}'.
 */
final class ReviewPage extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Above this many columns, or this many arcs, the page opens on the list. */
	static final int PICTURE = 30, PICTURE_ARCS = 24;
	/** With more values than this, a column's table needs more room than the panel has. */
	private static final int HEADS = 4;
	static final int PANEL = 360;
	/** What a table has of it. */
	private static final int ROOM = PANEL - 46;

	/** What the user has open, kept when the page is built again. */
	static final class Open {
		/** The chosen arc, or -1 before one was chosen. */
		int arc = -1;
		/** Whether the list is shown, or null when the user hasn't said. */
		Boolean list;
		/** Whether the links are shown on which the most common value wasn't tried. */
		boolean notTried;
		/** For each path, the values of the other parents that its table is shown for. */
		final Map<Way, int[]> others = new HashMap<Way, int[]>();
	}

	/** What the page asks of the window. */
	interface Actions {
		/** @return whether this run can be learned again with other choices: its tables are still there. Without it the page only shows */
		boolean isAgain();

		/** @return whether something can be learned again now: not while a run goes on */
		boolean canLearn();

		/** Learns again without an arc. */
		void remove(Way way);

		/** Learns again with another of the paths that lead to the same rows. */
		void use(Way way, List<String> links);

		/** Learns again without a column. */
		void leaveOut(String column);

		/** Shows a column's whole table. */
		void allRows(ReviewWords say, String column);
	}

	private final ReviewWords say;
	private final ReviewModel model;
	private final Open open;
	private final Actions actions;
	private final JPanel arcs = Ui.panel(new BorderLayout()), panel = Ui.panel(new BorderLayout());
	private ModelPicture picture;
	private JTable list;
	private List<Integer> order;

	ReviewPage(ReviewWords say, Open open, Actions actions) {
		super(new BorderLayout(0, 12));
		this.say = say;
		this.model = say.model;
		this.open = open;
		this.actions = actions;
		setOpaque(false);
		setName("reviewPage");
		Ui.pad(this, 16, 18, 14, 18);
		CanvasPalette p = Ui.palette();
		JLabel title = Ui.text(say.say("title"), Font.BOLD, Ui.TITLE, p.text());
		JLabel line = Ui.flowing(PageWords.html(say.say(model.arcs.isEmpty() ? "none" : "line")), Font.PLAIN, Ui.BODY, p.mutedText());
		line.setName("reviewLine");
		JPanel head = Ui.panel(new BorderLayout(12, 0));
		head.add(Ui.column(title, Ui.gap(3), line));
		add(head, BorderLayout.NORTH);
		add(arcs);
		if (say.notTried() != null) {
			add(notTried(), BorderLayout.SOUTH);
		}
		if (model.arcs.isEmpty()) {
			showPicture();
			return;
		}
		head.add(views(), BorderLayout.EAST);
		add(panel, BorderLayout.EAST);
		if (open.arc < 0) {
			open.arc = isList() ? say.weakestFirst().get(0) : 0;
		}
		showArcs();
		showPanel();
	}

	private boolean isList() {
		return open.list == null ? model.columns.size() > PICTURE || model.arcs.size() > PICTURE_ARCS : open.list;
	}

	// ---- the arcs

	private JComponent views() {
		return views(say.words, isList(), new Shown() {
			public void as(boolean asList) {
				open.list = asList;
				showArcs();
			}
		});
	}

	/** What happens when the user chooses between the picture and the list. */
	interface Shown {
		void as(boolean list);
	}

	/** The two buttons <i>Picture</i> and <i>List</i>. */
	static JComponent views(ResourceBundle words, boolean list, final Shown shown) {
		JPanel both = Ui.row(0);
		ButtonGroup group = new ButtonGroup();
		for (final boolean asList : new boolean[] { false, true }) {
			final JToggleButton b = new JToggleButton(words.getString(asList ? "review.list" : "review.picture"), asList == list);
			b.setName(asList ? "asList" : "asPicture");
			b.setFont(Ui.font(Font.PLAIN, Ui.BODY));
			b.getAccessibleContext().setAccessibleDescription(words.getString("review.show"));
			// not a listener for clicks: with an arrow key, Java selects the other button of the group without one
			b.addItemListener(new ItemListener() {
				public void itemStateChanged(ItemEvent e) {
					if (e.getStateChange() == ItemEvent.SELECTED) {
						shown.as(asList);
					}
				}
			});
			group.add(b);
			both.add(b);
		}
		JPanel top = Ui.panel(new BorderLayout());
		top.add(both, BorderLayout.SOUTH);
		return top;
	}

	/** The line that says where the most common value wasn't tried (#3684). It opens the reason and the links. */
	private JComponent notTried() {
		final JPanel links = Ui.panel(new BorderLayout());
		links.setName("notTriedLinks");
		List<JComponent> lines = new ArrayList<JComponent>();
		lines.add(small(say.say("notTried.text"), false));
		for (String link : say.notTriedLinks()) {
			lines.add(Ui.gap(3));
			lines.add(small("• " + link, false));
		}
		JPanel sheet = Ui.pad(new StartPage.Sheet(), 0, 0, 0, 0);
		sheet.add(Ui.column(lines.toArray(new JComponent[0])), BorderLayout.NORTH);
		final JScrollPane scroll = new JScrollPane(sheet, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER) {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getPreferredSize() { // the arcs keep their place when there are many links
				return new Dimension(100, Math.min(120, super.getPreferredSize().height));
			}
		};
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.setOpaque(false);
		scroll.getViewport().setOpaque(false);
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		links.add(scroll);
		links.setVisible(open.notTried);
		final JButton which = Ui.link(say.notTried());
		which.setName("notTried");
		which.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 4)); // in line with the text below it
		which.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				open.notTried = !open.notTried;
				links.setVisible(open.notTried);
				revalidate();
				repaint();
			}
		});
		return Ui.column(which, links);
	}

	private void showArcs() {
		arcs.removeAll();
		picture = null;
		list = null;
		if (isList()) {
			showList();
		} else {
			showPicture();
		}
		arcs.revalidate();
		arcs.repaint();
	}

	private void showPicture() {
		List<ModelPicture.Arc> drawn = new ArrayList<ModelPicture.Arc>();
		for (Joined a : model.arcs) {
			drawn.add(new ModelPicture.Arc(a.parent, a.child, say.sign(a), !a.helps()));
		}
		picture = new ModelPicture(model.columns, say.cardLines(), drawn, new ModelPicture.Picked() {
			public void arc(int number) {
				choose(number);
			}
		});
		picture.setName("reviewPicture");
		picture.getAccessibleContext().setAccessibleName(say.say("picture.spoken"));
		picture.select(open.arc);
		JComponent legend = null;
		if (!model.arcs.isEmpty()) {
			List<JComponent> lines = new ArrayList<JComponent>();
			for (String s : say.legend()) {
				lines.add(Ui.flowing(PageWords.html(s).replace("     ", " &nbsp; &nbsp; "), Font.PLAIN, Ui.SMALL, Ui.palette().text()));
			}
			legend = Ui.column(lines.toArray(new JComponent[0]));
		}
		arcs.add(framed(picture, legend));
	}

	/** @param legend what is under the picture, or null */
	static JComponent framed(ModelPicture picture, JComponent legend) {
		JScrollPane scroll = new JScrollPane(picture);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getViewport().setBackground(Ui.palette().canvas());
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		scroll.getHorizontalScrollBar().setUnitIncrement(16);
		JPanel all = Ui.panel(new BorderLayout());
		all.add(scroll);
		if (legend != null) {
			JPanel under = Ui.filled(new BorderLayout(), Ui.palette().nodeFill());
			under.add(legend);
			all.add(Ui.edge(under, 1, 0, 0, 0, 7, 12), BorderLayout.SOUTH);
		}
		all.setBorder(BorderFactory.createLineBorder(Ui.palette().nodeBorder()));
		return all;
	}

	private void showList() {
		order = say.weakestFirst();
		final String[] heads = { say.say("list.arc"), say.say("list.support"), say.say("list.hidden"), say.say("list.found") };
		final List<List<String>> cells = new ArrayList<List<String>>();
		for (int arc : order) {
			cells.add(say.cells(model.arcs.get(arc)));
		}
		list = new Ui.RowTable(new AbstractTableModel() {
			private static final long serialVersionUID = 1L;

			public int getRowCount() {
				return cells.size();
			}

			public int getColumnCount() {
				return heads.length;
			}

			@Override
			public String getColumnName(int column) {
				return heads[column];
			}

			public Object getValueAt(int row, int column) {
				return cells.get(row).get(column);
			}
		});
		list.setName("reviewList");
		list.getAccessibleContext().setAccessibleName(say.say("title"));
		list.setRowHeight(32);
		list.setShowGrid(false);
		list.setIntercellSpacing(new Dimension(0, 0));
		list.setBackground(Ui.palette().nodeFill());
		list.setFillsViewportHeight(true);
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.getTableHeader().setReorderingAllowed(false);
		list.getTableHeader().setDefaultRenderer(new Ui.HeadCell());
		list.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus, int row, int column) {
				putClientProperty("html.disable", Boolean.TRUE); // a column can be named like a tag
				super.getTableCellRendererComponent(table, value, false, false, row, column);
				CanvasPalette p = Ui.palette();
				setFont(Ui.font(column == 0 ? Font.BOLD : Font.PLAIN, Ui.BODY));
				setForeground(p.text());
				setBackground(selected ? p.selectionFill() : p.nodeFill());
				setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, p.divider()), BorderFactory.createEmptyBorder(0, 10, 0, 6)));
				setToolTipText(Ui.escaped(String.valueOf(value)));
				getAccessibleContext().setAccessibleName(column == 0 ? say.spoken(model.arcs.get(order.get(row))) : String.valueOf(value));
				return this;
			}
		});
		int[] widths = { 236, 66, 156, 110 };
		for (int i = 0; i < widths.length; i++) {
			list.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
		}
		int row = order.indexOf(open.arc);
		list.setRowSelectionInterval(row, row);
		list.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
			public void valueChanged(ListSelectionEvent e) {
				if (!e.getValueIsAdjusting() && list.getSelectedRow() >= 0) {
					choose(order.get(list.getSelectedRow()));
				}
			}
		});
		JScrollPane scroll = new JScrollPane(list);
		scroll.setBorder(BorderFactory.createLineBorder(Ui.palette().nodeBorder()));
		scroll.getViewport().setBackground(Ui.palette().nodeFill());
		arcs.add(scroll);
	}

	private void choose(int arc) {
		if (arc == open.arc) {
			return;
		}
		open.arc = arc;
		if (picture != null) {
			picture.select(arc);
		}
		showPanel();
	}

	// ---- the chosen arc

	private void showPanel() {
		panel.removeAll();
		Joined arc = model.arcs.get(open.arc);
		List<JComponent> parts = new ArrayList<JComponent>();
		JLabel title = Ui.flowing(PageWords.html(say.title(arc)), Font.BOLD, Ui.SECTION, Ui.palette().text());
		title.setName("arcTitle");
		parts.add(title);
		for (int i = 0; i < arc.ways.size(); i++) {
			if (i > 0) {
				parts.add(Ui.gap(14));
				parts.add(Ui.edge(Ui.panel(new BorderLayout()), 1, 0, 0, 0, 0, 0));
			}
			way(arc.ways.get(i), arc.ways.size() > 1, parts);
		}
		String together = say.together(arc);
		if (together != null) {
			parts.add(Ui.gap(12));
			JPanel note = Ui.note(small(together, false));
			note.setName("arcTogether");
			parts.add(note);
		}
		if (actions.isAgain()) {
			parts.add(Ui.gap(8));
			JButton away = Ui.link(say.say("givesAway", say.name(arc.parent)));
			away.setName("givesAway");
			away.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 4)); // in line with the text above it
			canLearn(away);
			final String parent = arc.parent;
			away.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					actions.leaveOut(parent);
				}
			});
			parts.add(away);
		}
		beside(panel, parts, "arcPanel", PANEL);
	}

	/** Shows the parts in a card beside the picture or the list. */
	static void beside(JPanel panel, List<JComponent> parts, String name, int width) {
		JPanel sheet = Ui.pad(new StartPage.Sheet(), 0, 0, 0, 0);
		JPanel card = Ui.card(false, parts.toArray(new JComponent[0]));
		card.setName(name);
		sheet.add(card, BorderLayout.NORTH);
		JScrollPane scroll = new JScrollPane(sheet, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.setOpaque(false);
		scroll.getViewport().setOpaque(false);
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		scroll.setPreferredSize(new Dimension(width, 10));
		panel.add(scroll);
		Ui.pad(panel, 0, 12, 0, 0);
		panel.revalidate();
		panel.repaint();
	}

	/** What supports one path, and its table. */
	private void way(final Way w, boolean several, List<JComponent> parts) {
		if (w.atLeastOne || w.mostCommon) {
			section(parts, say.say("looksAt"), body(say.looksAt(w)));
		} else if (!w.facts.links.isEmpty()) {
			parts.add(Ui.gap(2));
			String path = say.path(w.facts.links);
			parts.add(small(path.substring(0, 1).toUpperCase(say.locale) + path.substring(1), true));
		}
		section(parts, say.supportTitle(w), small(say.say("support.text"), true));
		if (w.facts.helps) {
			section(parts, say.hiddenTitle(w), small(say.hidden(w), true));
		} else {
			parts.add(Ui.gap(10));
			parts.add(Ui.pad(Ui.card(true, bold(say.hiddenTitle(w)), Ui.gap(3), small(say.hidden(w), false)), 10, 12, 10, 12));
		}
		if (w.facts.tested) {
			parts.add(Ui.gap(4));
			parts.add(small(say.say("place"), true));
		}
		if (!w.facts.sameRows.isEmpty()) {
			equalPaths(w, parts);
		}
		table(w, parts);
		if (!actions.isAgain()) {
			return;
		}
		JButton remove = Ui.button(say.say(several ? "remove.path" : "remove"));
		remove.setName("remove");
		canLearn(remove);
		remove.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				actions.remove(w);
			}
		});
		parts.add(Ui.gap(12));
		parts.add(Ui.row(8, remove, Ui.push()));
	}

	/** While a run on the same tables goes on, a button that would start another one is off, and says why. */
	private void canLearn(JButton b) {
		b.setEnabled(actions.canLearn());
		b.setToolTipText(actions.canLearn() ? null : say.say("again.running"));
	}

	private void equalPaths(final Way w, List<JComponent> parts) {
		final List<List<String>> paths = new ArrayList<List<String>>(Arrays.asList(w.facts.links));
		paths.addAll(w.facts.sameRows);
		parts.add(Ui.gap(10));
		parts.add(bold(paths.size() == 2 ? say.say("equal") : say.say("equal.more", say.number(paths.size()))));
		if (!actions.isAgain()) {
			for (List<String> path : paths) {
				parts.add(Ui.gap(3));
				parts.add(body("• " + say.say("equal.path", say.name(w.facts.parent), say.path(path))));
			}
			parts.add(Ui.gap(3));
			parts.add(small(say.say("equal.text"), true));
			return;
		}
		final JButton use = Ui.button(say.say("use"));
		use.setName("usePath");
		use.setEnabled(false); // the model has the first one
		ButtonGroup group = new ButtonGroup();
		final int[] chosen = { 0 };
		for (int i = 0; i < paths.size(); i++) {
			final int number = i;
			String said = say.say("equal.path", say.name(w.facts.parent), say.path(paths.get(i)));
			final JRadioButton path = new JRadioButton("", i == 0);
			path.setName("path" + i);
			path.setOpaque(false);
			path.setVerticalAlignment(JRadioButton.TOP);
			path.getAccessibleContext().setAccessibleName(said);
			JLabel text = body(said); // a radio button's own text doesn't wrap
			text.addMouseListener(new java.awt.event.MouseAdapter() {
				@Override
				public void mousePressed(java.awt.event.MouseEvent e) {
					path.doClick(0);
				}
			});
			path.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					chosen[0] = number;
					use.setEnabled(number > 0 && actions.canLearn());
				}
			});
			group.add(path);
			parts.add(Ui.gap(3));
			JPanel row = Ui.panel(new BorderLayout(4, 0));
			row.add(path, BorderLayout.WEST);
			row.add(text);
			parts.add(row);
		}
		use.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				actions.use(w, paths.get(chosen[0]));
			}
		});
		parts.add(Ui.gap(3));
		parts.add(small(PageWords.join(say.say("equal.text"), say.say("equal.pick")), true));
		parts.add(Ui.gap(6));
		parts.add(Ui.row(8, use, Ui.push()));
	}

	// ---- its table

	private void table(final Way w, List<JComponent> parts) {
		final Table table = model.tableOf(w.facts.child);
		if (!open.others.containsKey(w)) {
			open.others.put(w, table.mostCases(w.place));
		}
		final int[] chosen = open.others.get(w);
		parts.add(Ui.gap(12));
		parts.add(bold(say.tableTitle(w)));
		final JPanel lines = Ui.panel(new BorderLayout());
		lines.setName("arcTable");
		String others = say.others(w);
		if (others != null) {
			parts.add(Ui.gap(2));
			parts.add(small(others, true));
			for (final Way other : table.parents) {
				if (other == w) {
					continue;
				}
				final JComboBox<String> values = Ui.combo("when" + other.place, say.when(other));
				for (String v : say.values(other)) {
					values.addItem(v);
				}
				values.setSelectedIndex(chosen[other.place]);
				values.addActionListener(new ActionListener() {
					public void actionPerformed(ActionEvent e) {
						chosen[other.place] = values.getSelectedIndex();
						lines(w, table, chosen, lines);
					}
				});
				parts.add(Ui.gap(6));
				parts.add(small(say.when(other), false));
				parts.add(Ui.gap(2));
				parts.add(Ui.row(0, values, Ui.push()));
			}
		}
		lines(w, table, chosen, lines);
		parts.add(Ui.gap(8));
		parts.add(lines);
		String none = say.noneCounts(w), few = say.few(table);
		if (none != null) {
			parts.add(Ui.gap(4));
			parts.add(small(none, true));
		}
		if (few != null) {
			parts.add(Ui.gap(4));
			parts.add(small(few, false));
		}
		if (table.parents.size() > 1 || model.states(w.facts.child).names.size() > HEADS) {
			JButton all = Ui.link(say.say("allRows", say.number(table.rows.size())));
			all.setName("allRows");
			all.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 4));
			all.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					actions.allRows(say, w.facts.child);
				}
			});
			parts.add(Ui.gap(4));
			parts.add(all);
		}
	}

	/** The lines of the table for the values of the other parents that are chosen. Only the longest heads are cut to fit; with too many values, the table scrolls, and its cases come first. */
	private void lines(Way w, Table table, int[] chosen, JPanel into) {
		into.removeAll();
		List<String> heads = say.heads(w.facts.child), values = say.shortValues(w), whole = say.values(w);
		boolean wide = heads.size() > HEADS;
		int[] widths = new int[heads.size() + 2];
		int cases = wide ? 1 : widths.length - 1, first = wide ? 2 : 1, room = ROOM;
		Object[] head = new Object[widths.length];
		head[0] = "";
		int names = 54;
		for (String v : values) {
			names = Math.max(names, getFontMetrics(Ui.font(Font.PLAIN, Ui.BODY)).stringWidth(v) + 9);
		}
		widths[0] = Math.min(100, names);
		List<Row> shown = table.rowsOf(w.place, chosen);
		widths[cases] = Ui.text(say.say("cases"), Font.BOLD, Ui.SMALL, Ui.palette().text()).getPreferredSize().width + 9;
		for (Row r : shown) {
			widths[cases] = Math.max(widths[cases], Ui.text(say.cases(r), Font.PLAIN, Ui.BODY, Ui.palette().text()).getPreferredSize().width + 9);
		}
		room -= widths[0] + widths[cases];
		int[] needs = new int[heads.size()];
		for (int i = 0; i < heads.size(); i++) {
			JLabel h = Ui.text(heads.get(i), Font.BOLD, Ui.SMALL, Ui.palette().text());
			h.getAccessibleContext().setAccessibleName(say.value(w.facts.child, i));
			needs[i] = Math.max(43, h.getPreferredSize().width + 9);
			head[first + i] = h;
		}
		int most = wide ? 90 : mostFor(needs, room);
		for (int i = 0; i < needs.length; i++) {
			widths[first + i] = Math.min(needs[i], most);
		}
		int spare = ROOM - 12 - Arrays.stream(widths).sum(); // 12: the table's left margin and its border
		widths[0] = Math.min(names, widths[0] + Math.max(0, spare)); // a long name is cut only when no room is left
		head[cases] = say.say("cases");
		List<Object[]> rows = new ArrayList<Object[]>();
		if (w.atLeastOne) {
			java.util.Collections.reverse(shown); // at least one, then none
		}
		for (Row r : shown) {
			Object[] cells = new Object[widths.length];
			cells[0] = Ui.text(values.get(r.of[w.place]), Font.PLAIN, Ui.BODY, Ui.palette().text());
			for (int i = 0; i < r.parts.length; i++) {
				cells[first + i] = say.percent(r.parts[i]);
			}
			cells[cases] = say.cases(r);
			rows.add(cells);
		}
		final JPanel grid = Ui.grid(widths, 28, head, rows);
		for (int i = 0; i < heads.size(); i++) { // the long form of a group of numbers
			((JLabel) head[first + i]).setToolTipText(Ui.escaped(say.value(w.facts.child, i)));
		}
		for (int i = 0; i < shown.size(); i++) { // the long form of "sem House"
			int of = shown.get(i).of[w.place];
			if (!whole.get(of).equals(values.get(of))) {
				((JLabel) rows.get(i)[0]).setToolTipText(Ui.escaped(whole.get(of)));
			}
		}
		JScrollPane scroll = new JScrollPane(grid, ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED) {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getPreferredSize() {
				return new Dimension(100, grid.getPreferredSize().height + (grid.getPreferredSize().width > ROOM + 12 ? getHorizontalScrollBar().getPreferredSize().height : 0));
			}
		};
		scroll.setBorder(BorderFactory.createEmptyBorder());
		into.add(scroll);
		into.revalidate();
		into.repaint();
	}

	/** @return the width that the longest of these are cut to, so that all of them fit: the short ones keep their whole width */
	static int mostFor(int[] whole, int room) {
		int[] sorted = whole.clone();
		Arrays.sort(sorted);
		for (int i = 0; i < sorted.length; i++) {
			int each = Math.max(43, room / (sorted.length - i));
			if (sorted[i] > each) {
				return each;
			}
			room -= sorted[i];
		}
		return Integer.MAX_VALUE;
	}

	// ---- text

	static void section(List<JComponent> parts, String title, JComponent text) {
		parts.add(Ui.gap(10));
		parts.add(bold(title));
		parts.add(Ui.gap(2));
		parts.add(text);
	}

	static JLabel bold(String text) {
		return Ui.flowing(PageWords.html(text), Font.BOLD, Ui.BODY, Ui.palette().text());
	}

	static JLabel body(String text) {
		return Ui.flowing(PageWords.html(text), Font.PLAIN, Ui.BODY, Ui.palette().text());
	}

	static JLabel small(String text, boolean muted) {
		return Ui.flowing(PageWords.html(text), Font.PLAIN, Ui.SMALL, muted ? Ui.palette().mutedText() : Ui.palette().text());
	}
}
