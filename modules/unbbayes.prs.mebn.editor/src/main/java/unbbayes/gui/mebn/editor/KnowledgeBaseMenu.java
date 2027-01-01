package unbbayes.gui.mebn.editor;

import java.util.Collection;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Cursor;
import java.awt.Font;
import java.io.File;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.HashMap;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.util.Debug;
import unbbayes.prs.mebn.RemovedObservations;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.controller.FileHistoryController;
import unbbayes.controller.mebn.ModelController;
import unbbayes.gui.OpenedExample;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.gui.SimpleFileFilter;
import unbbayes.gui.mebn.plugin.KnowledgeBaseSection;
import unbbayes.prs.mebn.kb.FindingsFile;
import unbbayes.prs.mebn.kb.FindingsLoad;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.EngineBusyException;

/**
 * The menu of the header's <i>Knowledge base</i> button (#2879): what is loaded and from which file, and loading, saving and
 * clearing evidence. A knowledge base that keeps its evidence elsewhere loads and saves without a file, and a plug-in's
 * {@link KnowledgeBaseSection} says what else shows. Opening the menu makes no knowledge base: before the first use there is
 * none, and then it is PowerLoom, which has files.
 */
class KnowledgeBaseMenu {

	/** What the menu needs from the editor. */
	interface Host {

		/** @return the plug-in's section for the knowledge base in use, or null */
		KnowledgeBaseSection section();

		/**
		 * @return those that a plug-in finds in the model's own file, whatever knowledge base is chosen, as a save writes
		 *         the file with any; null if Save writes no observations into it, or no plug-in can say
		 */
		default Collection<RandomVariableFinding> inModelFile(List<RandomVariableFinding> observations) {
			return null;
		}

		/** Saves the model as <i>File &rsaquo; Save</i> does. @return whether it was saved; null if it can't be from here */
		default Boolean saveModel() {
			return null;
		}

		/** A plug-in's section failed. */
		void failed(Throwable error);

		/** Shows a line in the status line. */
		void say(String text);

		/** Shows what went wrong, until the user closes it. */
		void warn(String text);

		/** Asks before something is lost. @param action the word on the button that does it */
		boolean confirm(String question, String action);

		/** Shows a line in the status line, with a word that shows what wasn't loaded. @param source the file's name, or null */
		void say(String text, List<FindingsLoad.Problem> problems, String source);

		/**
		 * Asks which values win where the model has another one than the file.
		 *
		 * @param source the file's name; null if there is no file
		 * @return null to load nothing
		 */
		FindingsLoad.Choice choose(FindingsLoad load, String source);

		/** @return why nothing can be loaded, saved or cleared now; null when it can. While it can't, a question uses the knowledge base (#2880) */
		String paused();

		/** The model's entities and observations are others now. */
		void modelChanged();

		void showOptions();
	}

	/** A set of evidence that comes with the example that the window shows. */
	static final class ExampleSet {
		private final File file;
		private final String name;
		private final String description;
		/** Whether the description says the file's folder. */
		private boolean ofFolder;
		/** Whether what the file says is loaded. */
		private boolean loaded;

		ExampleSet(File file, String name, String description) {
			this.file = file;
			this.name = name;
			this.description = description;
		}

		String name() {
			return name;
		}

		String description() {
			return description;
		}

		File file() {
			return file;
		}

		boolean isLoaded() {
			return loaded;
		}
	}

	private final Words words;
	private final ModelController commands;
	private final Entities entities;
	private final Evidence evidence;
	private final Component window;
	private final Host host;
	/** The names of the files that were loaded, since the evidence was cleared last. */
	private final Set<String> loaded = new LinkedHashSet<String>();
	/** Asks for a file, to load or not; null for none. Tests answer here. */
	private BiFunction<JFileChooser, Boolean, File> choose = this::ask;

