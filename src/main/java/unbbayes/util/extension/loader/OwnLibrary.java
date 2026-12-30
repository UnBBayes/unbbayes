package unbbayes.util.extension.loader;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.java.plugin.registry.Library;
import org.java.plugin.registry.Version;
import org.w3c.dom.Element;

/** A {@code <library>} of a plug-in: a jar or folder with its code or its resources. */
final class OwnLibrary extends OwnElement<Library> implements Library {

	private final String path;
	private final boolean code;
	private final Version version;
	private final List<String> exports = new ArrayList<String>();

	OwnLibrary(OwnPluginDescriptor plugin, Element element) throws ManifestProblem {
		super(plugin, Xml.attribute(element, "id"));
		path = Xml.attribute(element, "path");
		if (Xml.isBlank(path)) {
			throw new ManifestProblem("Library " + getId() + " of plug-in " + plugin.getId() + " has a blank path");
		}
		code = "code".equals(Xml.attribute(element, "type"));
		String written = Xml.attribute(element, "version");
		version = written == null ? null : Version.parse(written);
		for (Element export : Xml.children(element, "export")) {
			String prefix = Xml.attribute(export, "prefix");
			if (!"*".equals(prefix) && !plugin.getRegistry().isForListing()) {
				String form = "its library " + getId() + " has <export prefix=\"" + prefix + "\">";
				throw ManifestProblem.unsupported("Plug-in " + plugin.getId() + " is left out: " + form
						+ ", and only \"*\" is supported", form);
			}
			exports.add(prefix);
		}
	}

	@Override
	public String getUniqueId() {
		return uniqueId();
	}

	@Override
	public String getPath() {
		return path;
	}

	@Override
	public boolean isCodeLibrary() {
		return code;
	}

	@Override
	public Collection<String> getExports() {
		return Collections.unmodifiableList(exports);
	}

	@Override
	public Version getVersion() {
		return version;
	}
}
