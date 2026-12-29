package unbbayes.util.extension.install;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * One plug-in in the plug-in manager: what is known about it, what happens to it, and what can be done. One ZIP is one entry, also when it
 * holds several plug-ins. {@link PluginShelf} makes them and changes them, always on the interface thread.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginEntry {

	/** What happens to it, or could. */
	public enum State {
		/** There is nothing to do. */
		NOTHING,
		/** There is a newer version. Which other plug-ins it changes is being looked for. */
		CHECKING,
		/** It can be updated, see {@link #getOffer()}. */
		CAN_UPDATE,
		/** It isn't installed and can be, see {@link #getOffer()}. */
		CAN_INSTALL,
		/** There is a newer version, or one at all, but no versions of the others that work with it were found. */
		NO_WAY,
		/** The only newer version is for a newer UnBBayes: {@link #getForNewer()}. */
		NEEDS_NEWER_UNBBAYES,
		/** Its download comes after another one. */
		WAITS,
		/** See {@link #getDone()} and {@link #getSize()}. */
		DOWNLOADING,
		/** The new version is used after the restart. */
		UPDATED,
		/** It is there after the restart. */
		INSTALLED,
		/** It goes away at the restart. */
		REMOVED,
		/** An update or an installation failed, see {@link #getFailure()}. */
		FAILED,
		/** The last start couldn't make its change, see {@link #getNotChanged()}. The next one tries again. */
		NOT_CHANGED,
		/** It became part of another plug-in: {@link #getReplacement()}. */
		CAN_REPLACE
	}

	/** Why an installed one isn't in use. */
	public enum Problem {
		/** It was made for an older major version of UnBBayes. */
		MADE_FOR_OLDER,
		/** It has what it needs, and the loader still couldn't start it: a ZIP unzipped in part, or a class that is missing. */
		DIDNT_START,
		/** It needs a newer UnBBayes: {@link #getProblemVersion()}. */
		NEEDS_NEWER_UNBBAYES,
		/** {@link #getProblemName()} isn't there. */
		NEEDS_MISSING,
		/** {@link #getProblemName()} is there, but in no version that it can use, or isn't in use itself. */
		NEEDS_UNUSABLE,
		/** An older copy is in use, because the newest one, {@link #getUnusedVersion()}, needs another UnBBayes: {@link #getProblemVersion()}. */
		NEWEST_NEEDS_UNBBAYES,
		/** An older copy is in use, because the newest one, {@link #getUnusedVersion()}, needs {@link #getProblemName()}. */
		NEWEST_NEEDS_ANOTHER
	}

	/** What {@link #getOther()} has to do with a change that wasn't made. */
	public enum Blame {
		/** Its version that waits would stop this one. */
		STOPS,
		/** This one needs it, and it wasn't changed or isn't there. */
		NEEDED,
		/** Only both together work, and it wasn't changed. */
		TOGETHER
	}

	/** Why a file couldn't be saved. */
	public enum NotSaved {
		DISK_FULL, NOT_ALLOWED,
		/** Neither of the two. What is left is mostly a file in use. */
		IN_USE
	}

	/** What a click on <i>Update</i> or <i>Install</i> would do. */
	public static final class Offer {

		final PluginRelease release;
		final List<PluginEntry> alsoUpdated = new ArrayList<PluginEntry>();
		final List<PluginEntry> alsoInstalled = new ArrayList<PluginEntry>();
		final List<PluginEntry> stopping = new ArrayList<PluginEntry>();
		final boolean certain;

		Offer(PluginRelease release, boolean certain) {
			this.release = release;
			this.certain = certain;
		}

		public String getVersion() {
			return release.getVersion();
		}

		/** @return <i>Also updates Learning.</i> */
		public List<PluginEntry> getAlsoUpdated() {
			return Collections.unmodifiableList(alsoUpdated);
		}

		/** @return <i>Also installs Learning.</i> */
		public List<PluginEntry> getAlsoInstalled() {
			return Collections.unmodifiableList(alsoInstalled);
		}

		/** @return the installed ones that would stop. If it isn't empty, ask before */
		public List<PluginEntry> getStopping() {
			return Collections.unmodifiableList(stopping);
		}

		/** @return false if there may be a way without stopping them: say <i>may stop</i>, not <i>would stop</i> */
		public boolean isCertain() {
			return certain;
		}
	}

	private final String name;
	PluginPage page;
	/** the copies of it that are there; empty if it isn't installed */
	final List<PluginCopy> copies = new ArrayList<PluginCopy>();
	PluginCopy used;
	Problem problem;
	String problemName;
	String problemVersion;

	State state = State.NOTHING;
	PluginRelease newest;
	PluginRelease forNewer;
	/** what waits for the restart, or for its download; null if nothing comes. It can be older than the newest, which may not fit the others */
	PluginRelease coming;
	/** what {@link #failure} is about */
	PluginRelease failed;
	Offer offer;
	long done;
	PluginInstallException.Kind failure;
	/** what failed first, if it failed only because it needs that one */
	PluginEntry failedWith;
	/** for {@link PluginInstallException.Kind#NOT_SAVED} */
	NotSaved notSaved;
	/** for {@link State#NOT_CHANGED} */
	WaitingChange.Failure notChanged;
	/** the plug-in that is to blame for {@link WaitingChange.Failure#NEEDS_ANOTHER}; null if nobody knows */
	PluginEntry other;
	Blame blame;
	String otherVersion;
	/** the newest copy, if an older one is in use */
	PluginCopy unused;
	PluginEntry replacement;
	final List<PluginEntry> takenBackWith = new ArrayList<PluginEntry>();
	PluginCopy removable;
	/** how many copies go away at the restart that aren't used */
	int leaving;
	/** for {@link State#NO_WAY} */
	boolean everyWayTried = true;

	PluginEntry(String name) {
		this.name = name;
	}

	/** @return the name of its ZIP, or the id of one that was added by hand. It names the entry in {@link PluginShelf} */
	public String getId() {
		return name;
	}

	/** @return the ids of the plug-ins that its copies have, one ZIP can bring several */
	public Set<String> getPluginIds() {
		return copies.stream().flatMap(each -> each.getContains().keySet().stream()).collect(Collectors.toSet());
	}

	/** @return its name in the lists; for one without texts, its id */
	public String getName(Locale language) {
		return page == null ? name : page.getName(language);
	}

	/** @return its texts; null if it isn't one of ours, or has none yet */
	public PluginPage getPage() {
		return page;
	}

	/** @return whether it stands in <i>Installed</i>. That doesn't change while the window is open */
	public boolean isInstalled() {
		return !copies.isEmpty();
	}

	/** @return whether it was added by hand and isn't one of ours */
	public boolean isByHand() {
		return page == null && newest == null && forNewer == null;
	}

	/** @return the copy that is in use, or the newest one that isn't; null if there is none */
	PluginCopy getCopy() {
		if (used != null) {
			return used;
		}
		boolean hasMain = copies.stream().anyMatch(copy -> copy.getContains().containsKey(name)); // not one of the others in its ZIP
		return copies.stream().filter(copy -> !hasMain || copy.getContains().containsKey(name)).max((a, b) -> PluginShelf.version(a.getVersion()).compareTo(PluginShelf.version(b.getVersion()))).orElse(null);
	}

	/** @return the version that is in use, or that would be if it could; null if it isn't installed */
	public String getVersion() {
		PluginCopy copy = getCopy();
		return copy == null ? null : copy.getVersion();
	}

	/** @return the release that it gets, or didn't get, or can get; null if there is none */
	PluginRelease getRelease() {
		return coming != null ? coming : failure != null && failed != null ? failed : newest;
	}

	/** @return the version that it gets, or didn't get, or can get; null if there is none */
	public String getNewVersion() {
		return getRelease() == null ? null : getRelease().getVersion();
	}

	/** @return the version that is there after the restart; null if there is none */
	public String getNextVersion() {
		return coming == null ? getVersion() : coming.getVersion();
	}

	public State getState() {
		return state;
	}

	/** @return why it isn't in use; null if it is, or isn't installed */
	public Problem getProblem() {
		return problem;
	}

	/** @return the id of the plug-in in {@link #getProblem()} */
	public String getProblemName() {
		return problemName;
	}

	/** @return the version of UnBBayes in {@link #getProblem()}: the major version that it was made for, or the one that it needs */
	public String getProblemVersion() {
		return problemVersion;
	}

	/** @return null if nothing is offered */
	public Offer getOffer() {
		return offer;
	}

	/** @return the version that needs a newer UnBBayes; null if there is none */
	public String getForNewer() {
		return forNewer == null ? null : forNewer.getVersion();
	}

	/** @return the UnBBayes that {@link #getForNewer()} needs */
	public String getNewerUnBBayes() {
		return PluginShelf.text(forNewer.getUnBBayes().getFrom());
	}

	/** @return bytes of the download so far */
	public long getDone() {
		return done;
	}

	/** @return bytes of the whole download */
	public long getSize() {
		return getRelease() == null ? 0 : getRelease().getSize();
	}

	/** @return why it failed; null if it didn't */
	public PluginInstallException.Kind getFailure() {
		return failure;
	}

	/** @return the plug-in that failed, if this one only needs it; null if it failed itself */
	public PluginEntry getFailedWith() {
		return failedWith;
	}

	/** @return why it couldn't be saved, for {@link PluginInstallException.Kind#NOT_SAVED} */
	public NotSaved getNotSaved() {
		return notSaved;
	}

	/** @return why the last start didn't make its change; null if it did, or if there was none */
	public WaitingChange.Failure getNotChanged() {
		return notChanged;
	}

	/** @return whether the change that wasn't made is a removal */
	public boolean isNotRemoved() {
		return state == State.NOT_CHANGED && coming == null;
	}

	/** @return the plug-in to blame for {@link WaitingChange.Failure#NEEDS_ANOTHER}; null if nobody knows */
	public PluginEntry getOther() {
		return other;
	}

	/** @return what {@link #getOther()} has to do with it; null if there is none */
	public Blame getBlame() {
		return blame;
	}

	/** @return the version of {@link #getOther()} that stops this one or that it needs; null for {@link Blame#TOGETHER} */
	public String getOtherVersion() {
		return otherVersion;
	}

	/** @return the UnBBayes that the version needs which waits; null if there is none */
	public String getComingUnBBayes() {
		return coming == null || coming.getUnBBayes().getFrom() == null ? null : PluginShelf.text(coming.getUnBBayes().getFrom());
	}

	/** @return the version of the newest copy, if an older one is in use; null if not */
	public String getUnusedVersion() {
		return unused == null ? null : unused.getVersion();
	}

	/** @return the plug-in that it became part of, if that can be installed; null otherwise */
	public PluginEntry getReplacement() {
		return replacement;
	}

	/** @return the others that <i>Undo</i> takes back too */
	public List<PluginEntry> getTakenBackWith() {
		return Collections.unmodifiableList(takenBackWith);
	}

	/** @return for {@link State#NO_WAY}: false if the search ended before it had tried every way, so there may be one */
	public boolean isEveryWayTried() {
		return everyWayTried;
	}

	/**
	 * @return whether it can be removed: it is in the user's folder, and nothing waits for it. While {@link PluginShelf#getBlocked()} says
	 *         something, that has to end first
	 */
	public boolean isRemovable() {
		return removable != null;
	}

	@Override
	public String toString() {
		return name + " " + getVersion() + " " + state;
	}
}