	/** The sets of the example; none for a model of the user's own, or a Core that doesn't say which example it opened. */
	private Supplier<List<ExampleSet>> examples = this::ofTheExample;
	/** The model's entities and observations as it was opened. */
	private final AsOpened opened;
	/** What was there when nothing would be lost by replacing it: as opened, as a set left it, or as saved. */
	private AsOpened kept;
	/** What the model's own file has; <i>File &rsaquo; Save</i> says what it hasn't. A file of evidence doesn't count here. */
	private AsOpened inModelFile;
	/**
	 * The files that were loaded since the evidence was cleared or a set replaced it, each with what it brought: a file has
	 * a tick while some of that is there, whatever took the rest away.
	 */
	/** The observations that example sets have taken the place of, which <i>Clear</i> gives back to the model's file. */
	private final List<RandomVariableFinding> replacedBySets = new ArrayList<RandomVariableFinding>();
	private final Map<File, Set<Object>> loadedFiles = new HashMap<File, Set<Object>>();
	/** The set that is loaded, or null. */
	private File set;
	/** What the model held right after that set was loaded; saving moves {@link #kept} on, not this. */
	private AsOpened asSet;

	KnowledgeBaseMenu(Words words, ModelController commands, Entities entities, Evidence evidence, Component window, Host host) {
		this.words = words;
		this.commands = commands;
		this.entities = entities;
		this.evidence = evidence;
		this.window = window;
		this.host = host;
		opened = AsOpened.of(commands.getModel());
		kept = opened;
		inModelFile = opened;
	}

	/** A list of evidence with its heading and the line that says what a click does. */
	static final class Group {
		final String heading, line;
		final List<ExampleSet> sets;

		private Group(String heading, String line, List<ExampleSet> sets) {
			this.heading = heading;
			this.line = line;
			this.sets = sets;
		}
	}

	/** What the knowledge base and the plug-in's section say. */
	private static class Said {
		/** The section's title and details; empty without a section. */
		private final List<String> lines = new ArrayList<String>();
		private boolean hasSection, loadsAndSaves, loadsFiles, savesFiles;
		/** The endings of the files that can be loaded. */
		private String[] endings;
		/** The names and tooltips of the commands, as the section says them. */
		private String loadName, loadTip, saveName, saveTip;
	}

	/** What was said before the question that is being answered. */
	private Said before;

	/** Asks the knowledge base now for what the menu says: while a question is being answered it can't be asked. */
	void remember() {
		before = read();
	}

	private Said said() {
		return host.paused() != null && before != null ? before : read();
	}

	private Said read() {
		Said said = new Said();
		KnowledgeBase used = commands.getKnowledgeBaseInUse();
		KnowledgeBaseSection section = host.section();
		said.hasSection = section != null;
		if (section != null) {
			try {
				said.lines.add(section.getTitle(used));
				said.lines.addAll(section.getDetails(used));
			} catch (RuntimeException | LinkageError e) {
				host.failed(e);
			}
		}
		said.loadsAndSaves = asksToLoadAndSave(section, used);
		said.loadsFiles = hasFiles(used, true);
		// no knowledge base is made yet: the one that would be, PowerLoom, reads these
		said.endings = used == null ? new String[] { "plm" } : said.loadsFiles ? used.getSupportedLocalFileExtension(true) : null;
		said.savesFiles = hasFiles(used, false);
		String load = words.get(said.loadsFiles ? "loadEvidence" : "loadEvidenceNoFile");
		String save = words.get(said.savesFiles ? "saveEvidence" : "saveEvidenceNoFile");
		said.loadName = load;
		said.saveName = save;
		if (section != null && said.loadsAndSaves) {
			try {
				said.loadName = section.getLoadName(used, load);
				said.loadTip = section.getLoadTooltip(used);
				said.saveName = section.getSaveName(used, save);
				said.saveTip = section.getSaveTooltip(used);
			} catch (RuntimeException | LinkageError e) {
				host.failed(e);
			}
		}
		return said;
	}

