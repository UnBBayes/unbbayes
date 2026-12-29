package unbbayes.gui.plugins;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.stream.Collectors;

import unbbayes.gui.plugins.resources.PluginManagerResources;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.install.PluginEntry;
import unbbayes.util.extension.install.PluginFacts;
import unbbayes.util.extension.install.PluginEntry.Blame;
import unbbayes.util.extension.install.PluginEntry.NotSaved;
import unbbayes.util.extension.install.PluginEntry.Offer;
import unbbayes.util.extension.install.PluginEntry.State;
import unbbayes.util.extension.install.PluginInstallException.Kind;
import unbbayes.util.extension.install.PluginShelf;
import unbbayes.util.extension.install.StartMemory;
import unbbayes.util.extension.install.PluginShelf.Connection;
import unbbayes.util.extension.install.WaitingChange;

/**
 * What the plug-in manager says: the sentence and the button of each row, the box on top, the foot and the questions. It has no
 * components, so that every sentence can be tested. The rules are in docs/design/plugin-manager.md.
 */
final class PluginWords {

	/** What a click on a button does. */
	enum Action {
		UPDATE, INSTALL, REMOVE, UNDO, TRY_AGAIN, UPDATE_ALL, CANCEL, CHECK_AGAIN, TRY_ALL_AGAIN,
		/** makes a change that failed at the restart no more: that of one plug-in, or all */
		GIVE_UP, GIVE_UP_ALL,
		/** opens a new issue in the browser */
		TELL_US,
		RESTART, PUT_ASIDE,
		/** looks whether the folder can be written now */
		RETRY,
		DOWNLOAD_PAGE, OPEN_FOLDER, REPLACE,
		/** opens the page of a plug-in */
		DETAILS,
		/** removes the newer copy, so that the one that came with UnBBayes is used again */
		GO_BACK,
		TUTORIAL, HOW_TO, ALL_CHANGES, SHOW_FOLDER,
		/** opens the folder with the files of the user that a change kept */
		SHOW_KEPT
	}

	/** One button, with the words that a screen reader says for it. */
	static final class Button {

		final Action action;
		final String text;
		final String spoken;
		/** why it is off now, for its tooltip; null if it can be used */
		final String off;

		Button(Action action, String text, String spoken) {
			this(action, text, spoken, null);
		}

		Button(Action action, String text, String spoken, String off) {
			this.action = action;
			this.text = text;
			this.spoken = spoken;
			this.off = off;
		}
	}

	/** A sentence with a bold beginning, and one button at most. */
	static final class Line {

		final String bold;
		final String text;
		/** a second sentence, about other plug-ins; null if there is none */
		final String note;
		final Button button;

		Line(String bold, String text, String note, Button button) {
			this.bold = bold;
			this.text = text;
			this.note = note;
			this.button = button;
		}
	}

	/** The box on top of the list. */
	static final class Notice {

		enum Kind {
			PROBLEM, NEWS, QUIET,
			/** as a problem, but with its bold words at the beginning of the text */
			REASON
		}

		final Kind kind;
		/** null if the text is all */
		final String title;
		final String text;
		/** the one that helps most; null if there is none */
		final Button button;
		/** stands before the other one; null if there is none */
		final Button second;
		/** on a line of its own below the text, such as the path of a folder; null if there is none */
		final Button link;
		/** comes below the link; null if there is nothing */
		final String after;

		Notice(Kind kind, String title, String text, Button button) {
			this(kind, title, text, button, null, null, null);
		}

		Notice(Kind kind, String title, String text, Button button, Button second, Button link, String after) {
			this.kind = kind;
			this.title = title;
			this.text = text;
			this.button = button;
			this.second = second;
			this.link = link;
			this.after = after;
		}
	}

	/** One question before a change. */
	static final class Question {

		final String title;
		final String text;
		final String yes;

		Question(String title, String text, String yes) {
			this.title = title;
			this.text = text;
			this.yes = yes;
		}
	}

	private final ResourceBundle words;
	private final Locale language;
	private boolean canStartAgain = true;

	/** @param canStartAgain whether UnBBayes can start itself again. If not, the button only quits */
	void setCanStartAgain(boolean canStartAgain) {
		this.canStartAgain = canStartAgain;
	}

