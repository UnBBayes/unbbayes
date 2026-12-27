package unbbayes.util.extension.manager;

/**
 * A plug-in that UnBBayes doesn't load because it was made for another major version of UnBBayes, or because it needs a plug-in
 * that was (#2395).
 */
public final class RefusedPlugin {

	private final String id;
	private final String version;
	private final int madeFor;
	private final boolean forNewer;
	private final String needs;
	private final String usedVersion;

	RefusedPlugin(String id, String version, int madeFor, boolean forNewer, String needs, String usedVersion) {
		this.id = id;
		this.version = version;
		this.madeFor = madeFor;
		this.forNewer = forNewer;
		this.needs = needs;
		this.usedVersion = usedVersion;
	}

	/** @return the plug-in's id, for example <code>unbbayes.prs.mebn</code> */
	public String getId() {
		return id;
	}

	/** @return the version that can't be used */
	public String getVersion() {
		return version;
	}

	/** @return the major version of UnBBayes that the plug-in was made for, or 0 if it only needs one that can't be used */
	public int getMadeFor() {
		return madeFor;
	}

	/** @return whether it was made for a newer UnBBayes than this one: then UnBBayes has to be updated, not the plug-in */
	public boolean isForNewer() {
		return forNewer;
	}

	/** @return the id of the plug-in that this one needs and that can't be used, or null if this one was itself made for another UnBBayes */
	public String getNeeds() {
		return needs;
	}

	/** @return the older version that is used instead, or null if the plug-in isn't there at all */
	public String getUsedVersion() {
		return usedVersion;
	}

	/** @return the line for the console, in English */
	@Override
	public String toString() {
		return "The plug-in " + id + " (version " + version + ") was not loaded: "
				+ (needs == null ? "it was made for UnBBayes " + madeFor
						+ (forNewer ? ", which is newer. Update UnBBayes." : ". Install a newer version, made for this UnBBayes.")
						: "it needs the plug-in " + needs + ", which cannot be used either.")
				+ (usedVersion == null ? "" : " Version " + usedVersion + " is used instead.");
	}
}