	/** @return the menu, for what is loaded now */
	JPopupMenu menu() {
		JPopupMenu menu = new JPopupMenu();
		menu.setName("knowledgeBaseMenu");
		Said said = said();
		if (said.hasSection) {
			int style = Font.BOLD;
			for (String line : said.lines) {
				addLine(menu, line, style, style == Font.PLAIN);
				style = Font.PLAIN;
			}
			menu.addSeparator();
		}
		boolean loads = said.loadsAndSaves;
		if (loads) {
			addLine(menu, whatIsLoaded(), Font.BOLD, false);
			if (!loaded.isEmpty()) {
				addLine(menu, words.get("loadedFrom", String.join(", ", loaded)), Font.PLAIN, true);
			}
			menu.addSeparator();
			if (said.loadsFiles) {
				addExampleSets(menu);
				addOwnFiles(menu);
			}
			named(item(menu, "loadEvidence", "loadEvidence", this::load), said.loadName, said.loadTip);
			named(item(menu, "saveEvidence", "saveEvidence", this::save), said.saveName, said.saveTip);
		}
		// not only with files: what was added in the editor is cleared too
		item(menu, "clearEvidence", "clearEvidence", this::clear).setEnabled(entities.count() + evidence.count() > 0);
		menu.addSeparator();
		item(menu, "chooseKnowledgeBase", "chooseKnowledgeBase", host::showOptions);
		if (host.paused() != null) {
			Pause.apply(menu, host.paused());
		}
		return menu;
	}

	private static void named(JMenuItem item, String name, String tooltip) {
		item.setText(name);
		item.setToolTipText(tooltip);
	}

	/** <i>Evidence for this example</i>: one item for each set, with a tick on the one that is loaded. */
	private void addExampleSets(JPopupMenu menu) {
		List<ExampleSet> sets = exampleSets();
		if (sets.isEmpty()) {
			return;
		}
		addLine(menu, words.get("exampleEvidence"), Font.BOLD, false);
		addLine(menu, words.get("oneAtATime"), Font.PLAIN, true);
		int number = 0;
		for (ExampleSet one : sets) {
			JCheckBoxMenuItem item = new JCheckBoxMenuItem(twoLines(one, false), one.file.equals(set));
			item.setName("exampleEvidence" + number++);
			item.getAccessibleContext().setAccessibleName(one.name);
			item.getAccessibleContext().setAccessibleDescription(one.description);
			item.setToolTipText(one.description.isEmpty() ? null : one.description);
			item.addActionListener(e -> loadSet(one));
			menu.add(item);
		}
		menu.addSeparator();
	}

	/** <i>In this model's folder</i> and <i>Used last with this model</i>: one item for each file; a click adds it. */
	private void addOwnFiles(JPopupMenu menu) {
		List<Group> groups = ownGroups("inFolder", "usedLast");
		int number = 0;
		for (Group group : groups) {
			addLine(menu, group.heading, Font.BOLD, false);
			addLine(menu, group.line, Font.PLAIN, true);
			for (ExampleSet one : group.sets) {
				JCheckBoxMenuItem item = new JCheckBoxMenuItem(twoLines(one, false), one.loaded);
				item.setName("ownEvidence" + number++);
				item.getAccessibleContext().setAccessibleName(one.name);
				item.getAccessibleContext().setAccessibleDescription(one.description);
				item.setToolTipText(one.file.getPath());
				item.addActionListener(e -> add(one.file));
				menu.add(item);
			}
			menu.addSeparator();
		}
	}

	/**
	 * @param inFolder the key of the heading of the files in the model's folder
	 * @param usedLast the key of the heading of those used last
	 * @return the lists of a model of the user's own that have files; none for an example, a model that was never saved,
	 *         or a knowledge base without files
	 */
	List<Group> ownGroups(String inFolder, String usedLast) {
		List<Group> groups = new ArrayList<Group>();
		File model = modelFile();
		if (model == null || host.paused() != null && before == null) {
			return groups; // or the knowledge base would be asked while a question uses it
		}
		Said said = said();
		if (!said.loadsFiles) {
			return groups;
		}
		List<File> folder = EvidenceFiles.inFolder(model, said.endings);
		List<ExampleSet> inIt = new ArrayList<ExampleSet>();
		for (File file : folder) {
			inIt.add(new ExampleSet(file, file.getName(), ""));
		}
		// the sets of an example that was saved as this model are used with it, and keep their names
		List<ExampleSet> used = new ArrayList<ExampleSet>();
		List<File> listed = new ArrayList<File>(folder);
		for (File file : EvidenceFiles.usedLast(model, folder)) {
			ExampleSet last = new ExampleSet(file, file.getName(),
					words.get("inPath", EvidenceFiles.said(file.getParentFile())));
			last.ofFolder = true;
			used.add(last);
			listed.add(file);
		}
		for (ExampleSet one : examples.get()) {
			File file = one.file.getAbsoluteFile();
			int at = 0;
			while (at < used.size() && !used.get(at).file.equals(file)) {
				at++;
			}
			if (at < used.size()) {
				used.set(at, new ExampleSet(file, one.name, one.description));
			} else if (used.size() < EvidenceFiles.MOST && file.isFile() && !listed.contains(file)) {
				used.add(new ExampleSet(file, one.name, one.description));
			}
		}
		Set<Object> there = AsOpened.of(commands.getModel()).items();
		for (List<ExampleSet> list : Arrays.asList(inIt, used)) {
			for (ExampleSet one : list) {
				Set<Object> brought = loadedFiles.get(one.file);
				one.loaded = brought != null && !Collections.disjoint(brought, there);
			}
		}
		if (!inIt.isEmpty()) {
			groups.add(new Group(words.get(inFolder), words.get("eachAdds"), inIt));
		}
		if (!used.isEmpty()) {
			groups.add(new Group(words.get(usedLast), words.get("eachAdds"), used));
		}
		return groups;
	}

