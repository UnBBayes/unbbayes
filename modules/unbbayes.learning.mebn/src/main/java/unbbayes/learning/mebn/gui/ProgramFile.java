package unbbayes.learning.mebn.gui;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * The one file that <i>Install</i> takes (#3017): the {@code mebn-learning} program attached to UnBBayes' own GitHub release of the same version.
 * Its address and SHA-256 are built into the plug-in by {@code bridge/build_plugin_zip.py}, which gets the file before it builds the plug-in. A
 * plug-in built any other way has none, and then there is no <i>Install</i>.
 */
final class ProgramFile {

	/** Where the program's file may come from; nothing else is ever downloaded. */
	static final String RELEASES = "https://github.com/UnBBayes/unbbayes/releases/download/mebn-learning-v";

	private final String version;
	private final String url;
	private final String sha256;

	/** For the tests, which have no release to take a file from. */
	ProgramFile(String version, String url, String sha256) {
		this.version = version;
		this.url = url;
		this.sha256 = sha256;
	}

	/** @return the file this plug-in was built with, or null */
	static ProgramFile builtIn() {
		InputStream in = ProgramFile.class.getResourceAsStream("program.properties");
		if (in == null) {
			return null;
		}
		try {
			try {
				Properties p = new Properties();
				p.load(in);
				return of(p);
			} finally {
				in.close();
			}
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	/** @throws IllegalStateException when it isn't the file of a release of UnBBayes, with its fingerprint */
	static ProgramFile of(Properties p) {
		String version = p.getProperty("version", ""), url = p.getProperty("url", ""), sha256 = p.getProperty("sha256", "");
		if (!version.matches("[0-9]+\\.[0-9]+\\.[0-9]+[0-9A-Za-z.]*") || !url.equals(RELEASES + version + "/mebn_learning-" + version + "-py3-none-any.whl")
				|| !sha256.matches("[0-9a-f]{64}")) {
			throw new IllegalStateException("program.properties doesn't name a file of a mebn-learning release: " + p);
		}
		return new ProgramFile(version, url, sha256);
	}

	String getVersion() {
		return version;
	}

	String getUrl() {
		return url;
	}

	/** @return the file's name; uv reads the version and the platform in it */
	String getName() {
		return url.substring(url.lastIndexOf('/') + 1);
	}

	/** @return whether a file with this SHA-256, in lower case, is the published one */
	boolean is(String digest) {
		return sha256.equals(digest);
	}
}