	PluginWords(Locale language) {
		this.language = language;
		this.words = ResourceController.newInstance().getBundle(PluginManagerResources.class.getName(), language, PluginWords.class.getClassLoader());
	}

	Locale getLanguage() {
		return language;
	}

	/** @return a text of the bundle; an apostrophe in it is an apostrophe */
	String get(String key, Object... values) {
		String text = words.getString(key);
		return values.length == 0 ? text : new MessageFormat(text.replace("'", "''"), language).format(values);
	}

	String count(String key, int number) {
		return number == 1 ? get(key + "1") : get(key, number);
	}

	/** @return first those that need attention, and then the others as they stand in the list */
	private List<PluginEntry> inOrder(List<PluginEntry> all) {
		return all.stream().sorted(Comparator.<PluginEntry, Boolean>comparing(each -> each.getProblem() == null).thenComparing(new PluginOrder(language)))
				.collect(Collectors.toList());
	}

	private String name(PluginEntry entry) {
		return entry.getName(language);
	}

	/** @return <i>Metaphor, Learning and MEBN</i> */
	String names(List<PluginEntry> all) {
		return join(all.stream().map(this::name).collect(Collectors.toList()));
	}

	private String join(List<String> all) {
		return all.size() < 2 ? String.join("", all) : get("and", String.join(", ", all.subList(0, all.size() - 1)), all.get(all.size() - 1));
	}

	/** @return what the plug-in does */
	String describe(PluginEntry entry) {
		return entry.getPage() != null ? entry.getPage().getSentence(language) : get(entry.getProblem() == null && entry.isByHand() ? "notOurs" : "noDescription");
	}

	/** @return <i>Experimental</i>, <i>Added by hand</i> or an empty text */
	String label(PluginEntry entry, boolean withExperimental) {
		return entry.isByHand() ? entry.getProblem() == null ? "" : get("byHand")
				: withExperimental && entry.getPage() != null && !entry.getPage().isSupported() ? get("experimental") : "";
	}

	/** @return whether the row shows an arrow to a newer version */
	static boolean hasNewVersion(PluginEntry entry) {
		return entry.isInstalled() && entry.getNewVersion() != null && entry.getState() != State.NOTHING && entry.getState() != State.REMOVED
				&& entry.getState() != State.NEEDS_NEWER_UNBBAYES && entry.getState() != State.NO_WAY && entry.getReplacement() == null;
	}

	/** @return what a row says below the name, and its button */
	Line row(PluginEntry entry, PluginShelf shelf) {
		String off = blocked(shelf);
		String does = entry.getProblem() == null ? describe(entry) : problem(entry, shelf);
		if (shelf.getBlocked() == PluginShelf.Blocked.UNFINISHED && unfinished(entry) != null) {
			return new Line(null, unfinished(entry), takenBack(entry), undo(entry, off));
		}
		Line now = stateRow(entry, shelf, off, does);
		StartMemory.Change done = shelf.getLastChange(entry);
		if (done == null || entry.getProblem() != null) {
			return now;
		}
		// the user's files come before the button that the row has anyway, which the plug-in's page has too
		Button files = done.kept() == null ? null : new Button(Action.SHOW_KEPT, get("showFiles"), get("hearShowFiles", name(entry)));
		String kept = done.kept() == null ? null : done.files() == 0 ? get("keptWhole") : count("keptFiles", done.files());
		if (done.isRemoved()) {
			// one that is still here, from another folder, says what it is; one that can be installed again keeps its button
			boolean isGone = !entry.isInstalled() && (entry.getState() == State.NOTHING || entry.getState() == State.CAN_INSTALL);
			return isGone ? new Line(null, changeNote(entry, done), kept, files != null ? files : now.button) : now;
		}
		return entry.getState() == State.NOTHING ? new Line(null, changeNote(entry, done), kept, files) : now;
	}

	/** @return the button that the plug-in has apart from what the last start did, which its page keeps; null if it has none */
	Button stateButton(PluginEntry entry, PluginShelf shelf) {
		return stateRow(entry, shelf, blocked(shelf), "").button;
	}