	/** @return the sets to offer: none once the model has a file of the user's own */
	List<ExampleSet> exampleSets() {
		return hasFile() ? Collections.<ExampleSet>emptyList() : examples.get();
	}

	/**
	 * @return the set's name, and under it what it says, in the size and colour of the line that says one set at a time
	 */
	static String twoLines(ExampleSet set, boolean boldName) {
		// a card's text wraps at its spaces; a file's name and folder have none, so there they are cut to the card
		int longest = !boldName ? LONGEST : set.name.equals(set.file.getName()) ? ON_A_CARD : Integer.MAX_VALUE;
		String name = cut(set.name, false, longest);
		if (boldName && set.loaded) {
			name = "\u2713 " + name; // a card has no tick of its own
		}
		return twoLines(name, set.ofFolder ? EvidenceFiles.cutBetweenFolders(set.description, longest)
				: cut(set.description, false, longest), boldName);
	}

	/** @return a menu item's two lines: the name, and under it what it says, muted and smaller */
	static String twoLines(String title, String says, boolean boldName) {
		JLabel muted = Look.plain("");
		Look.theme(muted, Font.PLAIN, -1, true);
		String name = html(title);
		return "<html>" + (boldName ? "<b>" + name + "</b>" : name) + (says.isEmpty() ? ""
				: String.format("<br><span style='font-weight: normal; font-size: %dpt; color: #%06x'>", muted.getFont().getSize(),
						muted.getForeground().getRGB() & 0xffffff) + html(says) + "</span>");
	}

	/** The most characters of a name or line of a list; the whole text is its tooltip. */
	private static final int LONGEST = 56;

	/** The same for a file on a card in <i>Ask</i>, which is narrower. */
	private static final int ON_A_CARD = 28;

	/** @param start whether the start goes rather than the end */
	static String cut(String text, boolean start, int longest) {
		if (text.length() <= longest) {
			return text;
		}
		return start ? "\u2026" + text.substring(text.length() - longest + 1) : text.substring(0, longest - 1) + "\u2026";
	}

