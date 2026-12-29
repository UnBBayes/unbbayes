package unbbayes.util.extension.install;

import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.java.plugin.registry.Version;

import unbbayes.util.extension.install.PluginEntry.State;

/**
 * What the page of a plug-in says about it besides its texts (#4071): what came with UnBBayes, what it needs, what needs it, and the copies
 * of it that aren't used. It is as things are when it is made, so make it again after each change of the {@link PluginShelf}.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginFacts {

	/** A copy that isn't used, because another one is. */
	public static final class Leftover {

		/** Why it isn't used. */
		public enum Kind {
			/** It was made for an older major version of UnBBayes, {@link Leftover#getUnBBayes()}. */
			FOR_OLDER,
			/** It is older than the one that is used. */
			OLDER,
			/** It is the same version. */
			TWICE
		}

		final PluginCopy copy;
		private final Kind kind;
		private final boolean removable;
		private final boolean leaving;

		private Leftover(PluginCopy copy, Kind kind, boolean removable, boolean leaving) {
			this.copy = copy;
			this.kind = kind;
			this.removable = removable;
			this.leaving = leaving;
		}

		public Kind getKind() {
			return kind;
		}

		public String getVersion() {
			return copy.getVersion();
		}

		/** @return the major version of UnBBayes that it was made for */
		public String getUnBBayes() {
			return String.valueOf(copy.getUnBBayes().getFrom().getMajor());
		}

		/** @return whether {@link PluginShelf#remove(Leftover)} can take it away, and nothing else goes with it */
		public boolean isRemovable() {
			return removable;
		}

		/** @return its folder, for one that the user has to remove by hand, because another UnBBayes uses that place too */
		public File getFolder() {
			return copy.getFiles().get(0);
		}

		/** @return whether it goes away at the restart */
		public boolean isLeaving() {
			return leaving;
		}
	}

	private final PluginShelf shelf;
	private final PluginEntry entry;
	private final PluginCopy copy;
	/** the one that came with UnBBayes; null if none did */
	private final PluginCopy own;
	private final List<PluginEntry> needs = new ArrayList<PluginEntry>();
	private final List<PluginEntry> neededBy = new ArrayList<PluginEntry>();
	private final List<PluginEntry> neededByOthers = new ArrayList<PluginEntry>();
	private final List<Leftover> leftovers = new ArrayList<Leftover>();
	private final Set<PluginEntry> keeping = new LinkedHashSet<PluginEntry>();
	/** the version that <i>New in</i> is about; null if the list doesn't have it */
	private final PluginRelease release;

	PluginFacts(PluginShelf shelf, PluginEntry entry) {
		this.shelf = shelf;
		this.entry = entry;
		this.copy = entry.getCopy();
		this.own = entry.getPage() == null ? null : entry.copies.stream().filter(PluginCopy::isInProgram).max((a, b) -> compare(a, b)).orElse(null);
		this.release = findRelease();
		findNeeds();
		findLeftovers();
		if (getBackTo() != null && entry.removable == copy && shelf.getWaiting() != null) {
			WaitingChanges.Removal removal = shelf.getWaiting().getRemovedWith(copy);
			removal.getRemoved().forEach(each -> keeping.add(shelf.getEntryOf(each)));
			removal.getStopping().forEach(each -> keeping.add(shelf.getEntryOf(each)));
			keeping.remove(entry);
			keeping.remove(null);
		}
	}

	private static int compare(PluginCopy a, PluginCopy b) {
		return Version.parse(a.getVersion()).compareTo(Version.parse(b.getVersion()));
	}

	/** @return the version that a click brings, or else the one that is there */
	private PluginRelease findRelease() {
		boolean isOffered = !entry.isInstalled() || entry.getState() != State.NOTHING && entry.getState() != State.REMOVED
				&& entry.getState() != State.NEEDS_NEWER_UNBBAYES && entry.getState() != State.NO_WAY && entry.getReplacement() == null;
		if (isOffered && entry.getRelease() != null) {
			return entry.getRelease();
		}
		return shelf.getList() == null || !entry.isInstalled() ? null : shelf.getList().getReleases(entry.getId()).stream()
				.filter(each -> copy.isInstalled() ? each.getVersion().equals(copy.getVersion()) // a folder has the version of its plug-in
						: copy.getContains().entrySet().stream().anyMatch(one -> one.getValue().equals(each.getContains().get(one.getKey()))))
				.findFirst().orElse(null);
	}

	/** What comes in the same ZIP isn't named, and neither are the parts of UnBBayes itself. */
	private void findNeeds() {
		Collection<String> inside = copy != null ? copy.getContains().keySet() : release != null ? release.getContains().keySet() : Collections.<String>emptySet();
		Collection<String> needed = copy != null ? copy.getNeeds().keySet() : release != null ? release.getNeeds().keySet() : Collections.<String>emptySet();
		for (String id : needed) {
			if (!inside.contains(id) && !shelf.isPart(id)) {
				PluginEntry other = shelf.find(id);
				add(needs, other == null ? new PluginEntry(id) : other);
			}
		}
		for (PluginEntry other : shelf.getEntries()) {
			PluginCopy there = other.getCopy();
			if (other != entry && there != null && isNeeded(inside, there.getNeeds().keySet(), there.getContains())) {
				neededBy.add(other);
			} else if (other != entry && there == null && other.newest != null
					&& isNeeded(inside, other.newest.getNeeds().keySet(), other.newest.getContains())) {
				neededByOthers.add(other);
			}
		}
	}

	private void add(List<PluginEntry> to, PluginEntry other) {
		if (other != entry && !to.contains(other)) {
			to.add(other);
		}
	}

	private static boolean isNeeded(Collection<String> inside, Collection<String> needed, Map<String, Version> own) {
		return needed.stream().anyMatch(id -> inside.contains(id) && !own.containsKey(id));
	}

	/** Looks for copies of the same plug-in. The one that came with UnBBayes isn't one, because it is the way back. */
	private void findLeftovers() {
		PluginCopy main = entry.problem == null ? copy : PluginShelf.getRemovable(entry);
		for (PluginCopy each : entry.copies) {
			if (each == copy || each == main || each == entry.unused || each.isInProgram()
					|| Collections.disjoint(each.getContains().keySet(), copy.getContains().keySet())) {
				continue;
			}
			Version from = each.getUnBBayes().getFrom();
			boolean isForOlder = from != null && from.getMajor() < shelf.getCore().getMajor();
			boolean isSame = each.getContains().entrySet().stream().allMatch(one -> one.getValue().equals(copy.getContains().get(one.getKey())));
			WaitingChanges waiting = shelf.getWaiting();
			boolean isLeaving = waiting != null && waiting.get(each.getKey()) != null;
			boolean canGo = waiting != null && each.isChangeable() && !isLeaving && isAlone(waiting.getRemovedWith(each));
			leftovers.add(new Leftover(each, isForOlder ? Leftover.Kind.FOR_OLDER : isSame ? Leftover.Kind.TWICE : Leftover.Kind.OLDER, canGo, isLeaving));
		}
	}

	private static boolean isAlone(WaitingChanges.Removal removal) {
		return removal.getRemoved().size() == 1 && removal.getTakenBack().isEmpty() && removal.getStopping().isEmpty();
	}

	/** @return whether it comes with UnBBayes, also if a newer one is in use */
	public boolean isWithUnBBayes() {
		return own != null;
	}

	/** @return the version that came with UnBBayes, if another one is in use; null if not */
	public String getCameWith() {
		return own == null || own == copy ? null : own.getVersion();
	}

	/** @return the version that came with UnBBayes and that is used when the newer copy is removed; null if there is none */
	public String getBackTo() {
		return own != null && copy == entry.used && copy != null && copy.isChangeable() && own.getUnBBayes().allows(shelf.getCore()) && compare(own, copy) < 0
				? own.getVersion() : null;
	}

	/** @return the plug-ins that need the newer copy, so that it can't go; empty if none does */
	public List<PluginEntry> getKeeping() {
		return new ArrayList<PluginEntry>(keeping);
	}

	/** @return whether <i>Remove</i> takes away the copy that the page shows */
	public boolean isRemovable() {
		return entry.removable != null && (entry.problem != null || entry.removable == copy);
	}

	/** @return the plug-ins that it needs; one that nobody knows has only its id */
	public List<PluginEntry> getNeeds() {
		return needs;
	}

	/** @return whether what it needs is known. Without the list it isn't, for one that isn't installed */
	public boolean isKnown() {
		return copy != null || release != null;
	}

	/** @return the installed ones that need it */
	public List<PluginEntry> getNeededBy() {
		return neededBy;
	}

	/** @return those that need it and aren't installed; empty without the list */
	public List<PluginEntry> getNeededByOthers() {
		return neededByOthers;
	}

	public List<Leftover> getLeftovers() {
		return leftovers;
	}

	/** @return its folder; null if it isn't installed */
	public File getFolder() {
		return copy == null ? null : copy.getFiles().get(0);
	}

	/** @return whether it is in the folder of UnBBayes itself, where nothing can be removed */
	public boolean isInProgram() {
		return copy != null && copy.isInProgram();
	}

	/** @return whether it is in the folder that UnBBayes 4 uses too, where nothing is removed from here */
	public boolean isShared() {
		return copy != null && copy.isShared();
	}

	/** @return who made it; null if it doesn't say so */
	public String getAuthor() {
		return copy == null ? null : copy.getAuthor();
	}

	/** @return the version that {@link #getWhatsNew} is about; null if nobody knows one */
	public String getNewIn() {
		return release != null ? release.getVersion() : entry.getVersion();
	}

	/** @return what is new in {@link #getNewIn()}; empty if nothing is written about it */
	public List<String> getWhatsNew(Locale language) {
		List<String> published = release == null ? Collections.<String>emptyList() : release.getWhatsNew(language);
		PluginPage inside = shelf.getPageInside(entry.getId());
		return !published.isEmpty() || inside == null ? published : inside.getWhatsNew(getNewIn(), language);
	}

	/** @return the page of its release, for the browser; null if it isn't in the list */
	public URI getAllChanges() {
		return release == null ? null : shelf.getPageOf(release);
	}
}