	/** @return what the row says for the state of the plug-in, apart from what the last start did */
	private Line stateRow(PluginEntry entry, PluginShelf shelf, String off, String does) {
		if (!entry.isInstalled() && entry.isByHand()) {
			return new Line(null, does, null, null); // removed, and not one of ours: there is nothing to install it from
		}
		switch (entry.getState()) {
		case CHECKING:
			return new Line(null, entry.getReplacement() == null ? does : partOf(entry), shelf.isSlow() ? get("comparing") : null, null);
		case CAN_UPDATE:
		case CAN_INSTALL:
			return new Line(null, does, offer(entry.getOffer(), entry), change(entry, null, shelf));
		case NO_WAY:
			return new Line(null, entry.getReplacement() == null ? does : partOf(entry), get("noWay") + (entry.isEveryWayTried() ? "" : " " + get("notAllTried")), null);
		case NEEDS_NEWER_UNBBAYES:
			return new Line(null, does, get("needsNewer", entry.getForNewer(), entry.getNewerUnBBayes()), downloadPage(shelf));
		case CAN_REPLACE:
			PluginEntry next = entry.getReplacement();
			String change = off != null ? off : needsList(shelf);
			return new Line(null, partOf(entry), entry.getOffer() == null ? null : offer(entry.getOffer(), next),
					new Button(Action.REPLACE, get("replace"), get("hearReplace", name(entry), name(next)), change));
		case NOT_CHANGED:
			boolean isReady = entry.getNotChanged() != WaitingChange.Failure.NOT_READY;
			String kind = entry.isNotRemoved() ? "notRemoved" : entry.isInstalled() ? "notUpdated" : "notInstalled";
			return new Line(get(kind), entry.getNotChanged() == WaitingChange.Failure.IN_USE && entry.isInstalled() ? get("stillHave", entry.getVersion()) : reason(entry, shelf),
					null, isReady ? giveUp(Collections.singletonList(entry), Action.GIVE_UP, off)
							: new Button(Action.TRY_AGAIN, get("tryAgain"), get("hearTryAgain", name(entry)), off != null ? off : needsList(shelf)));
		case WAITS:
			return new Line(null, get("waits"), null, null);
		case DOWNLOADING:
			return new Line(null, get("downloading", megabytes(entry.getDone(), entry.getSize()), megabytes(entry.getSize(), entry.getSize())), null, null);
		case UPDATED:
			return new Line(null, entry.getProblem() == null ? get("updated", entry.getVersion()) : get("cardUpdated"), takenBack(entry), undo(entry, off));
		case INSTALLED:
			return new Line(null, get("isInstalled"), takenBack(entry), undo(entry, off));
		case REMOVED:
			return new Line(null, goes(entry, shelf.getFacts(entry)), takenBack(entry), undo(entry, off));
		case FAILED:
			Button again = new Button(Action.TRY_AGAIN, get("tryAgain"), get("hearTryAgain", name(entry)), off != null ? off : needsList(shelf));
			PluginEntry first = entry.getFailedWith();
			if (first != null) {
				return new Line(null, get(entry.isInstalled() ? "notUpdatedBecause" : "notInstalledBecause", name(first), first.getNewVersion()), null, again);
			}
			return entry.isInstalled() ? new Line(get("notUpdated"), get("stillHave", entry.getVersion()), null, again)
					: new Line(get("notInstalled"), "", null, again);
		default:
			if (!entry.isInstalled()) { // without the list
				return new Line(null, does, alsoNeeds(entry), shelf.getConnection() == Connection.CHECKING ? null : change(entry, null, shelf));
			}
			boolean canGo = entry.getProblem() != null && entry.isRemovable();
			return new Line(null, does, null, canGo ? new Button(Action.REMOVE, get("remove"), get("hearRemove", name(entry)), off) : null);
		}
	}

	/** @return what a row says after the start that changed it */
	private String changeNote(PluginEntry entry, StartMemory.Change done) {
		if (done.isRemoved()) {
			return get("wasRemoved");
		}
		if (done.from() != null) {
			return get("wasUpdated", done.from());
		}
		String place = entry.getPage() == null ? null : entry.getPage().getPlace(language);
		return place == null ? get("wasInstalled") : get("wasInstalledThere", place);
	}