	private static String html(String text) {
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	/** @return whether the model has a file of its own, as after <i>Save as</i>: then it is the user's, not the example */
	private boolean hasFile() {
		return modelFile() != null;
	}

	/** @return the model's own file; null for an example and a model that was never saved */
	private File modelFile() {
		for (Component c = window; c != null; c = c.getParent()) {
			if (c instanceof UnBBayesModule) {
				return ((UnBBayesModule) c).getFile();
			}
		}
		return null;
	}

	/** @return the sets of the example that the window was opened from */
	private List<ExampleSet> ofTheExample() {
		List<ExampleSet> sets = new ArrayList<ExampleSet>();
		try {
			OpenedExample example = OpenedExample.of(window);
			if (example != null) {
				for (OpenedExample.Evidence evidence : example.getEvidence()) {
					sets.add(new ExampleSet(evidence.getFile(), evidence.getName(), evidence.getDescription()));
				}
			}
		} catch (LinkageError e) {
			// a Core that doesn't have the class doesn't say which example it opened: no list
		}
		return sets;
	}

	private List<RandomVariableFinding> observations() {
		List<RandomVariableFinding> all = new ArrayList<RandomVariableFinding>();
		commands.getModel().getDomainResidentNodes().forEach(node -> all.addAll(node.getRandomVariableFindingList()));
		return all;
	}

	/** @return whether what is loaded is this set of the example, as it was loaded */
	boolean holds(File file) {
		return file.equals(set) && AsOpened.of(commands.getModel()).equals(asSet);
	}

	/**
	 * @return what to say after <i>File &rsaquo; Save</i>, which writes the model and no observation that was added or changed
	 *         (#5022); null if there is none
	 */
	String notInSavedModel() {
		AsOpened now = AsOpened.of(commands.getModel());
		int missing = now.observationsNotIn(inModelFile);
		Set<Object> written = now.observationItemsNotIn(inModelFile);
		savedWithModel(now);
		written.removeAll(now.observationItemsNotIn(inModelFile));
		int left = now.observationsNotIn(inModelFile);
		if (missing == left) {
			return left == 0 ? null : words.count("savedWithout", left);
		}
		String said = savedNew(missing - left, written);
		return left == 0 ? said : said + " " + words.count("leftOut", left);
	}

	/** Says how many observations were written, and how many of them a file or an example set brought (#5022). */
	private String savedNew(int count, Set<Object> written) {
		Set<String> files = new HashSet<String>();
		Set<Object> fromFiles = new HashSet<Object>();
		loadedFiles.forEach((file, brought) -> {
			Set<Object> here = new HashSet<Object>(written);
			here.retainAll(brought);
			if (!here.isEmpty()) {
				files.add(file.getName());
				fromFiles.addAll(here);
			}
		});
		if (fromFiles.isEmpty()) {
			return words.count("savedNew", count);
		}
		String source = files.size() == 1 ? files.iterator().next() : words.get("savedFromFiles");
		return count == 1 ? words.get("savedNewFromOne", source) : words.get("savedNewFromMany", count, fromFiles.size(), source);
	}

	/** @return whether <i>Save evidence</i> works with this knowledge base: a triplestore has no way to */
	boolean canSaveEvidence() {
		return loadsAndSaves();
	}

	/** @return whether observations were added, changed or removed since they were last loaded or saved */
	boolean hasUnsavedEvidence() {
		return !AsOpened.of(commands.getModel()).hasObservationsOf(kept);
	}

	/** What the knowledge base brought when the model was opened is in the model's file. @param before what there was before */
	void cameWithModel(AsOpened before) {
		AsOpened now = AsOpened.of(commands.getModel());
		kept = kept.with(before, now);
		inModelFile = inModelFile.with(before, now);
	}

	/**
	 * Loads a set into the example as it was opened, in the place of what is there. What the user added or changed is asked
	 * about first. If the file can't be read, what was there stays.
	 */
	void loadSet(ExampleSet one) {
		work("loadFailed", () -> {
			AsOpened now = AsOpened.of(commands.getModel());
			boolean changed = !now.equals(kept);
			if (one.file.equals(set) && now.equals(asSet)) {
				return;
			}
			if (changed && entities.count() + evidence.count() > 0
					&& !host.confirm(words.get("replaceEvidence", one.name), words.get("replace"))) {
				return;
			}
			commands.getKnowledgeBase(); // before anything is taken away: there may be none to load into
			Runnable putBack = AsOpened.keep(commands);
			List<RandomVariableFinding> had = observations();
			boolean done = false;
			FindingsLoad load = null;
			try {
				opened.restore(commands);
				try {
					load = commands.readFindings(one.file);
				} catch (FindingsFile.UnreadableException e) {
					host.warn(words.get("loadUnreadable", one.file.getName(), String.valueOf(e.getLine())));
					return;
				}
				FindingsLoad.Choice choice = null;
				if (!load.getDifferences().isEmpty()) {
					choice = host.choose(load, one.file.getName());
					if (choice == null) {
						return;
					}
				}
				commands.loadFindings(load, choice);
				done = true;
			} finally {
				if (!done) {
					putBack.run(); // nothing changed, so the Undo steps stay
				} else {
					// what the set replaced, the user removed (#4947)
					had.removeAll(observations());
					had.forEach(RemovedObservations.of(commands.getModel())::record);
					replacedBySets.addAll(had);
					set = one.file;
					kept = AsOpened.of(commands.getModel());
					asSet = kept;
					loadedFiles.clear();
					brought(one.file, opened);
					remember(one.file);
					loaded.clear();
					loaded.add("\"" + one.name + "\""); // the set as the list names it, not its file
					host.modelChanged();
				}
			}
			sayLoaded(load, one.file.getName());
		});
	}

	/**
	 * Makes the records follow what the model's file states after a save: a changed value replaces the old one, and what was
	 * taken out is no longer there, so putting it back is a change again.
	 */
	private void savedWithModel(AsOpened now) {
		List<RandomVariableFinding> current = observations();
		List<RandomVariableFinding> before = inModelFile.findingsNotIn(now);
		List<RandomVariableFinding> all = new ArrayList<RandomVariableFinding>(current);
		all.addAll(before);
		Collection<RandomVariableFinding> stated = host.inModelFile(all);
		if (stated == null) {
			return; // Save doesn't write this knowledge base
		}
		before.removeAll(stated);
		current.retainAll(stated);
		inModelFile = inModelFile.without(before).plus(current);
		kept = kept.without(before).plus(current);
	}

	/** @return whether evidence is loaded and saved here; false if it stays where it is, as in a triplestore */
	boolean loadsAndSaves() {
		return host.paused() != null && before != null ? before.loadsAndSaves
				: asksToLoadAndSave(host.section(), commands.getKnowledgeBaseInUse());
	}

	private boolean asksToLoadAndSave(KnowledgeBaseSection section, KnowledgeBase used) {
		try {
			return section == null || section.canLoadAndSave(used);
		} catch (RuntimeException | LinkageError e) {
			host.failed(e);
			return true;
		}
	}

	private static boolean hasFiles(KnowledgeBase used, boolean toLoad) {
		return used == null || used.supportsLocalFile(toLoad);
	}

	/** @return "16 entities, 36 observations" */
	private String whatIsLoaded() {
		int found = entities.count(), observed = evidence.count();
		return (found == 0 ? words.get("entitiesZero") : words.count("entities", found)) + ", "
				+ (observed == 0 ? words.get("observationsZero") : words.count("observations", observed));
	}

	private static JMenuItem item(JPopupMenu menu, String name, String text, Runnable action, Words words) {
		JMenuItem item = new JMenuItem(words.get(text));
		item.setName(name);
		item.addActionListener(e -> action.run());
		menu.add(item);
		return item;
	}

	private JMenuItem item(JPopupMenu menu, String name, String text, Runnable action) {
		return item(menu, name, text, action, words);
	}

	/** Adds a line that is only read, not a command. A screen reader says the lines when the menu opens: they are its description. */
	private static void addLine(JPopupMenu menu, String text, int style, boolean muted) {
		JLabel line = Look.plain(text);
		Look.theme(line, style, muted ? -1 : 0, muted);
		line.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(3), UIScale.scale(12), UIScale.scale(3), UIScale.scale(12)));
		line.setAlignmentX(Component.CENTER_ALIGNMENT); // as the items, or the layout sets them apart
		line.setMaximumSize(new Dimension(Short.MAX_VALUE, line.getPreferredSize().height));
		menu.add(line);
		String before = menu.getAccessibleContext().getAccessibleDescription();
		menu.getAccessibleContext().setAccessibleDescription(before == null ? text : before + "\n" + text);
	}

	/** Something that uses the knowledge base. */
	private interface Work {
		void run() throws Exception;
	}

	/**
	 * Does something with the knowledge base while the pointer says to wait. When the engine is busy nothing is done, and the
	 * status line says what uses it.
	 *
	 * @param problem the key of what a warning says when it fails, before the reason
	 */
	private void work(String problem, Work work) {
		if (host.paused() != null) {
			host.say(host.paused());
			return;
		}
		Cursor before = window.isCursorSet() ? window.getCursor() : null;
		window.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
		try {
			work.run();
		} catch (EngineBusyException e) {
			host.say(e.getMessage());
		} catch (Exception e) {
			e.printStackTrace();
			host.warn(words.get(problem, reason(e)));
		} finally {
			window.setCursor(before);
		}
	}

	/** @return the first line of what an error says: PowerLoom's message can be a whole stack trace */
	private static String reason(Exception e) {
		String message = e.getMessage() == null ? "" : e.getMessage().trim();
		return message.isEmpty() ? e.getClass().getSimpleName() : message.split("\\R", 2)[0];
	}

	void load() {
		load(null);
	}

	/** Adds what the file says to what is there. */
	void add(File file) {
		load(file);
	}

	/** @param given the file; null to ask for one, if the knowledge base loads from files */
	private void load(File given) {
		work("loadFailed", () -> {
			KnowledgeBase base = commands.getKnowledgeBase();
			File file = given;
			if (file == null && base.supportsLocalFile(true)) {
				file = choose.apply(chooser(base, true), true);
				if (file == null) {
					return;
				}
			}
			String source = file == null ? null : file.getName();
			FindingsLoad load;
			try {
				load = commands.readFindings(file); // nothing is loaded yet
			} catch (FindingsFile.UnreadableException e) {
				host.warn(words.get("loadUnreadable", source, String.valueOf(e.getLine())));
				return;
			}
			FindingsLoad.Choice choice = null;
			if (!load.getDifferences().isEmpty()) {
				choice = host.choose(load, source);
				if (choice == null) {
					return;
				}
			}
			AsOpened before = AsOpened.of(commands.getModel());
			try {
				commands.loadFindings(load, choice);
				kept = kept.with(before, AsOpened.of(commands.getModel())); // closing needn't ask about what a file has
				if (source != null) {
					loaded.add(source);
					brought(file, before);
					remember(file);
				}
			} finally {
				host.modelChanged(); // also when it stopped halfway: what it loaded is in the model
			}
			sayLoaded(load, source);
		});
	}

	/** Notes what the file that was just loaded brought to what was there before; if nothing new, all that it met. */
	private void brought(File file, AsOpened before) {
		Set<Object> brought = AsOpened.of(commands.getModel()).items();
		Set<Object> all = new HashSet<Object>(brought);
		brought.removeAll(before.items());
		loadedFiles.put(file.getAbsoluteFile(), brought.isEmpty() ? all : brought);
	}

	private void remember(File used) {
		File model = modelFile();
		if (model != null) {
			EvidenceFiles.remember(model, used);
		}
	}

	private void sayLoaded(FindingsLoad load, String source) {
		int leftOut = (int) load.getProblems().stream().filter(FindingsLoad.Problem::isLeftOut).count();
		String text = words.get("loadedNow", whatIsLoaded()) + (leftOut == 0 ? "" : " " + words.count("notLoaded", leftOut));
		if (load.getProblems().isEmpty()) {
			host.say(text);
		} else {
			host.say(text, load.getProblems(), source);
		}
		if (!load.getUnread().isEmpty()) {
			host.warn(words.get("loadedInPart"));
		}
	}

	/** @return whether the observations were written */
	boolean save() {
		boolean[] written = new boolean[1];
		work("saveFailed", () -> {
			KnowledgeBase base = commands.getKnowledgeBase();
			// no knowledge base gets uncertain evidence (MEBNQueryService), so this is said before it is lost (#3319)
			int uncertain = evidence.countUncertain();
			if (uncertain > 0 && !host.confirm(words.count("saveUncertain", uncertain), words.get("saveRest"))) {
				return;
			}
			if (base.keepsFactsInModel() && host.inModelFile(Collections.emptyList()) != null) {
				// the observations are part of the model: File > Save writes them, in one safe save (#5022)
				Boolean saved = host.saveModel();
				if (saved != null) {
					// Save as, offered after a failure, may have chosen a format that keeps no facts
					written[0] = saved && host.inModelFile(Collections.emptyList()) != null;
					return;
				}
			}
			if (!base.supportsLocalFile(false)) {
				KnowledgeBaseSection section = host.section();
				String question = section == null ? null : section.getSaveQuestion(base);
				if (question != null && !host.confirm(question, words.get("replace"))) {
					return;
				}
				commands.saveGenerativeMTheory(null); // it keeps the model too, as in the classic editor
				saveEvidence(null);
				written[0] = true;
				if (uncertain == 0) {
					kept = AsOpened.of(commands.getModel()); // all of it is in the ontology
					inModelFile = kept; // and the ontology is part of the model
				}
				host.say(words.get("savedNow", words.count("observations", evidence.count() - uncertain)));
				return;
			}
			File file = choose.apply(chooser(base, false), false);
			if (file == null) {
				return;
			}
			file = withEnding(file, base.getSupportedLocalFileExtension(false));
			if (file.exists() && !host.confirm(words.get("replaceFile", file.getName()), words.get("replace"))) {
				return;
			}
			try {
				saveEvidence(file);
			} catch (UncheckedIOException e) { // the file couldn't be written: the same message as for a model (#3865)
				e.printStackTrace();
				host.warn(reason(e));
				return;
			}
			if (uncertain == 0) {
				kept = AsOpened.of(commands.getModel()); // all of it is in the file
			}
			written[0] = true;
			host.say(words.get("savedTo", file.getName()));
		});
		return written[0];
	}

	/** A knowledge base that can't take a removal out puts the observation back in the model, so the lists are read again (#4947). */
	private void saveEvidence(File file) {
		try {
			commands.saveFindings(file);
		} catch (IllegalStateException e) {
			host.modelChanged();
			throw e;
		}
	}

	void clear() {
		if (host.paused() != null) {
			host.say(host.paused());
		} else if (host.confirm(words.get(loadsAndSaves() ? "clearQuestion" : "clearQuestionTriplestore"), words.get("clear"))) {
			work("clearFailed", () -> {
				commands.clearFindings();
				// what a set replaced goes the way of the rest: the model's file keeps it (#5022)
				replacedBySets.forEach(RemovedObservations.of(commands.getModel())::clear);
				replacedBySets.clear();
				loaded.clear();
				loadedFiles.clear();
				set = null;
				host.modelChanged(); // what was removed is still in its file, so closing asks (#5022)
				host.say(words.get("clearedNow"));
			});
		}
	}

	/** @return the file, with the knowledge base's first ending if its name has none */
	private static File withEnding(File file, String[] endings) {
		if (file.getName().indexOf('.') >= 0 || endings == null || endings.length == 0) {
			return file;
		}
		String ending = endings[0].startsWith(".") ? endings[0] : "." + endings[0];
		return new File(file.getParentFile(), file.getName() + ending);
	}

	private JFileChooser chooser(KnowledgeBase base, boolean toLoad) {
		JFileChooser chooser = new JFileChooser(toLoad ? loadFolder() : FileHistoryController.getInstance().getCurrentDirectory());
		chooser.setName(toLoad ? "loadEvidenceFile" : "saveEvidenceFile");
		chooser.setDialogTitle(words.get(toLoad ? "loadEvidence" : "saveEvidence").replace("\u2026", ""));
		String[] endings = base.getSupportedLocalFileExtension(toLoad);
		if (endings != null && endings.length > 0) {
			String description = base.getSupportedLocalFileDescription(toLoad);
			chooser.setFileFilter(new SimpleFileFilter(endings, description == null ? String.join(", ", endings) : description));
		}
		return chooser;
	}

	/** @return the model's folder; for an example, that of its evidence; else the folder used last */
	private File loadFolder() {
		File model = modelFile();
		if (model != null) {
			return model.getAbsoluteFile().getParentFile();
		}
		List<ExampleSet> sets = examples.get();
		return sets.isEmpty() ? FileHistoryController.getInstance().getCurrentDirectory()
				: sets.get(0).file.getAbsoluteFile().getParentFile();
	}

	private File ask(JFileChooser chooser, boolean toLoad) {
		int answer = toLoad ? chooser.showOpenDialog(window) : chooser.showSaveDialog(window);
		return answer == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile() : null;
	}

	/** Gives the sets of an example instead of the window's, for tests. */
	void setExampleSets(List<ExampleSet> sets) {
		examples = () -> sets;
	}

	/** Answers instead of the file dialog, for tests. */
	void setChoose(BiFunction<JFileChooser, Boolean, File> choose) {
		this.choose = choose;
	}
}
