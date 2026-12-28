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
import unbbayes.util.extension.install.PluginEntry.Offer;
import unbbayes.util.extension.install.PluginEntry.State;
import unbbayes.util.extension.install.PluginInstallException.Kind;
import unbbayes.util.extension.install.PluginShelf;
import unbbayes.util.extension.install.PluginShelf.Connection;

/**
 * What the plug-in manager says: the sentence and the button of each row, the box on top, the foot and the questions. It has no
 * components, so that every sentence can be tested. The rules are in docs/design/plugin-manager.md.
 */
final class PluginWords {

	/** What a click on a button does. */
	enum Action {
		UPDATE, INSTALL, REMOVE, UNDO, TRY_AGAIN, UPDATE_ALL, CANCEL, CHECK_AGAIN, TRY_ALL_AGAIN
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
			PROBLEM, NEWS, QUIET
		}

		final Kind kind;
		/** null if the text is all */
		final String title;
		final String text;
		final Button button;

		Notice(Kind kind, String title, String text, Button button) {
			this.kind = kind;
			this.title = title;
			this.text = text;
			this.button = button;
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

	private String count(String key, int number) {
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
				&& entry.getState() != State.NEEDS_NEWER_UNBBAYES && entry.getState() != State.NO_WAY;
	}

	/** @return what a row says below the name, and its button */
	Line row(PluginEntry entry, PluginShelf shelf) {
		String off = blocked(shelf);
		String does = entry.getProblem() == null ? describe(entry) : problem(entry, shelf);
		switch (entry.getState()) {
		case CHECKING:
			return new Line(null, does, shelf.isSlow() ? get("comparing") : null, null);
		case CAN_UPDATE:
		case CAN_INSTALL:
			return new Line(null, does, offer(entry.getOffer(), entry), change(entry, null, shelf));
		case NO_WAY:
			return new Line(null, does, get("noWay") + (entry.isEveryWayTried() ? "" : " " + get("notAllTried")), null);
		case NEEDS_NEWER_UNBBAYES:
			return new Line(null, does, get("needsNewer", entry.getForNewer(), entry.getNewerUnBBayes()), null);
		case WAITS:
			return new Line(null, get("waits"), null, null);
		case DOWNLOADING:
			return new Line(null, get("downloading", megabytes(entry.getDone(), entry.getSize()), megabytes(entry.getSize(), entry.getSize())), null, null);
		case UPDATED:
			return new Line(null, entry.getProblem() == null ? get("updated", entry.getVersion()) : get("cardUpdated"), takenBack(entry), undo(entry, off));
		case INSTALLED:
			return new Line(null, get("isInstalled"), takenBack(entry), undo(entry, off));
		case REMOVED:
			return new Line(null, get(entry.isByHand() ? "goesByHand" : "goes"), takenBack(entry), undo(entry, off));
		case FAILED:
			Button again = new Button(Action.TRY_AGAIN, get("tryAgain"), get("hearTryAgain", name(entry)), off);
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

	/** @return the button that updates or installs it. A card says to which version */
	private Button change(PluginEntry entry, String version, PluginShelf shelf) {
		String off = blocked(shelf) != null ? blocked(shelf) : shelf.getConnection() == Connection.OFFLINE ? get("needsInternet") : noList(shelf);
		return entry.isInstalled()
				? new Button(Action.UPDATE, version == null ? get("update") : get("updateTo", version), get("hearUpdate", name(entry), entry.getNewVersion()), off)
				: new Button(Action.INSTALL, get("install"), get("hearInstall", name(entry)), off);
	}

	/** @return what a card under <i>Need your attention</i> says: the reason, or what happened after a click */
	Line card(PluginEntry entry, PluginShelf shelf) {
		Line row = row(entry, shelf);
		return entry.getState() == State.CAN_UPDATE ? new Line(row.bold, row.text, row.note, change(entry, entry.getNewVersion(), shelf)) : row;
	}

	private Button undo(PluginEntry entry, String off) {
		return new Button(Action.UNDO, get("undo"), get("hearUndo", name(entry)), off);
	}

	/** @return why no plug-in can be changed now; null if they can */
	private String blocked(PluginShelf shelf) {
		return shelf.getBlocked() == null ? null : shelf.getBlocked() == PluginShelf.Blocked.ANOTHER_OPEN ? get("anotherOpen")
				: shelf.getBlocked() == PluginShelf.Blocked.NOT_WRITABLE ? get("notWritable", shelf.getFolder()) : get("changesUnreadable");
	}

	/** @return why there is no list, although the server answered; null otherwise */
	private String noList(PluginShelf shelf) {
		return shelf.getConnection() == Connection.UNREADABLE ? get("unreadable") : shelf.getConnection() == Connection.TOO_NEW ? get("tooNew") : null;
	}

	private String takenBack(PluginEntry entry) {
		return entry.getTakenBackWith().isEmpty() ? null : get("undoAlso", names(entry.getTakenBackWith()));
	}

	/** @return whole megabytes, or one decimal for a small file */
	private String megabytes(long bytes, long all) {
		return String.format(language, all < 2_000_000 && all > 0 ? "%.1f" : "%.0f", bytes / 1e6);
	}

	/** @return <i>Calculating also needs a server.</i>, which has no point in the plug-in's texts; null if it needs nothing */
	private String alsoNeeds(PluginEntry entry) {
		String line = entry.getPage() == null ? null : entry.getPage().getAlsoNeeds(language);
		return line == null || line.endsWith(".") ? line : line + ".";
	}

	private String offer(Offer offer, PluginEntry entry) {
		List<String> all = new ArrayList<String>();
		if (!entry.isInstalled() && alsoNeeds(entry) != null) {
			all.add(alsoNeeds(entry));
		}
		if (offer == null) { // the changes that waited can't be read, so nobody knows
			return all.isEmpty() ? null : all.get(0);
		}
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
	private String problem(PluginEntry entry, PluginShelf shelf) {
		PluginEntry other = entry.getProblemName() == null ? null : shelf.find(entry.getProblemName());
		String needed = other == null ? entry.getProblemName() : name(other);
		String major = shelf.getUnBBayes().substring(0, shelf.getUnBBayes().indexOf('.'));
		switch (entry.getProblem()) {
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
		default:
			return get("cardUnusable", needed);
		}
	}

	/** @return the one box on top, the first that fits; null if there is nothing to say */
	Notice notice(PluginShelf shelf) {
		if (shelf.getBlocked() != null) {
			return new Notice(Notice.Kind.PROBLEM, null, blocked(shelf), null);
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
		Button again = new Button(Action.CHECK_AGAIN, get("tryAgain"), get("checkAgain"));
		if (shelf.getConnection() == Connection.OFFLINE) {
			return new Notice(Notice.Kind.QUIET, null, get("offline"), again);
		}
		if (noList(shelf) != null) {
			return new Notice(Notice.Kind.QUIET, null, noList(shelf), shelf.getConnection() == Connection.UNREADABLE ? again : null);
		}
		List<PluginEntry> updatable = shelf.getUpdatable();
		if (!updatable.isEmpty()) {
			String all = get("updateAll", updatable.size());
			return new Notice(Notice.Kind.NEWS, count("canUpdate", updatable.size()), get("canUpdateText", names(inOrder(updatable))), new Button(Action.UPDATE_ALL, all, all));
		}
		return null;
	}

	private Notice failure(List<PluginEntry> failed, PluginShelf shelf) {
		Button again = new Button(Action.TRY_ALL_AGAIN, get("tryAgain"), get("hearTryAgain", names(failed)));
		boolean updates = failed.stream().allMatch(PluginEntry::isInstalled);
		boolean installs = failed.stream().noneMatch(PluginEntry::isInstalled);
		if (failed.size() == 1) {
			return new Notice(Notice.Kind.PROBLEM, get(updates ? "notUpdatedTitle1" : "notInstalledTitle1", name(failed.get(0))), reason(failed.get(0), shelf), again);
		}
		String title = updates ? get("notUpdatedTitle", failed.size()) : installs ? get("notInstalledTitle", failed.size()) : get("notDoneTitle", failed.size());
		boolean isSame = failed.stream().map(PluginEntry::getFailure).distinct().count() == 1 && failed.get(0).getFailure() != Kind.WRONG_FILE;
		return new Notice(Notice.Kind.PROBLEM, title, isSame ? names(failed) + ". " + reason(failed.get(0), shelf) : get("seeRows", names(failed)), again);
	}

	/** @return why an update or an installation failed */
	String reason(PluginEntry entry, PluginShelf shelf) {
		switch (entry.getFailure()) {
		case WRONG_FILE:
		case UNSAFE_FILE:
		case ADDRESS_REFUSED:
			return entry.isInstalled() ? get("whyWrongFile", entry.getVersion()) : get("whyWrongFileNew");
		case NOT_SAVED:
			return get("whyNotSaved", shelf.getFolder());
		case RESTART_FIRST:
			return get("whyRestartFirst");
		default:
			return get("whyStopped");
		}
	}

	/** @return what the foot says when nothing waits for the restart */
	String foot(PluginShelf shelf) {
		if (shelf.getConnection() == Connection.CHECKING) {
			return get("checking");
		}
		if (shelf.getConnection() != Connection.READY) {
			return "";
		}
		if (!shelf.getUpdatable().isEmpty() || !shelf.getFailed().isEmpty() || !shelf.getBatch().isEmpty()) {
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
		count(all, "countRemoved", shelf.in(State.REMOVED).size());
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
		String own = name(entry);
		String kind = entry.isInstalled() ? "ask" : "askInstall";
		String yes = get(entry.isInstalled() ? "updateOne" : "installOne", own);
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