	/** @return what happens to one that is removed. If another copy is there after the restart, it says which one, and from which folder */
	private String goes(PluginEntry entry, PluginFacts known) {
		PluginFacts.Place place = known.getNextPlace();
		if (known.getNext() != null) {
			return place == PluginFacts.Place.PROGRAM ? get("afterRestart", known.getNext()) + "."
					: get(place == PluginFacts.Place.SHARED ? "nextShared" : "nextOwn", known.getNext());
		}
		if (known.getStaying() != null && place != PluginFacts.Place.PROGRAM) {
			return get(place == PluginFacts.Place.SHARED ? "staysShared" : "staysOwn", known.getStaying());
		}
		return get(entry.isByHand() ? "goesByHand" : "goes");
	}

	private String partOf(PluginEntry entry) {
		return get("partOf", name(entry), name(entry.getReplacement()));
	}

	/** @return what a row says while the box says that the last start couldn't finish; null if nothing should happen to this one */
	private String unfinished(PluginEntry entry) {
		switch (entry.getState()) {
		case UPDATED:
			return get("updateUnfinished");
		case INSTALLED:
			return get("installationUnfinished");
		case REMOVED:
			return get("removalUnfinished");
		default:
			return null;
		}
	}

	/** @return the button that updates or installs it. A card says to which version */
	Button change(PluginEntry entry, String version, PluginShelf shelf) {
		String off = blocked(shelf) != null ? blocked(shelf) : needsList(shelf);
		return entry.isInstalled()
				? new Button(Action.UPDATE, version == null ? get("update") : get("updateTo", version), get("hearUpdate", name(entry), entry.getNewVersion()), off)
				: new Button(Action.INSTALL, get("install"), get("hearInstall", name(entry)), off);
	}

	/** @return what a card under <i>Need your attention</i> says: the reason, or what happened after a click */
	Line card(PluginEntry entry, PluginShelf shelf) {
		Line row = row(entry, shelf);
		if (entry.getState() == State.CAN_UPDATE) {
			return new Line(row.bold, row.text, row.note, change(entry, entry.getNewVersion(), shelf));
		}
		boolean isMoving = entry.getState() == State.CHECKING || entry.getState() == State.WAITS || entry.getState() == State.DOWNLOADING;
		return row.button != null || isMoving ? row
				: new Line(row.bold, row.text, row.note, new Button(Action.DETAILS, get("details"), get("details") + ": " + name(entry)));
	}

	private Button undo(PluginEntry entry, String off) {
		return new Button(Action.UNDO, get("undo"), get("hearUndo", name(entry)), off);
	}

	/** @return why no plug-in can be changed now; null if they can */
	String blocked(PluginShelf shelf) {
		if (shelf.getBlocked() == null) {
			return null;
		}
		switch (shelf.getBlocked()) {
		case ANOTHER_OPEN:
			return get("anotherOpen");
		case NOT_WRITABLE:
			return get("notWritable", shelf.getFolder());
		case NO_LOCKS:
			return get("noLocks", shelf.getFolder());
		case UNFINISHED:
			return get("unfinished");
		default:
			return get("changesUnreadable");
		}
	}

	/** @return why nothing can be downloaded now; null if it can */
	String needsList(PluginShelf shelf) {
		return shelf.getConnection() == Connection.OFFLINE ? get("needsInternet") : noList(shelf);
	}

	/** @return a link; it is grey without the internet */
	private Button downloadPage(PluginShelf shelf) {
		return new Button(Action.DOWNLOAD_PAGE, get("downloadPage"), get("downloadPage"), shelf.getConnection() == Connection.OFFLINE ? get("needsInternet") : null);
	}

	/** @return the box that says why nothing can be changed, and what helps */
	private Notice blockedBox(PluginShelf shelf) {
		switch (shelf.getBlocked()) {
		case NOT_WRITABLE:
			return withFolder("notWritable", shelf, new Button(Action.RETRY, get("tryAgain"), get("tryAgain")), null);
		case NO_LOCKS:
			return withFolder("noLocks", shelf, null, null);
		case UNFINISHED:
			List<PluginEntry> missing = shelf.getTrouble() == null ? Collections.<PluginEntry>emptyList()
					: shelf.getTrouble().getMissing().stream().map(shelf::find).filter(each -> each != null).distinct().collect(Collectors.toList());
			String may = missing.isEmpty() ? null : get(missing.size() == 1 ? "mayMiss1" : "mayMiss", names(missing));
			Button restart = new Button(Action.RESTART, get(canStartAgain ? "restart" : "quit"), get(canStartAgain ? "restart" : "quit"),
					shelf.isAnotherOpen() ? get("closeOther") : null);
			return shelf.getTrouble() != null && shelf.getTrouble().isAgain() ? withFolder("stillUnfinished", shelf, restart, may)
					: new Notice(Notice.Kind.PROBLEM, null, may == null ? get("unfinished") : get("unfinished") + " " + may, restart);
		case UNREADABLE:
			return new Notice(Notice.Kind.PROBLEM, null, get("changesUnreadable"), new Button(Action.PUT_ASIDE, get("putAside"), get("putAside")));
		default:
			return new Notice(Notice.Kind.PROBLEM, null, blocked(shelf), null);
		}
	}

