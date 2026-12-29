package unbbayes.util.extension.install;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.java.plugin.registry.Version;
import org.json.JSONObject;

/**
 * One published version of a plug-in, as the list has it: one ZIP, which can hold several plug-ins.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginRelease {

	private final String name;
	private final String version;
	private final String file;
	private final long size;
	private final String sha256;
	private final PluginNeed unbbayes;
	private final Map<String, Version> contains;
	private final Map<String, PluginNeed> needs;
	/** by language, as in the list; null if it says nothing */
	private final JSONObject whatsNew;

	PluginRelease(String name, String version, String file, long size, String sha256, PluginNeed unbbayes,
			Map<String, Version> contains, Map<String, PluginNeed> needs, JSONObject whatsNew) {
		this.name = name;
		this.version = version;
		this.file = file;
		this.size = size;
		this.sha256 = sha256;
		this.unbbayes = unbbayes;
		this.contains = Collections.unmodifiableMap(new LinkedHashMap<String, Version>(contains));
		this.needs = Collections.unmodifiableMap(new LinkedHashMap<String, PluginNeed>(needs));
		this.whatsNew = whatsNew;
	}

	/** @return the name of its ZIP without the version. The id of a plug-in in it can be another one */
	public String getName() {
		return name;
	}

	/** @return its version as it is written in the name of its ZIP */
	public String getVersion() {
		return version;
	}

	/** @return the address of the ZIP, as it is in the list. Only {@link PluginDownload} decides whether it is used */
	public String getFile() {
		return file;
	}

	/** @return how many bytes the ZIP has */
	public long getSize() {
		return size;
	}

	/** @return the SHA-256 of the ZIP, in small letters */
	public String getSha256() {
		return sha256;
	}

	/** @return the versions of UnBBayes that can use it */
	public PluginNeed getUnBBayes() {
		return unbbayes;
	}

	/** @return the plug-ins in the ZIP, by id */
	public Map<String, Version> getContains() {
		return contains;
	}

	/** @return what the plug-ins in the ZIP need of others, by id. Some of them can be parts of UnBBayes itself */
	public Map<String, PluginNeed> getNeeds() {
		return needs;
	}

	/** @return up to three sentences about this version; empty if the list has none */
	public List<String> getWhatsNew(Locale language) {
		return PluginPage.paragraphs(whatsNew, language);
	}

	/** @return for {@link PluginList#write}; null if there is nothing */
	JSONObject getWhatsNew() {
		return whatsNew;
	}

	@Override
	public String toString() {
		return name + " " + version;
	}
}
