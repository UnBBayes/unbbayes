package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.TextTabs;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Parser;

/**
 * The probability table of a resident node (#2883): its script, and beside it what can be put in (<i>Insert</i>) and what is wrong
 * (<i>Check</i>). The script is checked whenever typing pauses. The model gets it only with <i>Apply</i>, which is off while there
 * is a problem. {@link TableDock} puts it under the canvas.
 */
class TablePanel extends JPanel {

	private static final long serialVersionUID = 1L;

	/** What a table without a script shows: the new language, and the cursor on the next line. */
	private static final String NEW = Lpd2Parser.MARKER + "\n";
	/** So many milliseconds without a key is a pause. Each check asks for the plug-ins' functions again, so not after every key. */
	private static final int PAUSE = 400;

	private final transient ResidentNode node;
	private final Words words;
	private final transient TableDock.Host host;
	private final PartPanel.Text title = new PartPanel.Text("", Font.BOLD, 1, false);
	/** The node's name after the title while something else is selected; a click goes back to it. */
	private final JButton home;
	private boolean away;
	private final PartPanel.Text answer = new PartPanel.Text("", Font.PLAIN, 0, false);
	private final JButton cancel, apply;
	private final ScriptText script = new ScriptText();
	private final JScrollPane scroll = new JScrollPane(script);
	private final TextTabs tabs;
	private final Column insert = new Column(), problems = new Column();
	private final JPanel parentStates = PartPanel.column();
	private final JPanel head = new JPanel(new BorderLayout());
	private final JPanel side = new JPanel(new BorderLayout());
	private final Timer pause = new Timer(PAUSE, e -> check());
	private transient ScriptParts parts;
	/** The same in LPD 2; null while the script is in today's language. */
	private transient Lpd2Parts lpd2;
	private transient TableCheck checked;
	/** The model's script as it was read last. */
	private String known = "";
	/** The names that <i>Insert</i> shows, to see whether they changed. */
	private String offered;
	private String offeredParent;
	/** Why nothing can be edited now; null while it can. */
	private String paused;
	/** On while the text is filled from the model. */
	private boolean quiet;