	/** Puts the path of the folder as a link where the sentence names it. */
	private Notice withFolder(String key, PluginShelf shelf, Button button, String last) {
		String text = words.getString(key);
		int place = text.indexOf("{0}");
		String after = text.substring(place + 3).replaceFirst("^\\. ?", ""); // the line with the path needs no full stop
		String all = last == null ? after : after + " " + last;
		return new Notice(Notice.Kind.PROBLEM, null, text.substring(0, place).trim(), button, null,
				new Button(Action.OPEN_FOLDER, shelf.getFolder().getPath(), get("openFolder")), all.isEmpty() ? null : all);
	}

	/** @return <i>Don't update</i>, <i>Don't install</i> or <i>Don't remove</i> */
	private Button giveUp(List<PluginEntry> entries, Action action, String off) {
		String kind = getKind(entries, "Update", "Install", "Remove", "Change");
		return new Button(action, get("dont" + kind), get("hearDont" + kind, names(entries)), off);
	}

	/** @return what should have happened to all of them; the last one if that differs */
	private static String getKind(List<PluginEntry> entries, String update, String install, String remove, String different) {
		List<String> all = entries.stream().map(each -> each.isNotRemoved() ? remove : each.isInstalled() ? update : install).distinct().collect(Collectors.toList());
		return all.size() == 1 ? all.get(0) : different;
	}

	/** @return why there is no list, although the server answered; null otherwise */
	private String noList(PluginShelf shelf) {
		return shelf.getConnection() == Connection.UNREADABLE ? get("unreadable") : shelf.getConnection() == Connection.TOO_NEW ? get("tooNew") : null;
	}

	String takenBack(PluginEntry entry) {
		return entry.getTakenBackWith().isEmpty() ? null : get("undoAlso", names(entry.getTakenBackWith()));
	}

	/** @return whole megabytes, or one decimal for a small file */
	String megabytes(long bytes, long all) {
		return String.format(language, all < 2_000_000 && all > 0 ? "%.1f" : "%.0f", bytes / 1e6);
	}

	/** @return <i>Calculating also needs a server.</i>, which has no point in the plug-in's texts; null if it needs nothing */
	private String alsoNeeds(PluginEntry entry) {
		String line = entry.getPage() == null ? null : entry.getPage().getAlsoNeeds(language);
		return line == null || line.endsWith(".") ? line : line + ".";
	}

	private String offer(Offer offer, PluginEntry entry) {
		String also = entry.isInstalled() ? null : alsoNeeds(entry);
		String others = offerOnly(offer);
		return also == null ? others : others == null ? also : also + " " + others;
	}

	/** @return what else the click changes or stops; null if nothing, or if nobody knows because the changes that waited can't be read */
	String offerOnly(Offer offer) {
		if (offer == null) {
			return null;
		}
		List<String> all = new ArrayList<String>();
		if (!offer.getStopping().isEmpty()) {
			int others = offer.getStopping().size() - 1;
			String key = offer.isCertain() ? "wouldStop" : "mayStop";
			String first = name(offer.getStopping().get(0));
			all.add(others == 0 ? get(key, offer.getVersion(), first) : get(key + "More", offer.getVersion(), first, others));
		}
		if (!offer.getAlsoUpdated().isEmpty()) {
			all.add(get("alsoUpdates", names(offer.getAlsoUpdated())));
		}
		if (!offer.getAlsoInstalled().isEmpty()) {
			all.add(get("alsoInstalls", names(offer.getAlsoInstalled())));
		}
		return all.isEmpty() ? null : String.join(" ", all);
	}

