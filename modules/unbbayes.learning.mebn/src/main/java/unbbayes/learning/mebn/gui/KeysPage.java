package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Timer;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.draw.CanvasPalette;

/**
 * <i>Edit keys…</i> (#3019, docs/design/mebn-learning-0.3.md): which columns name a row of a table, and which rows of other tables it points at. Each
 * change is tried with the program at once, and the page shows what it counted; nothing holds until <i>Use this key</i>.
 */
final class KeysPage extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What the page asks of the window. */
	interface Actions {
		/** The key can be used or not, or the status line has something else to say. */
		void changed();

		/** Another table was picked. */
		void open(String table);

		/** The table was left out. */
		void leftOut();
	}

	private static final int SIDE = 270, SIDE_TEXT = 176;

	private final DataWords say;
	private final TablesCheck tables;
	private final Actions actions;
	private final String table;
	private final JPanel sheet = Ui.pad(new StartPage.Sheet(), 16, 18, 14, 18);
	private final JScrollPane scroll = new JScrollPane(sheet);
	/** The ticked columns, in the order of the table. */
	private final List<String> key = new ArrayList<String>();
	private final List<JSONObject> links = new ArrayList<JSONObject>();
	/** Whether the program proposed the key, and the user has not ticked anything yet. */
	private boolean proposed;
	private boolean changed;
	/** Whether the user removed or added a link. Until then the program proposes the links of a table that states none. */
	private boolean ownLinks;
	/** The link that is being added: the table it points at, and a column for each part of that table's key; null when none is. */
	private String target;
	private List<String> parts;
	/** What the program found with the ticks and links on the page; null while it counts. */
	private TablesCheck.Reading found;
	private boolean failed;
	/** Whether the program still counts how many rows match the links that it proposed. */
	private boolean matching;
	/** The button that made the program read the tables again, while it does; else null. */
	private String rereading;
	private final Timer soon = new Timer(250, new ActionListener() {
		public void actionPerformed(ActionEvent e) {
			ask();
		}
	});

	KeysPage(DataWords say, TablesCheck tables, String table, Actions actions) {
		super(new BorderLayout());
		this.say = say;
		this.tables = tables;
		this.table = table;
		this.actions = actions;
		load();
		soon.setRepeats(false);
		setOpaque(false);
		setName("keysPage");
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		add(scroll);
		matchProposed();
		build();
	}

	/** Shows the key and the links that the tables have now. */
	private void load() {
		TablesCheck.Reading now = tables.getReading();
		JSONObject t = now.table(table), tried = t.optJSONObject("tried");
		key.clear();
		key.addAll(TablesCheck.strings(!t.isNull("key") ? t.getJSONArray("key") : tried != null ? tried.getJSONArray("key") : null));
		proposed = TablesCheck.PROPOSED.equals(t.optString("key_by"));
		links.clear();
		links.addAll(now.linksOf(table));
		found = key.isEmpty() ? null : now;
	}

	/** Reads the files again, for example because the user added a copy of a column. What was changed on the page stays. */
	private void readAgain(String button) {
		soon.stop();
		rereading = button;
		tables.read();
		build();
	}

	/**
	 * The program reads the tables, or has read them.
	 *
	 * @return whether the page can still be shown; without its table, or with a file that can't be read, the page Data says what is wrong
	 */
	boolean refresh() {
		if (rereading == null) {
			return true;
		}
		if (tables.isBusy()) {
			actions.changed();
			return true;
		}
		String button = rereading;
		rereading = null;
		TablesCheck.Reading now = tables.getReading();
		if (now == null || now.table(table) == null || !now.list("files_not_read").isEmpty()) {
			return false;
		}
		if (changed || target != null) {
			dropWhatIsGone();
			recount();
		} else {
			load();
			matchProposed();
			build();
			actions.changed();
		}
		Component again = Ui.named(sheet, button);
		if (again != null) {
			again.requestFocusInWindow();
		}
		return true;
	}

	/** Takes out of the key and the links what the files don't have any more. */
	private void dropWhatIsGone() {
		List<String> columns = columns(), to = targets();
		key.retainAll(columns);
		for (JSONObject k : new ArrayList<JSONObject>(links)) {
			if (!columns.containsAll(TablesCheck.strings(k.getJSONArray("columns"))) || !to.contains(k.getString("references"))
					|| keyOf(k.getString("references")).size() != k.getJSONArray("columns").length()) {
				links.remove(k);
			}
		}
		if (target != null && !to.contains(target)) {
			target = null;
		} else if (target != null && (parts.size() != keyOf(target).size() || !columns.containsAll(parts))) {
			parts = guesses(target);
		}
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

	String getTable() {
		return table;
	}

	/** @return whether the ticked columns are a key that can be used */
	boolean canUse() {
		return rereading == null && fits() && target == null;
	}

	private boolean fits() {
		return found != null && !key.isEmpty() && TablesCheck.strings(found.table(table).optJSONArray("key")).equals(key);
	}

	/** Takes the key and the links on the page. Links that were only proposed are confirmed by this, and one that was removed is given up. */
	void use() {
		if (!changed && !proposed && !hasProposedLinks()) {
			return; // as it was
		}
		// with no link found while another table has no key, they can still be proposed later
		JSONObject choices = tables.withKey(table, key, links.isEmpty() && proposesLinks() && others() > 0 ? null : plainLinks());
		if (found.isOf(choices)) {
			tables.use(found);
		} else {
			tables.readWith(choices);
		}
	}

	void close() {
		soon.stop();
		tables.stopTrying();
	}

	/** @return whether the links are still the program's to propose */
	private boolean proposesLinks() {
		if (ownLinks || tables.getReading().keyProblem(table) == null && !hasProposedLinks()) {
			return false;
		}
		for (JSONObject k : links) {
			if (!DataWords.isProposed(k)) {
				return false;
			}
		}
		return true;
	}

	/** @return how many other tables have no key yet */
	private int others() {
		List<String> all = tables.getReading().withoutKey();
		return all.size() - (all.contains(table) ? 1 : 0);
	}

	private boolean hasProposedLinks() {
		for (JSONObject k : links) {
			if (DataWords.isProposed(k)) {
				return true;
			}
		}
		return false;
	}

	/** @return what the status line says */
	String status() {
		if (rereading != null) {
			return say.reading(tables);
		}
		int others = others();
		String more = others > 0 ? " " + say.format("keysLeft", say.number(others), others) : "";
		if (key.isEmpty()) {
			return say.get("keyTick");
		}
		if (failed) {
			return say.get("checkFailed");
		}
		if (target != null && fits()) {
			return say.get("keyNewLinkOpen");
		}
		return found == null || matching ? say.get("counting") : say.format("keysStatus", table, say.rows(rows()), different()) + more;
	}

	private int rows() {
		return tables.getReading().table(table).getInt("rows");
	}

	/** @return how many different keys the ticked columns have */
	private int different() {
		JSONObject t = found.table(table), tried = t.optJSONObject("tried");
		return t.isNull("key") ? tried == null ? 0 : tried.getInt("different_keys") : t.getInt("different_keys");
	}

	// ---- asking the program

	private List<JSONObject> plainLinks() {
		List<JSONObject> all = new ArrayList<JSONObject>();
		for (JSONObject k : links) {
			all.add(plain(k));
		}
		return all;
	}

	private static JSONObject plain(JSONObject link) {
		JSONObject k = new JSONObject().put("columns", link.getJSONArray("columns")).put("references", link.getString("references"));
		JSONArray there = link.optJSONArray("ref_columns");
		return there == null || there.length() == 0 ? k : k.put("ref_columns", there);
	}

	private JSONObject newLink() {
		return new JSONObject().put("columns", new JSONArray(parts)).put("references", target);
	}

	private void change() {
		changed = true;
		recount();
	}

	private void recount() {
		found = null;
		failed = matching = false;
		tables.stopTrying();
		if (key.isEmpty()) {
			soon.stop();
		} else {
			soon.restart();
		}
		build();
		actions.changed();
	}

	private void ask() {
		List<JSONObject> asked = plainLinks();
		final boolean proposes = target == null && proposesLinks();
		if (target != null && newLinkTrouble() == null) {
			asked.add(newLink());
		}
		tables.tryOut(tables.withKey(table, key, proposes ? null : asked), new TablesCheck.Answer() {
			public void got(TablesCheck.Reading reading) {
				found = reading;
				failed = reading == null;
				if (proposes && reading != null) {
					links.clear();
					links.addAll(reading.linksOf(table));
					matchProposed();
				}
				build();
				actions.changed();
			}
		});
	}

	/** The program doesn't count the rows of a link that it only proposes. The user can't judge the link without them, so this asks as if it was confirmed. */
	private void matchProposed() {
		boolean uncounted = false;
		for (JSONObject k : links) {
			uncounted |= DataWords.isProposed(k) && k.isNull("match");
		}
		matching = uncounted && fits();
		if (matching) {
			tables.tryOut(tables.withKey(table, key, plainLinks()), new TablesCheck.Answer() {
				public void got(TablesCheck.Reading reading) {
					matching = false;
					found = reading == null ? found : reading;
					build();
					actions.changed();
				}
			});
		}
	}

	// ---- the page

	private void build() {
		String focused = Ui.focusedIn(sheet);
		int at = scroll.getVerticalScrollBar().getValue();
		sheet.removeAll();
		CanvasPalette p = Ui.palette();
		JComboBox<String> chooser = new JComboBox<String>();
		for (JSONObject t : tables.getReading().list("tables")) {
			chooser.addItem(t.getString("table"));
		}
		chooser.setSelectedItem(table);
		chooser.setEnabled(!changed);
		chooser.setToolTipText(changed ? say.get("keyFirstCancel") : null);
		combo(chooser, "keysOf", say.get("keysOf"));
		chooser.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				Object other = ((JComboBox<?>) e.getSource()).getSelectedItem();
				if (!table.equals(other)) {
					actions.open((String) other);
				}
			}
		});
		sheet.add(Ui.column(Ui.row(10, Ui.text(say.format("keysTitle", table), Font.BOLD, Ui.TITLE, p.text()), Ui.push(), Ui.caption(say.get("keysOf")), chooser), Ui.gap(3),
				Ui.wrapped(say.get("keysLine"), 640, Ui.BODY, p.mutedText())), BorderLayout.NORTH);
		JPanel left = Ui.panel(new BorderLayout());
		left.add(Ui.column(keyCard(), Ui.gap(12), linksCard()), BorderLayout.NORTH);
		JPanel side = Ui.panel(new BorderLayout());
		side.add(why(), BorderLayout.NORTH);
		side.setPreferredSize(new Dimension(SIDE, side.getPreferredSize().height));
		JPanel body = Ui.panel(new BorderLayout(14, 0));
		body.add(left);
		body.add(side, BorderLayout.EAST);
		sheet.add(body);
		if (rereading != null) {
			DataPage.enable(sheet, false);
		}
		sheet.revalidate();
		sheet.repaint();
		scroll.getVerticalScrollBar().setValue(at);
		if (focused != null) {
			Component again = focused.isEmpty() ? null : Ui.named(sheet, focused);
			again = again == null || !again.isEnabled() ? Ui.named(sheet, target != null ? "newLinkTo" : links.size() < maxLinks() ? "addLink" : "part0") : again;
			if (again != null) {
				again.requestFocusInWindow();
			}
		}
	}

	private int maxLinks() {
		return targets().isEmpty() ? 0 : Integer.MAX_VALUE;
	}

	private static void combo(JComboBox<String> c, String name, String spoken) {
		c.setName(name);
		c.setFont(Ui.font(Font.PLAIN, Ui.BODY));
		c.getAccessibleContext().setAccessibleName(spoken);
		c.setMaximumSize(new Dimension(Math.min(230, c.getPreferredSize().width + 10), c.getPreferredSize().height));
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

	private JPanel keyCard() {
		CanvasPalette p = Ui.palette();
		List<JComponent> all = new ArrayList<JComponent>();
		all.add(Ui.text(say.get("keyQuestion"), Font.BOLD, Ui.SECTION, p.text()));
		all.add(Ui.gap(3));
		all.add(Ui.wrapped(say.get(proposed ? "keyProposed" : "keyHint"), 390, Ui.BODY, p.mutedText()));
		all.add(Ui.gap(8));
		List<Object[]> rows = new ArrayList<Object[]>();
		final List<JSONObject> columns = TablesCheck.objects(tables.getReading().table(table).getJSONArray("columns"));
		for (int i = 0; i < columns.size(); i++) {
			final String name = columns.get(i).getString("column");
			JCheckBox tick = new JCheckBox();
			tick.putClientProperty("html.disable", Boolean.TRUE);
			tick.setText(name);
			tick.setName("part" + i);
			tick.setOpaque(false);
			tick.setFont(Ui.font(Font.PLAIN, Ui.BODY));
			tick.setSelected(key.contains(name));
			tick.getAccessibleContext().setAccessibleDescription(say.get("keyPart"));
			tick.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					tick(name, columns);
				}
			});
			rows.add(new Object[] { tick, say.format("different", columns.get(i).getInt("different")), columns.get(i).isNull("example") ? say.get("emptyCell") : columns.get(i).optString("example") });
		}
		all.add(Ui.grid(new int[] { 230, 130, 200 }, 29, new String[] { say.get("keyPart"), say.get("keyValues"), say.get("keyExample") }, rows));
		all.add(Ui.gap(8));
		JLabel result = Ui.wrapped(result(), 390, Ui.BODY, p.text());
		result.setName("keyResult");
		if (found != null && !fits()) {
			result.setIcon(Ui.warning());
			result.setIconTextGap(8);
		}
		all.add(result);
		JSONObject problem = tables.getReading().keyProblem(table);
		String closest = fits() ? null : say.closest(problem);
		if (closest != null) {
			all.add(Ui.gap(4));
			all.add(Ui.wrapped(closest, 390, Ui.CAPTION, p.mutedText()));
		}
		if (problem != null) { // a table with a key of its own is left out in the step Columns
			all.add(Ui.gap(8));
			all.add(Ui.row(0, act(Ui.button(say.get("leaveTableOut")), "leaveOut", new Runnable() {
				public void run() {
					close();
					tables.leaveOut(table);
					actions.leftOut();
				}
			})));
		}
		return Ui.card(false, all.toArray(new JComponent[0]));
	}

	private void tick(String name, List<JSONObject> columns) {
		List<String> next = new ArrayList<String>();
		for (JSONObject c : columns) {
			String column = c.getString("column");
			if (key.contains(column) != column.equals(name)) {
				next.add(column);
			}
		}
		key.clear();
		key.addAll(next);
		proposed = false;
		change();
	}

	/** @return what the ticked columns name */
	private String result() {
		if (key.isEmpty()) {
			return say.get("keyTick");
		}
		if (failed) {
			return say.format("tryFailed", tables.getFailure() == null ? "" : tables.getFailure());
		}
		if (found == null) {
			return say.get("counting");
		}
		int n = different(), rows = rows();
		String columns = say.listed(key);
		return !fits() ? say.format("keyRepeats", columns, key.size(), n, say.rows(rows)) : n < rows ? say.format("keyEmpty", columns, key.size(), n, say.rows(rows))
				: rows == 1 ? say.format("keyFitsOne", columns) : say.format("keyFits", columns, key.size(), say.rows(rows));
	}

	// ---- its links

	private List<String> targets() {
		List<String> to = new ArrayList<String>();
		for (JSONObject t : tables.getReading().list("tables")) {
			if (t.optBoolean("used") && !t.isNull("key") && !t.getString("table").equals(table)) {
				to.add(t.getString("table"));
			}
		}
		return to;
	}

	private JPanel linksCard() {
		CanvasPalette p = Ui.palette();
		List<JComponent> all = new ArrayList<JComponent>();
		all.add(Ui.text(say.get("linksQuestion"), Font.BOLD, Ui.SECTION, p.text()));
		all.add(Ui.gap(3));
		int waiting = 0;
		for (JSONObject k : links) {
			waiting += DataWords.isProposed(k) ? 1 : 0;
		}
		JSONObject problem = tables.getReading().keyProblem(table);
		if (links.isEmpty()) {
			all.add(Ui.wrapped(!ownLinks && problem != null && problem.optBoolean("links_later") && (!fits() || others() > 0) ? say.get("linksLater") : say.format("linksNone", table), 390, Ui.BODY, p.mutedText()));
		} else {
			if (waiting > 0) {
				all.add(Ui.wrapped(say.format("proposedLinks", waiting), 390, Ui.BODY, p.mutedText()));
				all.add(Ui.gap(8));
			}
			List<Object[]> rows = new ArrayList<Object[]>();
			for (int i = 0; i < links.size(); i++) {
				final JSONObject k = links.get(i);
				String columns = DataWords.join(TablesCheck.strings(k.getJSONArray("columns")), " + "), to = k.getString("references");
				JButton remove = act(Ui.link(say.get("remove")), "removeLink" + i, new Runnable() {
					public void run() {
						links.remove(k);
						ownLinks = true;
						change();
					}
				});
				remove.getAccessibleContext().setAccessibleName(say.format("removeLink", columns, to));
				rows.add(new Object[] { columns, DataWords.isProposed(k) ? say.format("linkIsProposed", to) : to, match(found(k)), remove });
				List<String> mine = TablesCheck.strings(k.getJSONArray("columns"));
				if (mine.size() > 1) {
					rows.add(new Object[] { Ui.note(notLearned(mine, to, "notLearned" + i)) });
				}
			}
			all.add(Ui.grid(new int[] { 170, 170, 130, 100 }, 31, new String[] { say.get("linkColumn"), say.get("linkTo"), say.get("linkRows"), "" }, rows));
		}
		all.add(Ui.gap(8));
		if (target != null) {
			all.add(adding());
		} else {
			JButton add = act(Ui.button(say.get("addLink")), "addLink", new Runnable() {
				public void run() {
					aim(targets().get(0));
				}
			});
			add.setEnabled(!targets().isEmpty());
			all.add(Ui.row(0, add));
		}
		return Ui.card(false, all.toArray(new JComponent[0]));
	}

	/** The note about a link of several columns: they aren't learned, and what to do if one of them matters (#3313). */
	private JComponent[] notLearned(List<String> columns, String to, final String name) {
		JLabel note = Ui.wrapped(say.format("linkNotLearned", say.listed(columns), to, table), 380, Ui.CAPTION, Ui.palette().text());
		note.setName(name);
		JButton again = act(Ui.link(say.get("readAgain")), name + "Read", new Runnable() {
			public void run() {
				readAgain(name + "Read");
			}
		});
		again.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0)); // in line with the text above it
		return new JComponent[] { note, Ui.gap(4), again };
	}

	/** @return a link of the page as the program found it, or null */
	private JSONObject found(JSONObject link) {
		if (found != null) {
			for (JSONObject k : found.linksOf(table)) {
				if (k.getString("references").equals(link.getString("references")) && TablesCheck.strings(k.getJSONArray("columns")).equals(TablesCheck.strings(link.getJSONArray("columns")))) {
					return k;
				}
			}
		}
		return null;
	}

	private String match(JSONObject link) {
		return (found == null || matching && (link == null || link.isNull("match"))) && !key.isEmpty() && !failed ? say.get("counting") : link == null || link.isNull("match") ? say.get("linkUnchecked")
				: say.format("ofRows", link.getInt("match"), link.getInt("rows"));
	}

	/** Starts a link to a table. A column with the name of a part of its key is the first guess; the program counts whether it fits. */
	private void aim(String to) {
		target = to;
		parts = guesses(to);
		recount();
	}

	private List<String> keyOf(String other) {
		return TablesCheck.strings(tables.getReading().table(other).getJSONArray("key"));
	}

	private List<String> guesses(String to) {
		List<String> all = new ArrayList<String>(), there = keyOf(to);
		for (String part : there) {
			// a key of one column is named after its table where it is used: Object, not id
			String guess = there.size() == 1 ? named(to) : null;
			guess = guess == null ? named(part) : guess;
			all.add(guess == null ? columns().get(0) : guess);
		}
		return all;
	}

	private String named(String name) {
		for (String c : columns()) {
			if (c.equalsIgnoreCase(name)) {
				return c;
			}
		}
		return null;
	}

	private List<String> columns() {
		List<String> names = new ArrayList<String>();
		for (JSONObject c : TablesCheck.objects(tables.getReading().table(table).getJSONArray("columns"))) {
			names.add(c.getString("column"));
		}
		return names;
	}

	/** @return why the new link can't even be counted, or null */
	private String newLinkTrouble() {
		if (target == null) {
			return "";
		}
		for (JSONObject k : links) {
			if (TablesCheck.strings(k.getJSONArray("columns")).equals(parts)) {
				return say.get("newLinkTwice");
			}
		}
		return new java.util.HashSet<String>(parts).size() < parts.size() ? say.get("newLinkSame") : null;
	}

	private JComponent adding() {
		CanvasPalette p = Ui.palette();
		List<JComponent> all = new ArrayList<JComponent>();
		all.add(Ui.text(say.get("newLink"), Font.BOLD, Ui.BODY, p.text()));
		all.add(Ui.gap(6));
		JComboBox<String> to = new JComboBox<String>(targets().toArray(new String[0]));
		to.setSelectedItem(target);
		combo(to, "newLinkTo", say.format("newLinkFinds", table));
		to.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				String other = (String) ((JComboBox<?>) e.getSource()).getSelectedItem();
				if (!target.equals(other)) {
					aim(other);
				}
			}
		});
		all.add(Ui.row(8, Ui.body(say.format("newLinkFinds", table)), to, Ui.push()));
		all.add(Ui.gap(8));
		String trouble = newLinkTrouble();
		JSONObject counted = trouble == null ? found(newLink()) : null;
		List<JSONObject> each = counted == null ? new ArrayList<JSONObject>() : TablesCheck.objects(counted.optJSONArray("parts"));
		List<String> there = keyOf(target);
		List<Object[]> rows = new ArrayList<Object[]>();
		for (int i = 0; i < there.size(); i++) {
			final int part = i;
			JComboBox<String> mine = new JComboBox<String>(columns().toArray(new String[0]));
			mine.setSelectedItem(parts.get(i));
			combo(mine, "newLinkPart" + i, say.format("newLinkPart", target) + ": " + there.get(i));
			mine.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					String column = (String) ((JComboBox<?>) e.getSource()).getSelectedItem();
					if (!column.equals(parts.get(part))) {
						parts.set(part, column);
						recount();
					}
				}
			});
			rows.add(new Object[] { there.get(i), mine, i < each.size() ? say.format("ofRows", each.get(i).getInt("found"), each.get(i).getInt("different")) : "" });
		}
		all.add(Ui.grid(new int[] { 170, 220, 130 }, 34, new String[] { say.format("newLinkPart", target), say.format("newLinkColumn", table), say.get("newLinkFound") }, rows));
		all.add(Ui.gap(6));
		boolean none = counted != null && !counted.isNull("match") && counted.getInt("match") == 0;
		String text = trouble != null ? trouble : key.isEmpty() || found != null && !fits() ? say.get("newLinkKeyFirst") : failed ? result() : counted == null || counted.isNull("match")
				? say.get(found == null ? "counting" : "linkUnchecked") : none ? say.get("newLinkNone") : say.format("newLinkRows", counted.getInt("match"), say.rows(counted.getInt("rows")), table, target);
		JLabel result = Ui.wrapped(text, 380, Ui.BODY, p.text());
		result.setName("newLinkResult");
		if (none || trouble != null) {
			result.setIcon(Ui.warning());
			result.setIconTextGap(8);
		}
		all.add(result);
		if (parts.size() > 1 && trouble == null && !none) {
			all.add(Ui.gap(6));
			all.addAll(Arrays.asList(notLearned(parts, target, "newLinkNote")));
		}
		all.add(Ui.gap(8));
		JButton add = act(Ui.button(say.get("addThisLink")), "addThisLink", new Runnable() {
			public void run() {
				links.add(newLink());
				target = null;
				changed = ownLinks = true;
				build();
				actions.changed();
			}
		});
		add.setEnabled(fits() && counted != null && !counted.isNull("match") && !none);
		all.add(Ui.row(8, add, act(Ui.button(say.get("dontAdd")), "dontAdd", new Runnable() {
			public void run() {
				target = null;
				recount();
			}
		})));
		return Ui.note(all.toArray(new JComponent[0]));
	}

	private JPanel why() {
		CanvasPalette p = Ui.palette();
		List<JComponent> all = new ArrayList<JComponent>(Arrays.<JComponent>asList(Ui.text(say.get("whyTwo"), Font.BOLD, Ui.SECTION, p.text()), Ui.gap(4),
				Ui.wrapped(say.get("whyTwoText"), SIDE_TEXT, Ui.BODY, p.text())));
		List<String> alone = new ArrayList<String>();
		for (JSONObject c : TablesCheck.objects(tables.getReading().table(table).getJSONArray("columns"))) {
			if (key.size() > 1 && key.contains(c.getString("column"))) {
				alone.add(say.format("aloneNames", c.getString("column"), c.getInt("different"), say.rows(rows())));
			}
		}
		for (String a : alone) {
			all.add(Ui.gap(6));
			all.add(Ui.wrapped(a, SIDE_TEXT, Ui.CAPTION, p.mutedText()));
		}
		all.add(Ui.gap(12));
		all.add(Ui.text(say.get("linksToSuch"), Font.BOLD, Ui.SECTION, p.text()));
		all.add(Ui.gap(4));
		all.add(Ui.wrapped(say.get("linksToSuchText"), SIDE_TEXT, Ui.BODY, p.text()));
		all.add(Ui.gap(12));
		all.add(Ui.wrapped(say.get("savedWithRun"), SIDE_TEXT, Ui.CAPTION, p.mutedText()));
		return Ui.pad(Ui.card(false, all.toArray(new JComponent[0])), 14, 14, 14, 12);
	}
}
