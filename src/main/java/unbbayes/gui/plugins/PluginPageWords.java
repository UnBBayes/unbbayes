package unbbayes.gui.plugins;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import unbbayes.gui.plugins.PluginWords.Action;
import unbbayes.gui.plugins.PluginWords.Button;
import unbbayes.gui.plugins.PluginWords.Line;
import unbbayes.gui.plugins.PluginWords.Notice;
import unbbayes.util.DocsLinks;
import unbbayes.util.extension.install.PluginEntry;
import unbbayes.util.extension.install.PluginEntry.Problem;
import unbbayes.util.extension.install.PluginEntry.State;
import unbbayes.util.extension.install.PluginFacts;
import unbbayes.util.extension.install.PluginFacts.Leftover;
import unbbayes.util.extension.install.PluginPage;
import unbbayes.util.extension.install.PluginShelf;
import unbbayes.util.extension.install.PluginShelf.Connection;

/**
 * What the page of a plug-in says and which buttons it has, as things are when it is made (#4071). As {@link PluginWords}, it has no
 * components, so that every sentence can be tested. The rules are in <i>The page of a plug-in</i> of docs/design/plugin-manager.md.
 */
final class PluginPageWords {

	/** Shown for everything that is smaller, because 0.0 MB would look wrong. */
	private static final long SMALLEST = 100_000;

	/** One column of the facts. */
	static final class Fact {

		final String label;
		final String value;
		/** a second line; null if there is none */
		final String more;
		/** below it; null if there is none */
		final Button link;

		private Fact(String label, String value, String more, Button link) {
			this.label = label;
			this.value = value;
			this.more = more;
			this.link = link;
		}
	}

	/** A copy that isn't used, with its button. */
	static final class Copy {

		final Leftover copy;
		final String text;
		/** shows its folder if it can't be removed from here */
		final Button button;

		private Copy(Leftover copy, String text, Button button) {
			this.copy = copy;
			this.text = text;
			this.button = button;
		}
	}

	private final PluginWords words;
	private final PluginEntry entry;
	private final PluginShelf shelf;
	private final PluginFacts known;
	private final Locale language;

	final String name;
	/** what it does; null for one without texts */
	final String sentence;
	/** <i>Learn from data · Comes with UnBBayes</i> */
	final String about;
	/** the main one; null if there is none now */
	Button main;
	/** in the place of the main button, or before it; null if there is nothing to say */
	String status;
	/** below the main button; null if there is nothing */
	String below;
	/** <i>Go back to 2.0.0</i> or <i>Remove</i>, beside the main button; null if there is none */
	Button other;
	final List<Fact> facts = new ArrayList<Fact>();
	final List<Copy> copies = new ArrayList<Copy>();
	final List<Notice> boxes = new ArrayList<Notice>();
	final List<String> goodFor;
	/** null if it has none */
	final Button tutorial;
	final List<String> goodToKnow;
	/** <i>New in 2.1.0</i> */
	final String newIn;
	final List<String> whatsNew;
	/** null if nobody knows its release */
	final Button allChanges;

	PluginPageWords(PluginWords words, PluginEntry entry, PluginShelf shelf) {
		this.words = words;
		this.entry = entry;
		this.shelf = shelf;
		this.known = shelf.getFacts(entry);
		this.language = words.getLanguage();
		PluginPage page = entry.getPage();
		name = entry.getName(language);
		sentence = page == null ? null : page.getSentence(language);
		about = getAbout(page);
		findButtons();
		findFacts(page);
		findCopies();
		findBoxes(page);
		goodFor = page != null ? page.getGoodFor(language) : entry.isByHand() ? Collections.singletonList(words.get("byHandText")) : Collections.<String>emptyList();
		tutorial = page == null ? null : toDocs(Action.TUTORIAL, page.isSupported() ? "openTutorial" : "openTry", page.getTutorial(language));
		boolean isOther = !entry.isInstalled() || PluginWords.hasNewVersion(entry);
		goodToKnow = page == null ? Collections.<String>emptyList()
				: page.getGoodToKnow(isOther && entry.getNewVersion() != null ? entry.getNewVersion() : entry.getVersion(), language);
		whatsNew = known.getWhatsNew(language);
		newIn = known.getNewIn() == null ? null : words.get("newIn", known.getNewIn());
		allChanges = known.getAllChanges() == null ? null : link(Action.ALL_CHANGES, "allChanges", true);
	}