	/** @param close asks and closes */
	TablePanel(ResidentNode node, Words words, TableDock.Host host, Runnable close) {
		super(new BorderLayout());
		this.node = node;
		this.words = words;
		this.host = host;
		setName("tablePanel");
		Pause.stays(this); // see setPaused
		pause.setRepeats(false);
		cancel = Look.button("cancelTable", words.get("close"), null);
		cancel.addActionListener(e -> close.run());
		apply = Look.button("applyTable", words.get("tablesApply"), null);
		apply.addActionListener(e -> {
			if (apply()) {
				script.requestFocusInWindow(); // the button is off now
			}
		});
		Look.primary(apply);
		home = Look.link("tableNode", "");
		home.addActionListener(e -> host.go(node));
		home.setVisible(false);
		answer.setName("tableAnswer");
		answer.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (!checked.getFindings().isEmpty()) {
					tabs.setSelectedIndex(1);
					goTo(checked.getFindings().get(0));
				}
			}
		});
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, UIScale.scale(8), 0));
		buttons.setOpaque(false);
		buttons.add(cancel);
		buttons.add(apply);
		head.setOpaque(false);
		JPanel name = new JPanel(new BorderLayout(UIScale.scale(4), 0));
		name.setOpaque(false);
		name.add(title, BorderLayout.WEST);
		name.add(home, BorderLayout.CENTER);
		head.add(name, BorderLayout.WEST);
		head.add(answer, BorderLayout.CENTER); // it is cut when there is no room, and its tooltip has all of it
		head.add(buttons, BorderLayout.EAST);
		script.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				typed();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				typed();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only a colour
			}
		});
		script.addCaretListener(e -> offerParentStates());
		scroll.setRowHeaderView(script.getLineNumbers());
		scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER); // long lines go on below
		tabs = new TextTabs(words.get("tableSide"));
		addTab("tabInsert", insert);
		addTab("tabCheck", problems);
		side.setOpaque(false);
		side.add(tabs, BorderLayout.CENTER);
		add(head, BorderLayout.NORTH);
		add(scroll, BorderLayout.CENTER);
		add(side, BorderLayout.EAST);
		applyTheme();
		refresh();
		check();
	}

	private void addTab(String key, JComponent content) {
		JScrollPane page = new JScrollPane(content);
		page.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		page.setBorder(BorderFactory.createEmptyBorder());
		page.setOpaque(false);
		page.getViewport().setOpaque(false);
		tabs.addTab(words.get(key), page);
		tabs.setNameAt(tabs.getTabCount() - 1, key);
	}

	ResidentNode getNode() {
		return node;
	}

	ScriptText getScript() {
		return script;
	}

	// ---- the model ----

	private String inModel() {
		String table = node.getTableFunction();
		return table == null ? "" : table;
	}

	/** Reads the model again. What was typed stays. */
	final void refresh() {
		showTitle();
		script.getAccessibleContext().setAccessibleName(words.get(NodeEdits.isNumber(node) ? "distributionOf" : "tableOf", Part.label(node, words)));
		String now = inModel();
		if (offered == null || !now.equals(known) && same(script.getScript(), known)) {
			quiet = true;
			boolean isNew = now.trim().isEmpty() && Lpd2Parts.isFor(node);
			script.setScript(isNew ? NEW : now);
			script.setCaretPosition(isNew ? NEW.length() : 0); // what is typed or put in first goes after the marker
			quiet = false;
		}
		known = now;
		parts = new ScriptParts(node);
		readLanguage();
		if (paused == null) {
			pause.restart(); // a parent or a state may be another one now
		}
		showButtons();
	}

	/**
	 * The model has another script now, through <i>Undo</i> or because the node has other values.
	 *
	 * @param typed the text to show that isn't in the model, or null to show the model's
	 */
	void showAnother(String typed) {
		known = script.getScript(); // so that nothing counts as typed
		refresh();
		if (typed != null) {
			script.setScript(typed);
			check();
		}
	}

	/** @return the text that isn't in the model, or null if there is none */
	String getTyped() {
		return hasTyped() ? script.getScript() : null;
	}

	/** <i>Insert</i> and the colours follow the language of the script that is shown, which its first word says (#3805). */
	private void readLanguage() {
		lpd2 = Lpd2Parser.isLpd2(script.getScript()) ? new Lpd2Parts(node) : null;
		String names = lpd2 != null ? lpd2.toString()
				: parts.getParents() + "\n" + parts.getStates() + "\n" + parts.getFunctions() + "\n" + parts.hasConditions();
		if (names.equals(offered)) {
			return; // else a chip with the focus would be made again
		}
		offered = names;
		if (lpd2 != null) {
			script.setNames(true, lpd2.getParentNames(), lpd2.getStateNames(), Lpd2Parts.getFunctionNames());
		} else {
			script.setNames(false, parts.getParents(), parts.getStates(), parts.getFunctions());
		}
		fillInsert();
	}

	/** @param away whether another node or MFrag is selected, so that the name in the title goes back to this one */
	void setAway(boolean away) {
		this.away = away;
		showTitle();
	}

	private void showTitle() {
		String name = Part.label(node, words);
		title.setText(words.get(NodeEdits.isNumber(node) ? "distributionOf" : "tableOf", away ? "" : name).trim());
		home.setText(name);
		home.setFont(title.getFont());
		home.setToolTipText(words.get("goToNode", name));
		home.setVisible(away);
	}

	/** @return whether the text isn't the one in the model */
	boolean hasTyped() {
		return !same(script.getScript(), inModel());
	}

	private static boolean same(String one, String other) {
		return bare(one).equals(bare(other));
	}

	/** @return the text to compare; only the marker of a new table is no script */
	private static String bare(String script) {
		return Lpd2Parts.isOnlyMarker(script) ? "" : script.replace("\r\n", "\n").trim();
	}

	/** Puts the script in the model, unless it has a problem. @return whether the model has it */
	boolean apply() {
		if (paused != null) {
			return false;
		}
		TableCheck check = TableCheck.beforeApplying(node, script.getScript(), words);
		show(check);
		if (check.isRefused()) {
			tabs.setSelectedIndex(1);
			return false;
		}
		return put(words.get(NodeEdits.isNumber(node) ? "distributionApplied" : "tableApplied", Part.label(node, words)));
	}

	/** Puts the script in the model as it is, also with a problem, so that a file has it. @return whether it has a problem */
	boolean keep() {
		pause.stop();
		check();
		put(null);
		return checked.isRefused();
	}

	private boolean put(String said) {
		String text = Lpd2Parts.isOnlyMarker(script.getScript()) ? "" : script.getScript(); // still without a script
		return host.edit(() -> {
			node.setTableFunction(text);
			known = text;
		}, said);
	}

	// ---- the check ----

	private void typed() {
		if (!quiet) {
			pause.restart();
			showButtons();
			if (Lpd2Parser.isLpd2(script.getScript()) != (lpd2 != null)) {
				SwingUtilities.invokeLater(this::followLanguage); // a whole new text comes in two steps, and is empty between them
			}
		}
	}

	private void followLanguage() {
		if (Lpd2Parser.isLpd2(script.getScript()) != (lpd2 != null)) {
			readLanguage();
		}
	}

	/** Checks now what is typed. */
	final void check() {
		pause.stop();
		followLanguage();
		if (paused == null) {
			show(TableCheck.of(node, script.getScript(), words));
		}
	}

	/** @return the first problem of what is typed, or null if there is none */
	String getProblem() {
		check();
		return checked.isRefused() ? checked.getFindings().get(0).message : null;
	}

	/** Shows what a check found; a test gives its own. */
	void show(TableCheck check) {
		boolean first = checked == null;
		if (first ? check.isRefused() : checked.isRefused() != check.isRefused()) { // on opening, "no problems" would only take away an Undo
			String key = NodeEdits.isNumber(node) ? check.isRefused() ? "distributionProblem" : "distributionNoProblems"
					: check.isRefused() ? "tableProblem" : "tableNoProblems";
			host.say(words.get(key, Part.label(node, words)));
		}
		checked = check;
		List<TableCheck.Finding> found = check.getFindings();
		String language = Lpd2Parser.isLpd2(script.getScript()) ? words.get("newLanguage") + " \u00b7 " : "";
		String text = check.isLater() ? words.get("tableByPlugin") : check.isRefused() ? found.get(0).message
				: found.isEmpty() ? "\u2713 " + words.get("noProblems") : words.count("tableToKnow", found.size());
		answer.setText(language + text);
		answer.setToolTipText(check.isLater() || check.isRefused() ? text : null);
		script.getAccessibleContext().setAccessibleDescription(text);
		script.mark(found);
		problems.removeAll();
		if (found.isEmpty()) {
			PartPanel.addTo(problems, 0, new Message(text));
		}
		for (TableCheck.Finding one : found) {
			PartPanel.addTo(problems, problems.getComponentCount() == 0 ? 0 : 14, new Message(one.message));
			if (one.line > 0) {
				PartPanel.addTo(problems, 2, link("goToLine", words.get("goToLine", one.line), () -> goTo(one)));
			}
			if (one.fix != null) {
				JButton fix = link("writeFix", words.get("writeFix", one.fix), () -> {
					script.select(one.start, one.end);
					script.replaceSelection(one.fix);
					script.requestFocusInWindow();
					check();
				});
				fix.setEnabled(paused == null);
				PartPanel.addTo(problems, 0, fix);
			}
		}
		if (check.isUnread()) {
			PartPanel.addTo(problems, 14, PartPanel.note("namesLater", words.get("namesLater")));
		}
		problems.revalidate();
		problems.repaint();
		colourAnswer();
		showButtons();
	}

	private static JButton link(String name, String text, Runnable action) {
		JButton link = Look.link(name, text);
		link.addActionListener(e -> action.run());
		return link;
	}

	private void goTo(TableCheck.Finding one) {
		int length = script.getDocument().getLength();
		script.select(Math.min(one.start, length), Math.min(one.end, length));
		script.requestFocusInWindow();
	}

	private void showButtons() {
		if (checked == null) {
			return; // while it is made
		}
		boolean typed = hasTyped();
		cancel.setText(words.get(typed ? "cancel" : "close"));
		apply.setEnabled(typed && !checked.isRefused() && paused == null);
		apply.setToolTipText(paused != null ? paused : checked.isRefused() ? words.get("tableHasProblem")
				: typed ? null : words.get("tableNotChanged"));
	}

	/** Only the text can still be looked at while a question is answered. @param why the tooltip of what goes off; null turns it on */
	void setPaused(String why) {
		paused = why;
		script.setEditable(why == null);
		Pause.apply(insert, why);
		if (why == null) {
			refresh();
			check();
		} else {
			pause.stop();
			show(checked);
		}
	}

	// ---- what a click puts in ----

	private void fillInsert() {
		insert.removeAll();
		PartPanel.addTo(insert, 0, PartPanel.note(null, words.get("tableParents")));
		Collection<String> parents = lpd2 != null ? lpd2.getParents() : parts.getParents();
		if (parents.isEmpty()) {
			PartPanel.addTo(insert, 2, PartPanel.note("tableNoParents", words.get("tableNoParents")));
		}
		for (String parent : parents) {
			INode drawn = lpd2 != null ? lpd2.nodeOf(parent) : parts.nodeOf(parent);
			JButton row = Look.row("insertParent", PartIcon.of(drawn), parent);
			row.setToolTipText(lpd2 != null ? parent : Part.label((Node) drawn, words)); // with its arguments
			row.addActionListener(e -> insert(ScriptParts::name, parent));
			PartPanel.addTo(insert, 2, row);
		}
		offeredParent = null;
		parentStates.removeAll();
		PartPanel.addTo(insert, 0, parentStates);
		List<String> states = lpd2 != null ? lpd2.getStates() : parts.getStates();
		if (!states.isEmpty()) {
			PartPanel.addTo(insert, 14, PartPanel.note(null, words.get("tableStates")));
			PartPanel.addTo(insert, 6, chips("insertState", states, state -> insert(ScriptParts::name, state)));
		}
		if (lpd2 != null) {
			addParts("tableProbabilities", "insertRow", lpd2.getDistributions());
			addParts("tableConditions", "insertCondition", lpd2.getConditions());
			addParts("tableFunctions", "insertFunction", lpd2.getFunctions());
		} else {
			fillConditions();
		}
		offerParentStates();
		if (paused != null) {
			Pause.apply(insert, paused);
		}
		insert.revalidate();
		insert.repaint();
		SwingUtilities.invokeLater(() -> insert.scrollRectToVisible(new Rectangle(0, 0, 1, 1))); // a wrapped text scrolls to itself
	}

	/** Adds what LPD 2 has under one title. */
	private void addParts(String title, String name, List<Lpd2Parts.Part> all) {
		if (all.isEmpty()) {
			return;
		}
		PartPanel.addTo(insert, 14, PartPanel.note(null, words.get(title)));
		WrapRow row = new WrapRow();
		for (Lpd2Parts.Part part : all) {
			JButton chip = chip(name, part.label,
					() -> insert(part.maker.make(script.getScript(), script.getSelectionStart(), script.getSelectionEnd())));
			if (part.hint != null) {
				chip.setToolTipText(words.get(part.hint));
				chip.getAccessibleContext().setAccessibleDescription(words.get(part.hint));
			}
			row.add(chip);
		}
		PartPanel.addTo(insert, 6, row);
	}

	/** The conditions and functions of today's language. A node without parents has no condition. */
	private void fillConditions() {
		if (parts.hasConditions()) {
			PartPanel.addTo(insert, 14, PartPanel.note(null, words.get("tableConditions")));
			PartPanel.addTo(insert, 6, conditions());
		}
		PartPanel.addTo(insert, 14, PartPanel.note(null, words.get("tableFunctions")));
		PartPanel.addTo(insert, 6, chips("insertFunction", parts.getFunctions(), name -> insert(ScriptParts::function, name)));
	}

	private WrapRow conditions() {
		WrapRow conditions = new WrapRow();
		conditions.add(chip("insertAny", "if any", () -> insert(parts.condition(true, script.getScript(), script.getSelectionStart()))));
		conditions.add(chip("insertAll", "if all", () -> insert(parts.condition(false, script.getScript(), script.getSelectionStart()))));
		conditions.add(chip("insertElse", "else", () -> insert(parts.otherwise(script.getScript(), script.getSelectionStart()))));
		return conditions;
	}

	/** Offers the states of the last parent before the cursor, which a comparison needs. */
	private void offerParentStates() {
		if (parts == null) {
			return;
		}
		String text = script.getScript();
		int at = Math.min(script.getSelectionStart(), text.length());
		String parent = lpd2 != null ? lpd2.parentBefore(text, at) : parts.parentBefore(text, at);
		if (parent == null ? offeredParent == null : parent.equals(offeredParent)) {
			return;
		}
		offeredParent = parent;
		parentStates.removeAll();
		List<String> states = parent == null ? Collections.<String>emptyList()
				: lpd2 != null ? lpd2.statesOfParent(parent) : parts.statesOfParent(parent);
		if (!states.isEmpty()) {
			PartPanel.addTo(parentStates, 14, PartPanel.note(null, words.get("tableStatesOf", parent)));
			PartPanel.addTo(parentStates, 6,
					chips("insertParentState", states, state -> insert(ScriptParts::name, state)));
		}
		insert.revalidate();
		insert.repaint();
	}

	private static WrapRow chips(String name, Iterable<String> texts, Consumer<String> action) {
		WrapRow row = new WrapRow();
		for (String text : texts) {
			row.add(chip(name, text, () -> action.accept(text)));
		}
		return row;
	}

	private static JButton chip(String name, String text, Runnable action) {
		JButton chip = Look.chip(name, text);
		chip.putClientProperty("JComponent.minimumWidth", 0);
		chip.addActionListener(e -> action.run());
		return chip;
	}

	private interface Maker {
		ScriptParts.Insertion make(String name, String script, int start, int end);
	}

	private void insert(Maker maker, String name) {
		insert(maker.make(name, script.getScript(), script.getSelectionStart(), script.getSelectionEnd()));
	}

	/** Puts it in the place of what is selected. */
	private void insert(ScriptParts.Insertion made) {
		if (paused != null) {
			return;
		}
		int at = script.getSelectionStart();
		script.replaceSelection(made.text);
		script.setCaretPosition(at + made.cursor);
		script.requestFocusInWindow();
	}

	// ---- the look ----

	@Override
	public void updateUI() {
		super.updateUI();
		if (side != null) { // null while JPanel's constructor calls this
			applyTheme();
			home.setFont(title.getFont());
			if (checked != null) {
				script.mark(checked.getFindings());
				colourAnswer();
			}
		}
	}

	private void colourAnswer() {
		CanvasPalette palette = CanvasPalette.current();
		answer.setForeground(checked.isRefused() ? palette.warning() : checked.isLater() || !checked.getFindings().isEmpty()
				? palette.mutedText() : NodeLook.line(Part.CONTEXT, palette));
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		setBackground(palette.nodeFill());
		int gap = UIScale.scale(10), edge = UIScale.scale(16);
		head.setBorder(BorderFactory.createEmptyBorder(gap, edge, gap, gap));
		answer.setBorder(BorderFactory.createEmptyBorder(0, edge, 0, gap));
		answer.setHorizontalAlignment(SwingConstants.LEADING);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getViewport().setBackground(palette.canvas());
		scroll.getRowHeader().setBackground(palette.canvas());
		side.setPreferredSize(new Dimension(UIScale.scale(216), 0));
		insert.setBorder(BorderFactory.createEmptyBorder(gap, edge, gap, gap));
		problems.setBorder(BorderFactory.createEmptyBorder(gap, edge, gap, gap));
	}

	/** A sentence that wraps, in the text's colour. */
	private static class Message extends javax.swing.JTextArea {

		private static final long serialVersionUID = 1L;

		Message(String text) {
			super(text);
			setName("tableFinding");
			setLineWrap(true);
			setWrapStyleWord(true);
			setEditable(false);
			setFocusable(false);
			setOpaque(false);
		}

		@Override
		public void updateUI() {
			super.updateUI();
			setBorder(null);
			Look.theme(this, Font.PLAIN, 0, false);
		}
	}

	/** Parts below each other, as wide as the tab. */
	private static class Column extends JPanel implements Scrollable {

		private static final long serialVersionUID = 1L;

		Column() {
			setLayout(new javax.swing.BoxLayout(this, javax.swing.BoxLayout.Y_AXIS));
			setOpaque(false);
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle seen, int orientation, int direction) {
			return UIScale.scale(16);
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle seen, int orientation, int direction) {
			return seen.height;
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}
}
