package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.draw.CanvasPalette;

/**
 * The first step of learning from the user's own tables (#3019, docs/design/mebn-learning-0.3.md): the tables and how they link, or one card for each
 * thing that doesn't fit, with its choices and what they leave out. It shows what {@link TablesCheck} found and calculates nothing.
 */
final class DataPage extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What the page asks of the window. */
	interface Actions {
		void anotherFolder();

		void editKeys(String table);

		/** Opens <i>Edit keys…</i> for each table with a link that waits, one after the other. */
		void decideLinks();
	}

	private static final int SIDE = 300, SIDE_TEXT = 200, SHOWN_ROWS = 200;

	private enum View {
		TABLES, PROBLEMS, LEFT_OUT
	}

	private final DataWords say;
	private final TablesCheck tables;
	private final Actions actions;
	private final JPanel sheet = Ui.pad(new StartPage.Sheet(), 16, 18, 14, 18);
	private final JScrollPane scroll = new JScrollPane(sheet);
	private String selected;
	/** What the user asked to see, or null for what fits. */
	private View asked;
	private TablesCheck.Reading shown;
	private LinkMap map;
	private JPanel side;

	DataPage(DataWords say, TablesCheck tables, Actions actions) {
		super(new BorderLayout());
		this.say = say;
		this.tables = tables;
		this.actions = actions;
		setOpaque(false);
		setName("dataPage");
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		add(scroll);
		build();
	}

	/** The theme changed: the page is built again in its colours. */
	@Override
	public void updateUI() {
		super.updateUI();
		if (sheet != null) { // null while JPanel's constructor calls this
			sheet.setBackground(Ui.palette().canvas());
			scroll.setBorder(BorderFactory.createEmptyBorder());
			build();
		}
	}

	String getSelected() {
		return selected;
	}

	/** Shows what the program found, or that it is reading. While it reads, what was there stays, with its buttons off. */
	void refresh() {
		if (tables.isBusy() && shown != null) {
			enable(sheet, false);
		} else {
			build();
		}
	}

	private static void enable(Component c, boolean on) {
		if (c instanceof JButton || c instanceof JRadioButton) {
			c.setEnabled(on);
		}
		if (c instanceof JComponent) {
			for (Component child : ((JComponent) c).getComponents()) {
				enable(child, on);
			}
		}
	}

	/** @return what the status line says */
	String status() {
		TablesCheck.Reading reading = tables.getReading();
		if (tables.isBusy()) {
			JSONObject at = tables.getProgress();
			return at == null ? say.get("readingTables") : say.format("readingTable", at.optString("table"), at.optInt("number"), at.optInt("of"));
		}
		if (reading == null) {
			return say.get("checkFailed");
		}
		List<JSONObject> problems = reading.toCheck();
		int keys = reading.withoutKey().size();
		if (keys > 0) {
			return say.format("dataKeysMissing", keys);
		}
		if (!reading.isReady()) {
			return say.get("dataCant");
		}
		List<String> in = new ArrayList<String>();
		for (JSONObject p : problems) {
			if (!in.contains(p.getString("table"))) {
				in.add(p.getString("table"));
			}
		}
		List<JSONObject> all = reading.list("tables");
		int waiting = reading.waiting();
		return problems.isEmpty() ? waiting > 0 ? say.format("dataWaits", say.size(reading), waiting) : say.format("dataFine", say.size(reading)) : say.format("dataCheck", problems.size(), in.size() > 3 ? say.format("tablesOf", in.size()) : say.listed(in));
	}

	/** @return whether the next step can be opened */
	boolean canGoOn() {
		return !tables.isBusy() && tables.getReading() != null && tables.getReading().isReady();
	}

	private void build() {
		String focused = Ui.focusedIn(sheet);
		int at = scroll.getVerticalScrollBar().getValue();
		boolean same = shown != null && shown == tables.getReading();
		shown = tables.getReading();
		sheet.removeAll();
		map = null;
		side = null;
		CanvasPalette p = Ui.palette();
		View view = shown == null ? null : asked != null ? asked : shown.toCheck().isEmpty() ? View.TABLES : View.PROBLEMS;
		if (view == View.PROBLEMS && shown.toCheck().isEmpty() || view == View.LEFT_OUT && leftOut() == 0) {
			view = View.TABLES;
		}
		JLabel title = Ui.text(say.get(view == View.LEFT_OUT ? "leftOutTitle" : "dataTitle"), Font.BOLD, Ui.TITLE, p.text());
		boolean waits = shown != null && view == View.TABLES && trouble().isEmpty() && shown.waiting() > 0;
		JLabel line = waits ? Ui.body(line()) : Ui.wrapped(view == View.LEFT_OUT ? say.get("leftOutLine") : line(), 700, Ui.BODY, p.mutedText());
		line.setName("dataLine");
		JPanel rest = Ui.panel(new BorderLayout(0, 12));
		rest.add(source(), BorderLayout.NORTH);
		JPanel body = Ui.panel(new BorderLayout(14, 0));
		if (shown == null) {
			if (!tables.isBusy()) {
				body.add(top(failed()));
			}
		} else if (!trouble().isEmpty()) {
			body.add(top(trouble().toArray(new JComponent[0])));
		} else if (view == View.LEFT_OUT) {
			body.add(rowsLeftOut());
		} else if (view == View.PROBLEMS) {
			body.add(top(problems()));
			body.add(fixed(consequences()), BorderLayout.EAST);
		} else {
			chooseTable();
			JPanel left = Ui.panel(new BorderLayout(0, 12));
			left.add(tableList(), BorderLayout.NORTH);
			left.add(picture());
			side = Ui.panel(new BorderLayout());
			body.add(left);
			body.add(fixed(side), BorderLayout.EAST);
			inspect();
		}
		rest.add(body);
		if (waits) {
			line.setIcon(Ui.warning());
			line.setIconTextGap(8);
		}
		sheet.add(Ui.column(title, Ui.gap(3), !waits ? line : Ui.row(12, line, act(Ui.button(say.get("decideLink")), "decideLinks", new Runnable() {
			public void run() {
				actions.decideLinks();
			}
		}), Ui.push())), BorderLayout.NORTH);
		sheet.add(rest);
		sheet.revalidate();
		sheet.repaint();
		if (same) {
			scroll.getVerticalScrollBar().setValue(at);
		}
		if (focused != null) {
			Component again = focused.isEmpty() ? null : Ui.named(sheet, focused);
			if (again == null) {
				again = Ui.named(sheet, "editKeys");
			}
			if (again != null) {
				again.requestFocusInWindow();
			}
		}
	}

	private String line() {
		if (shown == null) {
			return say.get(tables.isBusy() ? "readingTables" : "dataLine");
		}
		if (nothing()) {
			return say.get(tables.getSource().isDirectory() ? "dataNoCsv" : "dataNoTables");
		}
		if (!trouble().isEmpty()) {
			return say.get(shown.list("files_not_read").isEmpty() ? "dataBlocked" : "dataUnread");
		}
		List<String> keys = shown.withoutKey();
		int n = shown.toCheck().size();
		return !keys.isEmpty() ? say.format("dataKeysFirst", keys.size() > 3 ? say.format("tablesOf", keys.size()) : say.listed(keys), keys.size()) : n > 0 ? say.format("dataDecide", n)
				: shown.waiting() > 0 ? say.format(noLinkUsed() ? "dataWaitAll" : "dataWait", shown.waiting()) : say.get("dataLine");
	}

	private boolean noLinkUsed() {
		for (JSONObject k : shown.list("links")) {
			if (k.optBoolean("used")) {
				return false;
			}
		}
		return true;
	}

	/** @return whether the folder or file has no tables at all; nothing is broken then */
	private boolean nothing() {
		return shown.list("tables").isEmpty() && !hasCsv();
	}

	private static JPanel top(JComponent... parts) {
		List<JComponent> all = new ArrayList<JComponent>();
		for (JComponent c : parts) {
			if (!all.isEmpty()) {
				all.add(Ui.gap(12));
			}
			c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
			all.add(c);
		}
		JPanel top = Ui.panel(new BorderLayout());
		top.add(Ui.column(all.toArray(new JComponent[0])), BorderLayout.NORTH);
		return top;
	}

	private static JComponent fixed(final JComponent c) {
		JPanel p = new JPanel(new BorderLayout()) {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getPreferredSize() {
				return new Dimension(SIDE, super.getPreferredSize().height);
			}
		};
		p.setOpaque(false);
		p.add(c);
		return p;
	}

	private JButton act(JButton b, String name, final Runnable what) {
		b.setName(name);
		b.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				what.run();
			}
		});
		return b;
	}

	private JButton readAgain(JButton b) {
		return act(b, "readAgain", new Runnable() {
			public void run() {
				tables.read();
			}
		});
	}

	private JButton show(String text, String name, final View view) {
		return act(Ui.link(text), name, new Runnable() {
			public void run() {
				asked = view;
				build();
			}
		});
	}

	// ---- where the tables come from

	private JPanel source() {
		List<JComponent> row = new ArrayList<JComponent>();
		row.add(Ui.text(say.get("folder"), Font.BOLD, Ui.BODY, Ui.palette().text()));
		File file = tables.getSource();
		if (!file.isDirectory()) {
			((JLabel) row.get(0)).setText(say.get("sqliteFile"));
		}
		JLabel name = Ui.body(file.getName());
		name.setToolTipText(Ui.escaped(file.getPath()));
		row.add(name);
		List<JComponent> parts = new ArrayList<JComponent>();
		if (shown != null) {
			int csv = 0;
			for (String f : shown.getCheck().optJSONObject("inputs") == null ? Collections.<String>emptySet() : shown.getCheck().getJSONObject("inputs").keySet()) {
				csv += f.toLowerCase(java.util.Locale.ROOT).endsWith(".csv") ? 1 : 0;
			}
			for (JSONObject f : shown.list("files_not_read")) {
				csv += f.getString("file").toLowerCase(java.util.Locale.ROOT).endsWith(".csv") ? 1 : 0;
			}
			row.add(Ui.caption(say.format("dotted", file.isDirectory() ? say.format("csvFiles", csv) : say.format("tablesOf", shown.list("tables").size()),
					say.get("keysFrom." + shown.getCheck().optString("keys_from", "none")))));
		}
		row.add(Ui.push());
		if (shown != null && trouble().isEmpty()) {
			row.add(act(Ui.button(say.get("editKeys")), "editKeys", new Runnable() {
				public void run() {
					List<String> missing = shown.withoutKey();
					chooseTable();
					actions.editKeys(missing.isEmpty() ? selected : missing.get(0));
				}
			}));
		}
		row.add(act(Ui.button(say.get("chooseAnother")), "chooseAnother", new Runnable() {
			public void run() {
				actions.anotherFolder();
			}
		}));
		parts.add(Ui.row(10, row.toArray(new JComponent[0])));
		List<String> others = shown == null ? Collections.<String>emptyList() : TablesCheck.strings(shown.getCheck().optJSONArray("files_not_listed"));
		if (!others.isEmpty()) {
			parts.add(Ui.gap(4));
			parts.add(Ui.wrapped(say.format("notListed", others.size(), DataWords.join(others, ", ")), 640, Ui.CAPTION, Ui.palette().mutedText()));
		}
		return Ui.pad(Ui.card(false, parts.toArray(new JComponent[0])), 9, 14, 9, 10);
	}

	// ---- what stops everything

	private JPanel failed() {
		String why = tables.getFailure();
		List<JComponent> parts = new ArrayList<JComponent>(Arrays.<JComponent>asList(heading(say.get("checkFailed")), Ui.gap(4), indented(why == null || why.isEmpty() ? say.get("checkFailedText") : why, "why"), Ui.gap(8)));
		JButton again = readAgain(Ui.button(say.get("readAgain")));
		parts.add(!tables.hasChoices() ? Ui.row(8, again) : Ui.row(8, again, act(Ui.button(say.get("startAnew")), "startAnew", new Runnable() {
			public void run() {
				tables.startAnew();
			}
		})));
		return Ui.card(true, parts.toArray(new JComponent[0]));
	}

	/** A card for each file that can't be read, or for what else stops the tables from being learned when no problem has a choice for it. */
	private List<JComponent> trouble() {
		List<JComponent> cards = new ArrayList<JComponent>();
		if (nothing()) {
			cards.add(Ui.card(true, heading(say.get(tables.getSource().isDirectory() ? "noCsv" : "noTables"))));
			return cards;
		}
		for (JSONObject f : shown.list("files_not_read")) {
			String why = f.optString("reason");
			cards.add(Ui.card(true, heading(say.format("fileUnread", f.getString("file"))), Ui.gap(4), indented(f.isNull("line") ? why : say.format("fileLine", f.getInt("line"), why), "why")));
		}
		if (!cards.isEmpty()) {
			cards.add(Ui.row(8, readAgain(Ui.button(say.get("readAgain")))));
		}
		return cards;
	}

	private boolean hasCsv() {
		String[] names = tables.getSource().isDirectory() ? tables.getSource().list() : null;
		for (String n : names == null ? new String[0] : names) {
			if (n.toLowerCase(java.util.Locale.ROOT).endsWith(".csv") || n.equals("database.json")) {
				return true;
			}
		}
		return !tables.getSource().isDirectory() && !shown.list("files_not_read").isEmpty() && !"sqlite".equals(shown.getCheck().optString("keys_from"));
	}

	private static JLabel heading(String text) {
		JLabel l = Ui.text(text, Font.BOLD, Ui.SECTION, Ui.palette().text());
		l.setIcon(Ui.warning());
		l.setIconTextGap(8);
		return l;
	}

	private static JComponent indented(String text, String name) {
		JLabel l = Ui.wrapped(text, 380, Ui.BODY, Ui.palette().text());
		l.setName(name);
		return Ui.pad(l, 0, 26, 0, 0);
	}

	// ---- one card for each problem

	private JComponent[] problems() {
		List<JComponent> cards = new ArrayList<JComponent>();
		int i = 0;
		for (JSONObject p : shown.toCheck()) {
			cards.add(TablesCheck.NO_KEY.equals(p.getString("problem")) ? keyCard(p, i++) : card(p, i++));
		}
		if (shown.withoutKey().isEmpty() && !shown.isReady()) { // each problem has its choice, and still nothing can be learned
			List<JComponent> parts = new ArrayList<JComponent>(Arrays.<JComponent>asList(heading(say.get("blockedTitle"))));
			for (String why : TablesCheck.strings(shown.getCheck().optJSONArray("to_settle"))) {
				parts.add(Ui.gap(4));
				parts.add(indented(why, "why"));
			}
			cards.add(0, Ui.card(true, parts.toArray(new JComponent[0])));
		}
		cards.add(Ui.row(0, show(say.get("showTables"), "showTables", View.TABLES)));
		return cards.toArray(new JComponent[0]);
	}

	private JComponent card(final JSONObject p, int number) {
		List<JComponent> parts = new ArrayList<JComponent>(Arrays.<JComponent>asList(heading(say.title(p)), Ui.gap(4), indented(say.text(p, shown), "problemText" + number)));
		List<String> choices = TablesCheck.strings(p.getJSONArray("choices"));
		if (choices.size() > 1) { // with one there is nothing to choose
			parts.add(Ui.gap(6));
			ButtonGroup group = new ButtonGroup();
			for (final String choice : choices) {
				parts.add(radio(group, say.choice(choice, p.getInt("rows")), "choice" + number + "." + choice, choice.equals(p.optString("choice")), say.title(p), new Runnable() {
					public void run() {
						tables.choose(together(p, choice), choice);
					}
				}));
			}
		}
		return Ui.card(false, parts.toArray(new JComponent[0]));
	}

	/** Not using a link is a choice about the link: its two problems can't have different answers. */
	private List<JSONObject> together(JSONObject p, String choice) {
		List<JSONObject> all = new ArrayList<JSONObject>();
		for (JSONObject other : shown.toCheck()) {
			boolean link = p.has("references") && other.has("references") && p.getString("references").equals(other.getString("references"));
			if (p.getString("table").equals(other.getString("table")) && TablesCheck.strings(p.getJSONArray("columns")).equals(TablesCheck.strings(other.getJSONArray("columns")))
					&& (link || p.getString("problem").equals(other.getString("problem")))) {
				all.add(other);
			}
		}
		return all;
	}

	private JComponent keyCard(JSONObject p, int number) {
		final String table = p.getString("table");
		boolean out = TablesCheck.LEAVE_TABLE_OUT.equals(p.optString("choice"));
		JLabel title = heading(say.title(p));
		String text = out ? say.get("tableIsOut") : say.text(p, shown);
		List<JComponent> buttons = new ArrayList<JComponent>();
		buttons.add(act(Ui.button(say.get("chooseKey")), "chooseKey" + number, new Runnable() {
			public void run() {
				actions.editKeys(table);
			}
		}));
		if (!out) {
			buttons.add(act(Ui.button(say.get("leaveTableOut")), "leaveTableOut" + number, new Runnable() {
				public void run() {
					tables.leaveOut(table);
				}
			}));
		}
		for (JComponent b : buttons) {
			b.getAccessibleContext().setAccessibleDescription(say.title(p));
		}
		return Ui.card(false, title, Ui.gap(4), indented(text, "problemText" + number), Ui.gap(8), Ui.pad(Ui.row(8, buttons.toArray(new JComponent[0])), 0, 24, 0, 0));
	}

	private JComponent radio(ButtonGroup group, String text, String name, final boolean on, String about, final Runnable picked) {
		final JRadioButton b = new JRadioButton();
		b.putClientProperty("html.disable", Boolean.TRUE);
		b.setText(text);
		b.setFont(Ui.font(Font.PLAIN, Ui.BODY));
		b.setOpaque(false);
		b.setName(name);
		b.setSelected(on);
		b.getAccessibleContext().setAccessibleDescription(about);
		b.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				if (!on) {
					picked.run();
				}
			}
		});
		group.add(b);
		return Ui.pad(Ui.row(0, b), 1, 22, 1, 0);
	}

	// ---- what the choices do

	private int leftOut() {
		int n = 0;
		for (JSONObject t : shown.list("tables")) {
			n += t.optBoolean("used") ? t.optInt("left_out") : 0;
		}
		return n;
	}

	private JPanel consequences() {
		CanvasPalette p = Ui.palette();
		List<JComponent> parts = new ArrayList<JComponent>();
		parts.add(Ui.text(say.get("withChoices"), Font.BOLD, Ui.SECTION, p.text()));
		parts.add(Ui.gap(8));
		List<Object[]> rows = new ArrayList<Object[]>();
		for (JSONObject t : shown.list("tables")) {
			rows.add(new Object[] { t.getString("table"), say.number(t.getInt("kept")), say.number(t.getInt("left_out")) });
		}
		parts.add(Ui.grid(new int[] { 138, 58, 56 }, 23, new String[] { say.get("columnTable"), say.get("kept"), say.get("leftOut") }, rows));
		for (JSONObject t : shown.list("tables")) {
			JSONObject through = t.optJSONObject("belong_to");
			for (String other : through == null ? Collections.<String>emptySet() : new java.util.TreeSet<String>(through.keySet())) {
				int n = through.getInt(other), of = shown.table(other).getInt("left_out");
				parts.add(Ui.gap(8));
				parts.add(Ui.wrapped(say.format("belongTo", say.rows(n), t.getString("table"), n, say.rows(of), other), SIDE_TEXT, Ui.CAPTION, p.mutedText()));
			}
		}
		boolean large = false;
		for (JSONObject who : shown.list("who_is_left_out")) {
			JSONObject column = DataWords.mostDifferent(who);
			if (column == null) {
				continue;
			}
			large |= column.optBoolean("large");
			List<Object[]> states = new ArrayList<Object[]>();
			for (JSONObject s : TablesCheck.objects(column.getJSONArray("states"))) {
				states.add(new Object[] { s.getString("state"), say.percent(s.getDouble("kept")), say.percent(s.getDouble("left_out")) });
			}
			parts.add(Ui.gap(14));
			JLabel title = Ui.text(say.format("whoTitleOf", who.getString("table")), Font.BOLD, Ui.SECTION, p.text());
			if (column.optBoolean("large")) {
				title.setIcon(Ui.warning());
			}
			parts.add(title);
			parts.add(Ui.gap(5));
			parts.add(Ui.grid(new int[] { 138, 58, 56 }, 21, new String[] { column.getString("column"), say.get("kept"), say.get("leftOut") }, states));
			parts.add(Ui.gap(4));
			JLabel text = Ui.wrapped(say.who(who), SIDE_TEXT, Ui.CAPTION, column.optBoolean("large") ? p.text() : p.mutedText());
			text.setName("who." + who.getString("table"));
			parts.add(text);
		}
		int out = leftOut();
		parts.add(Ui.gap(8));
		if (out > 0) {
			parts.add(show(say.format("showLeftOut", out), "showLeftOut", View.LEFT_OUT));
			parts.add(Ui.gap(4));
		}
		parts.add(readAgain(Ui.link(say.get("readAgain"))));
		parts.add(Ui.gap(8));
		parts.add(Ui.wrapped(say.get("neverChanged"), SIDE_TEXT, Ui.CAPTION, p.mutedText()));
		JPanel card = Ui.card(large, parts.toArray(new JComponent[0]));
		card.setName(large ? "consequencesWarning" : "consequences");
		return Ui.pad(card, 14, 14, 14, 12);
	}

	/** The rows left out, as left-out.csv lists them; the reasons are the program's. */
	private JComponent rowsLeftOut() {
		DefaultTableModel model = new DefaultTableModel(new Object[] { say.get("columnTable"), say.get("leftOutRow"), say.get("leftOutKey"), say.get("leftOutWhy") }, 0) {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isCellEditable(int row, int column) {
				return false;
			}
		};
		String trouble = null;
		try {
			List<List<String>> rows = csv(new String(Files.readAllBytes(shown.leftOut().toPath()), StandardCharsets.UTF_8));
			for (List<String> row : rows.subList(1, rows.size())) {
				model.addRow(row.toArray());
			}
		} catch (IOException e) {
			trouble = String.valueOf(e.getMessage());
		}
		JPanel all = Ui.panel(new BorderLayout(0, 10));
		all.add(Ui.row(0, show(say.get("backToTables"), "backToTables", null)), BorderLayout.NORTH);
		JTable table = styled(new Ui.RowTable(model), "leftOutRows", say.get("leftOutTitle"), 26, 130, 60, 160, 400);
		JScrollPane rows = new JScrollPane(table);
		rows.setBorder(BorderFactory.createLineBorder(Ui.palette().nodeBorder()));
		rows.getViewport().setBackground(Ui.palette().nodeFill());
		rows.setPreferredSize(new Dimension(700, 160)); // it gets the height that is left, so only the table scrolls
		all.add(trouble == null ? rows : Ui.body(trouble));
		return all;
	}

	/** Reads what Python's csv module wrote. */
	static List<List<String>> csv(String text) {
		List<List<String>> rows = new ArrayList<List<String>>();
		List<String> row = new ArrayList<String>();
		StringBuilder cell = new StringBuilder();
		boolean quoted = false, any = false;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (quoted) {
				if (c != '"') {
					cell.append(c);
				} else if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
					cell.append(text.charAt(++i));
				} else {
					quoted = false;
				}
			} else if (c == '"') {
				quoted = any = true;
			} else if (c == ',') {
				row.add(cell.toString());
				cell.setLength(0);
				any = true;
			} else if (c == '\n') {
				if (any || cell.length() > 0) {
					row.add(cell.toString());
					rows.add(row);
				}
				row = new ArrayList<String>();
				cell.setLength(0);
				any = false;
			} else if (c != '\r') {
				cell.append(c);
			}
		}
		if (any || cell.length() > 0) {
			row.add(cell.toString());
			rows.add(row);
		}
		return rows;
	}

	// ---- the tables, and how they link

	/** Keeps the selected table, or takes the first one that has something to say. */
	private void chooseTable() {
		List<JSONObject> all = shown.list("tables");
		if (selected != null && shown.table(selected) != null || all.isEmpty()) {
			return;
		}
		selected = all.get(0).getString("table");
		for (JSONObject k : shown.list("links")) {
			if (DataWords.isAbove(k) || DataWords.isProposed(k)) {
				selected = k.getString("table");
				break;
			}
		}
	}

	private JComponent tableList() {
		final List<JSONObject> all = shown.list("tables");
		DefaultTableModel model = new DefaultTableModel(new Object[] { say.get("columnTable"), say.get("columnRows"), say.get("columnLearn"), say.get("columnPoints") }, 0) {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isCellEditable(int row, int column) {
				return false;
			}
		};
		int at = 0;
		for (JSONObject t : all) {
			String name = t.getString("table");
			List<String> learn = new ArrayList<String>(), to = new ArrayList<String>();
			for (JSONObject c : shown.list("columns")) {
				if (c.getString("table").equals(name) && c.optBoolean("learn")) {
					learn.add(c.getString("column"));
				}
			}
			for (JSONObject k : shown.linksOf(name)) {
				String there = DataWords.isWaiting(k) ? say.format("linkIsProposed", k.getString("references")) : k.getString("references");
				if ((k.optBoolean("used") || DataWords.isWaiting(k)) && !to.contains(there)) {
					to.add(there);
				}
			}
			at = name.equals(selected) ? model.getRowCount() : at;
			model.addRow(new Object[] { name, say.number(t.getInt("rows")), !t.optBoolean("used") ? say.get("leftOutTable") : !shown.isReady() ? "" : learn.isEmpty() ? say.get("noneToLearn") : DataWords.join(learn, ", "),
					to.isEmpty() ? "\u2013" : DataWords.join(to, ", ") });
		}
		final JTable table = styled(new Ui.RowTable(model), "tables", say.get("dataTitle"), 29, 150, 70, 240, 180);
		table.setRowSelectionInterval(at, at);
		table.getSelectionModel().addListSelectionListener(new ListSelectionListener() {
			public void valueChanged(ListSelectionEvent e) {
				if (table.getSelectedRow() >= 0) {
					select(all.get(table.getSelectedRow()).getString("table"));
				}
			}
		});
		JPanel box = Ui.panel(new BorderLayout());
		box.add(table.getTableHeader(), BorderLayout.NORTH);
		box.add(table);
		box.setBorder(BorderFactory.createLineBorder(Ui.palette().nodeBorder()));
		if (shown.toCheck().isEmpty()) {
			return box;
		}
		return Ui.column(Ui.row(0, show(say.format("showProblems", shown.toCheck().size()), "showProblems", View.PROBLEMS)), Ui.gap(6), box);
	}

	private static JTable styled(JTable table, String name, String spoken, int rowHeight, int... widths) {
		CanvasPalette p = Ui.palette();
		table.setName(name);
		table.getAccessibleContext().setAccessibleName(spoken);
		table.setRowHeight(rowHeight);
		table.setShowVerticalLines(false);
		table.setShowHorizontalLines(true);
		table.setGridColor(p.divider());
		table.setBackground(p.nodeFill());
		table.setForeground(p.text());
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.setSelectionBackground(p.selectionFill());
		table.setSelectionForeground(p.text());
		table.getTableHeader().setReorderingAllowed(false);
		table.getTableHeader().setDefaultRenderer(new Ui.HeadCell());
		table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getTableCellRendererComponent(JTable t, Object value, boolean on, boolean focus, int row, int column) {
				putClientProperty("html.disable", Boolean.TRUE); // a table can be named like a tag
				on = t.isRowSelected(row); // a table that is painted for a picture says that no row is
				super.getTableCellRendererComponent(t, value, on, false, row, column);
				setBackground(on ? Ui.palette().selectionFill() : Ui.palette().nodeFill()); // also while the keyboard is elsewhere
				setFont(Ui.font(Font.PLAIN, Ui.BODY));
				setBorder(on && column == 0 ? BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 3, 0, 0, Ui.palette().accent()), BorderFactory.createEmptyBorder(0, 7, 0, 6))
						: BorderFactory.createEmptyBorder(0, 10, 0, 6));
				String text = String.valueOf(value);
				setToolTipText(getPreferredSize().width > t.getColumnModel().getColumn(column).getWidth() ? Ui.escaped(text) : null);
				return this;
			}
		});
		for (int i = 0; i < widths.length; i++) {
			table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
		}
		return table;
	}

	private void select(String table) {
		if (!table.equals(selected)) {
			selected = table;
			map.select(table);
			JTable list = (JTable) Ui.named(sheet, "tables");
			List<JSONObject> all = shown.list("tables");
			for (int i = 0; i < all.size(); i++) {
				if (all.get(i).getString("table").equals(table)) {
					list.setRowSelectionInterval(i, i);
				}
			}
			inspect();
		}
	}

	private JComponent picture() {
		List<String> names = new ArrayList<String>();
		for (JSONObject t : shown.list("tables")) {
			names.add(t.getString("table"));
		}
		map = new LinkMap(names, new LinkMap.Picked() {
			public void table(String name) {
				select(name);
			}
		});
		boolean dashed = false;
		for (JSONObject k : shown.list("links")) {
			boolean used = k.optBoolean("used") && !(DataWords.isProposed(k) && shown.withoutKey().contains(k.getString("table")));
			map.add(k.getString("table"), k.getString("references"), used);
			dashed |= !used;
		}
		map.layOut();
		map.select(selected);
		map.setName("map");
		map.getAccessibleContext().setAccessibleName(say.get("mapTitle"));
		JPanel middle = Ui.panel(new java.awt.GridBagLayout());
		middle.add(map);
		JScrollPane wide = new JScrollPane(middle, JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		wide.setBorder(BorderFactory.createEmptyBorder());
		wide.setOpaque(false);
		wide.getViewport().setOpaque(false);
		wide.setPreferredSize(new Dimension(500, map.getPreferredSize().height + 16));
		wide.setAlignmentX(0);
		return Ui.card(false, Ui.row(8, Ui.text(say.get("mapTitle"), Font.BOLD, Ui.SECTION, Ui.palette().text()), Ui.push(), Ui.caption(dashed ? say.get("mapDashed") : say.get("mapLine"))), Ui.gap(8), wide);
	}

	/** The selected table: its key, its links and its first rows. */
	private void inspect() {
		CanvasPalette p = Ui.palette();
		JSONObject t = shown.table(selected);
		side.removeAll();
		List<JComponent> parts = new ArrayList<JComponent>();
		JLabel title = Ui.text(t == null ? "" : selected, Font.BOLD, Ui.SECTION, p.text());
		title.setName("inspected");
		parts.add(title);
		if (t != null) {
			String rows = say.rows(t.getInt("rows")), key = t.isNull("key") ? null : say.listed(TablesCheck.strings(t.getJSONArray("key")));
			parts.add(Ui.gap(2));
			JLabel about = Ui.wrapped(!t.optBoolean("used") ? say.format("tableLeftOut", rows) : key == null ? say.format("keyNone", rows)
					: say.format(TablesCheck.PROPOSED.equals(t.optString("key_by")) ? "keyIsProposed" : "keyIs", rows, key), SIDE_TEXT, Ui.CAPTION, p.mutedText());
			about.setName("aboutTable");
			parts.add(about);
			List<JSONObject> links = shown.linksOf(selected);
			int i = 0;
			for (JSONObject k : links) {
				List<String> columns = TablesCheck.strings(k.getJSONArray("columns"));
				parts.add(Ui.gap(10));
				parts.add(Ui.html("<b>" + Ui.escape(DataWords.join(columns, " + ")) + " \u2192 " + Ui.escape(k.getString("references")) + "</b>", SIDE_TEXT, Ui.BODY, p.text()));
				parts.add(Ui.gap(2));
				JLabel line = Ui.html(Ui.escape(say.about(k, shown)).replace("\n", "<br><br>"), SIDE_TEXT, Ui.CAPTION, p.mutedText());
				line.setName("link" + i++);
				parts.add(line);
				if (DataWords.isWaiting(k)) {
					parts.add(act(Ui.link(say.get("decideLink")), "decideLink" + i, new Runnable() {
						public void run() {
							actions.editKeys(selected);
						}
					}));
				}
				if (columns.size() > 1 && k.optBoolean("used")) {
					parts.add(Ui.gap(6));
					parts.add(Ui.note(Ui.wrapped(say.format("linkNotLearned", say.listed(columns), k.getString("references"), selected), SIDE_TEXT - 24, Ui.CAPTION, p.text()), Ui.gap(4), readAgain(Ui.link(say.get("readAgain")))));
				}
			}
			parts.add(Ui.gap(14));
			parts.add(Ui.text(say.get("firstRows"), Font.BOLD, Ui.BODY, p.text()));
			parts.add(Ui.gap(5));
			parts.add(firstRows(t));
			for (JSONObject k : links) {
				if (DataWords.isAbove(k)) {
					JLabel note = Ui.html("<b>" + Ui.escape(say.tooMany(k, shown)) + "</b> " + Ui.escape(say.format("manyText", k.getInt("ask_limit"))), SIDE_TEXT - 24, Ui.CAPTION, p.text());
					note.setName("many." + k.getString("references"));
					parts.add(Ui.gap(12));
					parts.add(Ui.note(note));
				}
			}
		}
		side.add(Ui.pad(Ui.card(false, parts.toArray(new JComponent[0])), 14, 14, 14, 12));
		side.revalidate();
		side.repaint();
	}

	private JComponent firstRows(JSONObject t) {
		List<JSONObject> columns = TablesCheck.objects(t.getJSONArray("columns"));
		int n = Math.min(columns.size(), SHOWN_ROWS), width = 0;
		int[] widths = new int[n];
		String[] head = new String[n];
		List<Object[]> rows = new ArrayList<Object[]>();
		JSONArray first = t.optJSONArray("first");
		for (int r = 0; first != null && r < Math.min(3, first.length()); r++) {
			Object[] row = new Object[n];
			for (int c = 0; c < n; c++) {
				row[c] = first.getJSONArray(r).isNull(c) ? say.get("emptyCell") : first.getJSONArray(r).getString(c);
			}
			rows.add(row);
		}
		for (int c = 0; c < n; c++) {
			head[c] = columns.get(c).getString("column");
			int most = Ui.text(head[c], Font.BOLD, Ui.SMALL, null).getPreferredSize().width;
			for (Object[] row : rows) {
				most = Math.max(most, Ui.body((String) row[c]).getPreferredSize().width);
			}
			widths[c] = Math.min(130, most + 14);
			width += widths[c];
		}
		JPanel grid = Ui.grid(widths, 24, head, rows);
		JScrollPane wide = new JScrollPane(grid, JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		wide.setBorder(BorderFactory.createEmptyBorder());
		wide.setOpaque(false);
		wide.getViewport().setOpaque(false);
		int inside = SIDE - 26;
		wide.setPreferredSize(new Dimension(inside, grid.getPreferredSize().height + (width + 12 > inside ? 14 : 0)));
		wide.setMaximumSize(new Dimension(Integer.MAX_VALUE, wide.getPreferredSize().height));
		return wide;
	}
}
