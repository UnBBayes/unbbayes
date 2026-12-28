package unbbayes.util.extension.install;

import org.java.plugin.registry.Version;

/**
 * Which versions of a plug-in, or of UnBBayes itself, are good enough for the plug-in that needs it. It compares them as the framework
 * does that loads the plug-ins, so both always agree.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginNeed {

	/** Every version is good enough. */
	public static final PluginNeed ANY = new PluginNeed(null, false);

	private final Version from;
	private final boolean sameMajor;

	private PluginNeed(Version from, boolean sameMajor) {
		this.from = from;
		this.sameMajor = sameMajor;
	}

	/**
	 * @param from the oldest version that is good enough
	 * @param sameMajor whether the next major version is too new
	 */
	public static PluginNeed from(Version from, boolean sameMajor) {
		return new PluginNeed(from, sameMajor);
	}

	/** @return the oldest version that is good enough; null if every version is */
	public Version getFrom() {
		return from;
	}

	/** @return whether the next major version is too new */
	boolean isSameMajor() {
		return sameMajor;
	}

	/** @param version null if the plug-in isn't there */
	public boolean allows(Version version) {
		return version != null && (from == null || (sameMajor ? version.isCompatibleWith(from) : version.isGreaterOrEqualTo(from)));
	}

	@Override
	public String toString() {
		return from == null ? "any version" : from + " or newer" + (sameMajor ? ", up to the next major version" : "");
	}
}