	/** @return why it isn't in use */
	String problem(PluginEntry entry, PluginShelf shelf) {
		PluginEntry other = entry.getProblemName() == null ? null : shelf.find(entry.getProblemName());
		String needed = other == null ? entry.getProblemName() : name(other);
		String major = shelf.getUnBBayes().substring(0, shelf.getUnBBayes().indexOf('.'));
		switch (entry.getProblem()) {
		case DIDNT_START:
			return get("didntStart");
		case MADE_FOR_OLDER:
			if (entry.getNewVersion() != null) {
				return get("cardOldReady", entry.getProblemVersion(), major);
			}
			// without the list, nobody knows whether there is a newer version, except for one that isn't ours
			boolean isSure = entry.isByHand() || shelf.getConnection() == Connection.READY;
			return get("cardOld", entry.getProblemVersion()) + (isSure && entry.isRemovable() ? " " + get("cardOldStays") : "");
		case NEEDS_NEWER_UNBBAYES:
			return get("cardNeedsUnBBayes", entry.getProblemVersion(), shelf.getUnBBayes());
		case NEEDS_MISSING:
			return get("cardMissing", needed);
		case NEWEST_NEEDS_UNBBAYES:
			return get("newestNeeds", entry.getUnusedVersion(), entry.getProblemVersion(), entry.getVersion());
		case NEWEST_NEEDS_ANOTHER:
			return get("newestNeedsOther", entry.getUnusedVersion(), needed, entry.getVersion());
		default:
			return get("cardUnusable", needed);
		}
	}

	/** @return the one box on top, the first that fits; null if there is nothing to say */
	Notice notice(PluginShelf shelf) {
		if (shelf.getBlocked() != null) {
			return blockedBox(shelf);
		}
		List<PluginEntry> batch = shelf.getBatch();
		if (!batch.isEmpty()) {
			long ready = batch.stream().filter(each -> each.getState() == State.UPDATED || each.getState() == State.INSTALLED).count();
			boolean updates = batch.stream().allMatch(PluginEntry::isInstalled);
			boolean installs = batch.stream().noneMatch(PluginEntry::isInstalled);
			String key = updates ? "updating" : installs ? "installing" : "changing";
			return new Notice(Notice.Kind.NEWS, updates || installs ? count(key, batch.size()) : get(key, batch.size()), count(key + "Text", (int) ready),
					new Button(Action.CANCEL, get("cancel"), get("cancel")));
		}
		List<PluginEntry> failed = inOrder(shelf.getFailed());
		if (!failed.isEmpty()) {
			return failure(failed, shelf);
		}
		List<PluginEntry> notChanged = inOrder(shelf.in(State.NOT_CHANGED));
		if (!notChanged.isEmpty()) {
			return notChanged(notChanged, shelf);
		}
		if (shelf.getMade() > 0) {
			return new Notice(Notice.Kind.NEWS, null, count("wereChanged", shelf.getMade()), null);
		}
		Button again = new Button(Action.CHECK_AGAIN, get("tryAgain"), get("checkAgain"));
		if (shelf.getConnection() == Connection.OFFLINE) {
			return new Notice(Notice.Kind.QUIET, null, get("offline"), again);
		}
		if (noList(shelf) != null) {
			return shelf.getConnection() == Connection.UNREADABLE ? new Notice(Notice.Kind.QUIET, null, noList(shelf), again)
					: new Notice(Notice.Kind.QUIET, null, noList(shelf), null, null, downloadPage(shelf), null);
		}
		List<PluginEntry> updatable = shelf.getUpdatable();
		if (!updatable.isEmpty()) {
			String all = get("updateAll", updatable.size());
			return new Notice(Notice.Kind.NEWS, count("canUpdate", updatable.size()), get("canUpdateText", names(inOrder(updatable))), new Button(Action.UPDATE_ALL, all, all));
		}
		return null;
	}

	private Notice failure(List<PluginEntry> failed, PluginShelf shelf) {
		Button again = new Button(Action.TRY_ALL_AGAIN, get("tryAgain"), get("hearTryAgain", names(failed)), needsList(shelf));
		List<PluginEntry> wrong = inOrder(getWrong(shelf));
		Button tell = wrong.isEmpty() ? null : new Button(Action.TELL_US, get("tellUs"), get("hearTellUs", names(wrong)),
				shelf.getConnection() == Connection.OFFLINE ? get("needsInternet") : null);
		return new Notice(Notice.Kind.PROBLEM, title(failed), whyAll(failed, shelf), again, tell, null, null);
	}