	private String getAbout(PluginPage page) {
		List<String> all = new ArrayList<String>();
		if (page != null) {
			all.add(words.get(page.getTheme().name()));
		}
		if (known.isWithUnBBayes()) {
			all.add(words.get("comesWith"));
		}
		if (page != null && !page.isSupported()) {
			all.add(words.get("experimental"));
		}
		if (entry.isByHand()) {
			all.add(words.get("byHand"));
		}
		return String.join(" \u00b7 ", all);
	}

	/** @param isOnline whether it opens the browser, so that it is off without the internet */
	private Button link(Action action, String key, boolean isOnline) {
		String text = words.get(key);
		return new Button(action, text, text + ": " + name, isOnline && shelf.getConnection() == Connection.OFFLINE ? words.get("needsInternet") : null);
	}

	private Button toDocs(Action action, String key, String path) {
		return path == null || DocsLinks.page(path) == null ? null : link(action, key, true);
	}

	private void findButtons() {
		Line row = words.row(entry, shelf);
		State state = entry.getState();
		String off = words.blocked(shelf);
		main = state == State.CAN_UPDATE ? words.change(entry, entry.getNewVersion(), shelf) : row.button;
		if (main != null && main.action == Action.SHOW_KEPT) {
			// the row shows the kept files for once; the page doesn't lose its own button for that, such as Install
			Button own = words.stateButton(entry, shelf);
			main = own != null ? own : main;
		}
		boolean isQuiet = state == State.NOTHING || state == State.CAN_UPDATE || state == State.NEEDS_NEWER_UNBBAYES || state == State.NO_WAY || state == State.CAN_REPLACE;
		if (state == State.WAITS || state == State.DOWNLOADING) {
			status = row.text;
		} else if (state == State.NEEDS_NEWER_UNBBAYES) {
			status = row.note;
		} else if (state == State.NOTHING && entry.isInstalled() && entry.getProblem() == null && !entry.isByHand() && shelf.getConnection() == Connection.READY) {
			status = words.get("nothingToDo");
		}
		if (main != null && main.action == Action.INSTALL) {
			below = shelf.getConnection() == Connection.OFFLINE ? words.get("needsInternet") : entry.getPage() == null ? null : entry.getPage().getAlsoNeeds(language);
		} else if (main != null && main.off != null && main.off.equals(words.get("needsInternet"))) {
			below = main.off;
		}
		if (!isQuiet || !entry.isInstalled()) {
			return;
		}
		if (known.getBackTo() != null) {
			String whyOff = null; // it stands below, because a tooltip can't be reached with the keyboard
			if (!known.getKeeping().isEmpty()) {
				whyOff = words.get("backNeeded", words.names(known.getKeeping().subList(0, 1)), entry.getVersion());
			}
			below = below == null ? whyOff : below;
			Button back = new Button(Action.GO_BACK, words.get("goBack", known.getBackTo()), words.get("hearGoBack", name, known.getBackTo()), off != null ? off : whyOff);
			if (main == null && status == null) {
				main = back;
			} else {
				other = back;
			}
		} else if (known.isRemovable() || getPlace() != null) {
			// neither folder is ours to change
			Button remove = new Button(Action.REMOVE, words.get("remove"), words.get("hearRemove", name),
					off != null ? off : known.isRemovable() ? null : words.get(getPlace(), known.getFolder()));
			if (main == null && status == null) {
				main = remove;
			} else if (main == null || main.action != Action.REMOVE) {
				other = remove;
			}
		}
	}

