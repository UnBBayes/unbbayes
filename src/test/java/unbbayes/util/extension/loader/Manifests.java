package unbbayes.util.extension.loader;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** Writes {@code plugin.xml} files for the tests. */
final class Manifests {

	static final String DOCTYPE = "<!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" "
			+ "\"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n";

	private final File folder;
	private final List<URL> written = new ArrayList<URL>();

	Manifests(File folder) {
		this.folder = folder;
	}

	/** Writes a plug-in of version 1.0.0 with this body. */
	Manifests plugin(String id, String body) throws IOException {
		return file("<plugin id=\"" + id + "\" version=\"1.0.0\">" + body + "</plugin>");
	}

	/** Writes a manifest: the JPF document type, then the text. */
	Manifests file(String xml) throws IOException {
		return raw(DOCTYPE + xml);
	}

	/** Writes exactly this text. */
	Manifests raw(String text) throws IOException {
		File directory = new File(folder, "p" + written.size());
		Files.createDirectories(directory.toPath());
		File manifest = new File(directory, "plugin.xml");
		Files.write(manifest.toPath(), text.getBytes(StandardCharsets.UTF_8));
		written.add(manifest.toURI().toURL());
		return this;
	}

	URL[] urls() {
		return written.toArray(new URL[0]);
	}
}