	/** @return the plug-ins whose file wasn't the published one; not those that only need one of them */
	static List<PluginEntry> getWrong(PluginShelf shelf) {
		return shelf.getFailed().stream().filter(each -> isWrong(each) && each.getFailedWith() == null).collect(Collectors.toList());
	}

	private static boolean isWrong(PluginEntry entry) {
		return entry.getFailure() == Kind.WRONG_FILE || entry.getFailure() == Kind.UNSAFE_FILE || entry.getFailure() == Kind.ADDRESS_REFUSED;
	}

	/** @return the box after a start that couldn't make all changes */
	private Notice notChanged(List<PluginEntry> entries, PluginShelf shelf) {
		List<PluginEntry> notReady = entries.stream().filter(each -> each.getNotChanged() == WaitingChange.Failure.NOT_READY).collect(Collectors.toList());
		Button dont = giveUp(entries, Action.GIVE_UP_ALL, null);
		Button again = notReady.isEmpty() ? null : new Button(Action.TRY_ALL_AGAIN, get("tryAgain"), get("hearTryAgain", names(notReady)), needsList(shelf));
		String others = shelf.getMade() == 0 ? "" : " " + count("othersMade", shelf.getMade());
		return new Notice(Notice.Kind.PROBLEM, title(entries), whyAll(entries, shelf) + others, again == null ? dont : again, again == null ? null : dont, null, null);
	}

	private String title(List<PluginEntry> entries) {
		String key = getKind(entries, "notUpdatedTitle", "notInstalledTitle", "notRemovedTitle", "notDoneTitle");
		return entries.size() == 1 ? get(key + "1", name(entries.get(0))) : get(key, entries.size());
	}

	/** @return the whole reason of one; for several, their names and the reason once, if it is the same */
	private String whyAll(List<PluginEntry> entries, PluginShelf shelf) {
		if (entries.size() == 1) {
			return reason(entries.get(0), shelf);
		}
		List<String> reasons = entries.stream().map(each -> isWrong(each) ? get("wrongFiles")
				: each.getNotChanged() == WaitingChange.Failure.IN_USE ? get("whyInUseNew") : reason(each, shelf)).distinct().collect(Collectors.toList());
		return reasons.size() == 1 ? names(entries) + ". " + reasons.get(0) : get("seeRows", names(entries));
	}

	/** @return why an update or an installation failed */
	String reason(PluginEntry entry, PluginShelf shelf) {
		if (entry.getNotChanged() != null) {
			return notChanged(entry, shelf);
		}
		switch (entry.getFailure()) {
		case WRONG_FILE:
		case UNSAFE_FILE:
		case ADDRESS_REFUSED:
			return entry.isInstalled() ? get("whyWrongFile", entry.getVersion()) : get("whyWrongFileNew");
		case NOT_SAVED:
			String why = entry.getNotSaved() == null || entry.getNotSaved() == NotSaved.IN_USE ? "fileInUse"
					: entry.getNotSaved() == NotSaved.DISK_FULL ? "diskFull" : "notAllowed";
			return get("whyNotSaved", shelf.getFolder()) + " " + get(why);
		case NOT_READY:
			return get("whyNotReady");
		case RESTART_FIRST:
			return get("whyRestartFirst");
		default:
			return get("whyStopped");
		}
	}

	/** @return why the last start didn't make a change */
	private String notChanged(PluginEntry entry, PluginShelf shelf) {
		switch (entry.getNotChanged()) {
		case NOT_READY:
			return get("whyNotReady");
		case OTHER_UNBBAYES:
			return get("whyOtherUnBBayes", entry.getComingUnBBayes(), shelf.getUnBBayes());
		case NOT_WRITABLE:
			return get("notWritable", shelf.getFolder());
		case NEEDS_ANOTHER:
			if (entry.getOther() == null) {
				return get("whyAnother");
			}
			String other = name(entry.getOther());
			return entry.getBlame() == Blame.TOGETHER ? get("whyTogether", other)
					: get(entry.getBlame() == Blame.STOPS ? "whyStops" : "whyNeeds", (other + " " + entry.getOtherVersion()).trim());
		default:
			return entry.isInstalled() ? get("whyInUse", entry.getVersion()) : get("whyInUseNew");
		}
	}