	/** @return the sentence that names the folder it can't be removed from; null if it can, or if it is a part of UnBBayes */
	private String getPlace() {
		return known.isRemovable() ? null : known.isShared() ? "inShared" : entry.isByHand() && known.isInProgram() ? "inProgram" : null;
	}

	private void findFacts(PluginPage page) {
		boolean isNew = PluginWords.hasNewVersion(entry);
		boolean isThere = entry.isInstalled();
		String version = isThere ? entry.getVersion() : entry.getNewVersion() != null ? entry.getNewVersion() : entry.getForNewer();
		if (version != null) {
			String more = null;
			if (entry.getState() == State.UPDATED) {
				more = words.get("afterRestart", entry.getNewVersion());
			} else if (entry.getState() == State.REMOVED && known.getBackTo() != null) {
				more = words.get("afterRestart", known.getBackTo());
			} else if (entry.getState() == State.CAN_UPDATE) {
				more = words.get("isReady", entry.getNewVersion());
			} else if (known.getCameWith() != null) {
				more = words.get("cameWith", known.getCameWith());
			}
			facts.add(new Fact(words.get("factVersion"), version, more, null));
		}
		if (!entry.isByHand()) {
			boolean isHere = entry.getState() == State.INSTALLED || entry.getState() == State.UPDATED || isThere && !isNew;
			long size = isHere ? shelf.getSizeOnDisk(entry) : entry.getSize();
			if (isHere || size > 0) {
				facts.add(new Fact(words.get("factSize"), size < 0 ? "\u2026" : words.megabytes(Math.max(size, SMALLEST), Math.max(size, SMALLEST)) + " MB",
						words.get(isHere ? "onComputer" : isThere ? "forUpdate" : "toDownload"), null));
			}
		}
		if (page != null && page.getPlace(language) != null) {
			String item = page.getItem(language);
			String place = page.getPlace(language);
			facts.add(new Fact(words.get(isThere ? "factWhere" : "factWill"), item != null ? item : place.substring(0, 1).toUpperCase(language) + place.substring(1),
					item == null ? null : place, null));
		}
		findNeeds(page, isThere);
		if (page != null && !page.getReads().isEmpty()) {
			facts.add(new Fact(words.get("factReads"), String.join(", ", page.getReads()), null, null));
		}
		if (entry.isByHand() && known.getFolder() != null) {
			facts.add(new Fact(words.get("factFolder"), known.getFolder().getName(), null, link(Action.SHOW_FOLDER, "showFolder", false)));
		}
	}

	private void findNeeds(PluginPage page, boolean isThere) {
		if (!known.isKnown()) {
			return;
		}
		String also = page == null ? null : page.getAlsoNeeded(language);
		String needed = words.names(known.getNeeds());
		String all = also == null ? needed : needed.isEmpty() ? also : needed + ", " + also;
		facts.add(new Fact(words.get("factNeeds"), all.isEmpty() ? words.get("nothingElse") : all, null,
				page == null ? null : toDocs(Action.HOW_TO, "howTo", page.getHowTo(language))));
		List<PluginEntry> by = new ArrayList<PluginEntry>(known.getNeededBy());
		if (isThere) {
			int others = known.getNeededByOthers().size();
			facts.add(new Fact(words.get("factNeededBy"), by.isEmpty() ? others == 0 ? words.get("nobody") : words.count("missing", others) : words.names(by),
					by.isEmpty() || others == 0 ? null : words.count("andMissing", others), null));
		} else {
			by.addAll(known.getNeededByOthers());
			if (!by.isEmpty()) {
				facts.add(new Fact(words.get("factNeededBy"), words.names(by), null, null));
			}
		}
	}

