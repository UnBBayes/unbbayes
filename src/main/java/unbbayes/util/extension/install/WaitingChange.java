package unbbayes.util.extension.install;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * One plug-in that is installed, updated or removed at the next start.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class WaitingChange {

	/** Why a change wasn't made at the start. It goes on waiting. */
	public enum Failure {
		/** A file is in use or can't be written. */
		IN_USE,
		/** What was downloaded isn't there any more, or was changed. It has to be downloaded again. */
		NOT_READY,
		/** It needs another plug-in whose change wasn't made, or that isn't there any more. */
		NEEDS_ANOTHER,
		/** This UnBBayes is another one than before, and can't use the new version. */
		OTHER_UNBBAYES,
		/** UnBBayes can't write in the folder for plug-ins. */
		NOT_WRITABLE,
		/** Nothing could be changed at all: see {@link PluginExchange.Result#getTrouble()}. */
		BLOCKED
	}

	private final String key;
	private final String name;
	private final String from;
	/** the version that UnBBayes itself brings and uses, when the user's folder had none; else null */
	private final String brought;
	private final PluginRelease release;
	private final boolean asked;
	private final Set<String> broughtBy;
	private final Set<String> stops;
	private final Failure failure;

	/**
	 * @param from the version that is there now; null if there is none
	 * @param brought the version that UnBBayes itself brings, if this updates one and the user had no copy; else null
	 * @param release the version that comes; null to remove the plug-in
	 * @param asked whether the user asked for it, and not only for another one that needs it
	 * @param broughtBy the keys of the changes that brought it with them
	 * @param stops the ids of the plug-ins that stop because of it, which the user knows
	 * @param failure why it wasn't made at the last start; null if it wasn't tried yet
	 */
	WaitingChange(String key, String name, String from, String brought, PluginRelease release, boolean asked, Collection<String> broughtBy,
			Collection<String> stops, Failure failure) {
		this.key = key;
		this.name = name;
		this.from = from;
		this.brought = brought;
		this.release = release;
		this.asked = asked;
		this.broughtBy = Collections.unmodifiableSet(new LinkedHashSet<String>(broughtBy));
		this.stops = Collections.unmodifiableSet(new LinkedHashSet<String>(stops));
		this.failure = failure;
	}

	WaitingChange withBroughtBy(Collection<String> keys) {
		return new WaitingChange(key, name, from, brought, release, asked, keys, stops, failure);
	}

	WaitingChange withFailure(Failure why) {
		return new WaitingChange(key, name, from, brought, release, asked, broughtBy, stops, why);
	}

	/** @return what it is called in {@link WaitingChanges}; the same as {@link PluginCopy#getKey()} of the copy that is there now */
	public String getKey() {
		return key;
	}

	/** @return the name of the ZIP; the id of the plug-in if it was added by hand */
	public String getName() {
		return name;
	}

	/** @return the version that is there until the restart; null if it is a new plug-in */
	public String getFrom() {
		return from;
	}

	/** @return the version that UnBBayes itself brings, when this updates one and the user had no copy; else null */
	String getBrought() {
		return brought;
	}

	/**
	 * @return the version that the user has until the restart, whether it is in their own folder or came with UnBBayes; null if
	 *         the plug-in is new. For what is said to the user; {@link #getFrom()} is only the copy in their folder
	 */
	String getVersionBefore() {
		return from != null ? from : brought;
	}

	/** @return the version that comes; null if the plug-in is removed */
	public String getTo() {
		return release == null ? null : release.getVersion();
	}

	/** @return what comes; null if the plug-in is removed */
	public PluginRelease getRelease() {
		return release;
	}

	/** @return why it wasn't made at the last start; null if it wasn't tried yet */
	public Failure getFailure() {
		return failure;
	}

	boolean isAsked() {
		return asked;
	}

	Set<String> getBroughtBy() {
		return broughtBy;
	}

	Set<String> getStops() {
		return stops;
	}

	@Override
	public String toString() {
		return name + " " + (from == null ? "" : from + " ") + "-> " + (release == null ? "removed" : getTo());
	}
}