	/** @return the same while a page is shown, where no box says that there is no internet */
	String footOfPage(PluginShelf shelf) {
		return shelf.getConnection() == Connection.OFFLINE ? get("notChecked") : foot(shelf);
	}

	/** @return what the foot says when nothing waits for the restart */
	String foot(PluginShelf shelf) {
		if (shelf.getConnection() == Connection.CHECKING) {
			return get("checking");
		}
		if (shelf.getConnection() != Connection.READY) {
			return "";
		}
		if (shelf.getBlocked() != null || !shelf.getUpdatable().isEmpty() || !shelf.getFailed().isEmpty() || !shelf.getBatch().isEmpty() || !shelf.in(State.NOT_CHANGED).isEmpty()
				|| !shelf.in(State.CAN_REPLACE).isEmpty()) {
			return get("checked");
		}
		if (shelf.in(State.CHECKING).stream().anyMatch(PluginEntry::isInstalled)) {
			return get("checking");
		}
		int left = (int) shelf.getEntries().stream().filter(PluginEntry::isInstalled).filter(each -> each.getState() == State.CAN_UPDATE
				|| each.getState() == State.NO_WAY || each.getState() == State.NEEDS_NEWER_UNBBAYES).count();
		return left == 0 ? get("upToDate") : count("newerLeft", left);
	}

	/** @return what waits for the restart, such as <i>Restart to use the changes: 3 updated, 1 new.</i>; null if nothing does */
	String waiting(PluginShelf shelf) {
		List<String> all = new ArrayList<String>();
		count(all, "countUpdated", shelf.in(State.UPDATED).size());
		count(all, "countNew", shelf.in(State.INSTALLED).size());
		count(all, "countRemoved", shelf.in(State.REMOVED).size() + shelf.getLeaving());
		return all.isEmpty() ? null : get("restartFor", String.join(", ", all));
	}

	private void count(List<String> all, String key, int number) {
		if (number > 0) {
			all.add(count(key, number));
		}
	}

	/** @return what to ask before an update or an installation; null if nothing stops */
	Question ask(PluginEntry entry) {
		List<PluginEntry> stopping = entry.getOffer() == null ? Collections.<PluginEntry>emptyList() : entry.getOffer().getStopping();
		if (stopping.isEmpty()) {
			return null;
		}
		PluginEntry changed = entry.getReplacement() == null ? entry : entry.getReplacement();
		String own = name(changed);
		String kind = changed.isInstalled() ? "ask" : "askInstall";
		String yes = get(changed.isInstalled() ? "updateOne" : "installOne", own);
		String all = join(stopping.stream().map(each -> name(each) + " " + each.getNextVersion()).collect(Collectors.toList()));
		if (!entry.getOffer().isCertain()) {
			return new Question(get(kind + "MayStop", own), get(stopping.size() == 1 ? "mayStopText" : "mayStopTextMore", names(stopping)), yes);
		}
		return stopping.size() == 1
				? new Question(get(kind + "Stop", own, name(stopping.get(0))), get("stopsText", all, own, entry.getOffer().getVersion()), yes)
				: new Question(get(kind + "StopMore", own, stopping.size()), get("stopsTextMore", all, own, entry.getOffer().getVersion()), yes);
	}

	/** @return what to ask before a removal; null if it goes alone */
	Question ask(PluginShelf.Removal removal) {
		List<PluginEntry> others = removal.getRemoved().subList(1, removal.getRemoved().size());
		if (others.isEmpty() && removal.getStopping().isEmpty()) {
			return null;
		}
		String own = name(removal.getRemoved().get(0));
		List<String> text = new ArrayList<String>();
		if (others.size() == 1) {
			text.add(get("needsTwo", name(others.get(0)), own));
		} else if (!others.isEmpty()) {
			text.add(get("needMore", names(others)));
		}
		removal.getStopping().forEach(each -> text.add(get("staysButStops", name(each))));
		return others.isEmpty() ? new Question(get("askRemove", own), String.join(" ", text), get("remove"))
				: others.size() == 1 ? new Question(get("askRemoveTwo", name(others.get(0))), String.join(" ", text), get("removeBoth"))
				: new Question(get("askRemoveMore", own, others.size()), String.join(" ", text), get("removeAll", others.size() + 1));
	}
}
