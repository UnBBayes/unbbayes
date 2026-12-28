package unbbayes.util.extension.install;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.java.plugin.registry.Version;

/**
 * A plug-in that is in use now, for {@link UpdatePlan}. The parts of UnBBayes itself that are plug-ins count too, so that what needs
 * them finds them.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class InstalledPlugin {

	private final String id;
	private final Version version;
	private final Map<String, PluginNeed> needs;

	/** @param needs what it needs of other plug-ins, by id, without UnBBayes itself */
	public InstalledPlugin(String id, Version version, Map<String, PluginNeed> needs) {
		this.id = id;
		this.version = version;
		this.needs = Collections.unmodifiableMap(new LinkedHashMap<String, PluginNeed>(needs));
	}

	public String getId() {
		return id;
	}

	public Version getVersion() {
		return version;
	}

	public Map<String, PluginNeed> getNeeds() {
		return needs;
	}

	@Override
	public String toString() {
		return id + " " + version;
	}
}