	private void findCopies() {
		String off = words.blocked(shelf);
		for (Leftover each : known.getLeftovers()) {
			String version = each.getVersion();
			if (each.isLeaving()) {
				copies.add(new Copy(each, words.get("copyGoes", version), new Button(Action.UNDO, words.get("undo"), words.get("hearUndo", name + " " + version), off)));
				continue;
			}
			String text = each.getKind() == Leftover.Kind.FOR_OLDER ? words.get("copyForOlder", version, each.getUnBBayes())
					: each.getKind() == Leftover.Kind.TWICE ? words.get("copyTwice") : words.get(each.isShared() ? "olderShared" : "copyOlder", version);
			Button remove = each.isRemovable() || off != null ? new Button(Action.REMOVE, words.get("removeCopy", version), words.get("hearRemove", name + " " + version), off)
					: link(Action.SHOW_FOLDER, "showFolder", false); // the folder that UnBBayes 4 uses too, where nothing is changed from here
			copies.add(new Copy(each, text, remove));
		}
	}

	private void findBoxes(PluginPage page) {
		if (words.blocked(shelf) != null) { // the buttons are off, and the list with its box isn't shown
			box(Notice.Kind.REASON, null, words.blocked(shelf));
		}
		Line row = words.row(entry, shelf);
		switch (entry.getState()) {
		case FAILED:
			box(Notice.Kind.REASON, row.bold, entry.getFailedWith() != null ? row.text : words.reason(entry, shelf));
			break;
		case NOT_CHANGED:
			box(Notice.Kind.REASON, row.bold, words.reason(entry, shelf));
			break;
		case UPDATED:
		case INSTALLED:
		case REMOVED:
			int end = row.text.indexOf(". ") + 1; // the first sentence is bold, as in the pictures
			box(Notice.Kind.QUIET, end == 0 ? null : row.text.substring(0, end), join(row.text.substring(end).trim(), row.note));
			break;
		case NO_WAY:
			box(Notice.Kind.QUIET, null, entry.getReplacement() == null ? row.note : join(row.text, row.note));
			break;
		case CAN_REPLACE:
			box(Notice.Kind.QUIET, null, join(row.text, row.note));
			break;
		case CAN_UPDATE:
		case CAN_INSTALL:
			box(Notice.Kind.QUIET, null, words.offerOnly(entry.getOffer()));
			break;
		default:
		}
		boolean isDone = entry.getState() == State.UPDATED || entry.getState() == State.REMOVED;
		if (entry.getProblem() != null && !isDone) {
			findProblem();
		}
		if (getPlace() != null) {
			File folder = known.getFolder();
			boxes.add(new Notice(Notice.Kind.QUIET, null, words.get(getPlace(), "").trim(), null, null,
					new Button(Action.SHOW_FOLDER, folder.getPath(), words.get("showFolder")), null));
		}
		if (page != null && page.getExperimental(language) != null) {
			box(Notice.Kind.QUIET, words.get("experimental") + ".", page.getExperimental(language));
		}
	}

	private void findProblem() {
		if (!entry.isByHand() || entry.getProblem() != Problem.MADE_FOR_OLDER) {
			box(Notice.Kind.REASON, null, words.problem(entry, shelf));
			return;
		}
		String now = shelf.getUnBBayes().substring(0, shelf.getUnBBayes().indexOf('.'));
		box(Notice.Kind.REASON, words.get("notInUse"), known.getAuthor() == null ? words.get("oldNoAuthor", entry.getProblemVersion(), now)
				: words.get("oldAuthor", entry.getProblemVersion(), now, known.getAuthor()));
	}

	private void box(Notice.Kind kind, String bold, String text) {
		if (text != null) {
			boxes.add(new Notice(kind, bold, text, null));
		}
	}

	private static String join(String... all) {
		return String.join(" ", Arrays.stream(all).filter(each -> each != null && !each.isEmpty()).toArray(String[]::new));
	}
}
