package unbbayes.util;

import java.io.File;
import java.net.URISyntaxException;
import java.net.URL;
import java.security.CodeSource;

/**
 * Resolves application files and folders (such as the <code>plugins</code> folder
 * and <code>config.cfg</code>) independently of the current working directory.
 * <p>
 * Before this class existed, UnBBayes opened these paths relative to the working
 * directory, so launching it from another folder (e.g. <code>java -jar /opt/unbbayes/unbbayes.jar</code>
 * or a desktop shortcut) left it without plug-ins, and therefore without the NET, XMLBIF and DNE
 * file formats (issue #34).
 * </p>
 * A relative path is resolved with the first rule that applies:
 * <ol>
 * <li>if the system property {@value #HOME_PROPERTY} is set (e.g. <code>-Dunbbayes.home=/opt/unbbayes</code>),
 * against that folder, whether or not the file exists there;</li>
 * <li>against the installation directory (the folder of the UnBBayes jar), if the file exists there;</li>
 * <li>against the working directory, if the file exists there (the previous behaviour,
 * still used when running from the project folder or an IDE);</li>
 * <li>otherwise against the installation directory, or against the working directory
 * when UnBBayes is not running from a jar (e.g. from <code>target/classes</code>).</li>
 * </ol>
 * Absolute paths are returned unchanged.
 */
public final class ApplicationDirectory {

	/**
	 * Name of the system property that, when set, tells the folder against which
	 * relative application paths are resolved. It takes precedence over the
	 * installation and working directories.
	 */
	public static final String HOME_PROPERTY = "unbbayes.home";

	/** Utility class: not instantiable. */
	private ApplicationDirectory() {}

	/**
	 * Resolves a path of an application file or folder, as described in the
	 * class documentation, using the value of the {@value #HOME_PROPERTY} system property,
	 * {@link #getInstallationDirectory()} and the <code>user.dir</code> system property.
	 * @param path : the path to resolve, e.g. <code>"plugins"</code> or <code>"config.cfg"</code>.
	 * @return the resolved file (absolute, unless the working directory is unknown).
	 * Never null.
	 * @throws IllegalArgumentException if path is null.
	 */
	public static File resolve(String path) {
		String userDir = System.getProperty("user.dir");
		return resolve(path,
				System.getProperty(HOME_PROPERTY),
				getInstallationDirectory(),
				(userDir == null) ? null : new File(userDir));
	}

	/**
	 * Resolves a path of an application file or folder against explicitly given
	 * directories. This holds the resolution rules of {@link #resolve(String)}; it is
	 * separated from it so that the rules can be tested without changing system properties.
	 * @param path : the path to resolve. If absolute, it is returned unchanged.
	 * @param home : value of the {@value #HOME_PROPERTY} property. Null or blank if not set.
	 * @param installationDirectory : folder of the UnBBayes jar. Null if not running from a jar.
	 * @param workingDirectory : the current working directory. If null, relative paths
	 * are left relative (thus resolved by {@link File} against the working directory anyway).
	 * @return the resolved file. Never null.
	 * @throws IllegalArgumentException if path is null.
	 */
	public static File resolve(String path, String home, File installationDirectory, File workingDirectory) {
		if (path == null) {
			throw new IllegalArgumentException("path must not be null");
		}
		File file = new File(path);
		if (file.isAbsolute()) {
			// nothing to resolve
			return file;
		}

		// 1. explicit setting wins, even if the file does not exist yet (e.g. config.cfg on first run)
		if (home != null && home.trim().length() > 0) {
			return new File(home.trim(), path);
		}

		// 2. the installation directory, if the file is there (normal case for the distribution zip)
		if (installationDirectory != null) {
			File candidate = new File(installationDirectory, path);
			if (candidate.exists()) {
				return candidate;
			}
		}

		// 3. the working directory, if the file is there (previous behaviour: project folder, IDE)
		File inWorkingDirectory = (workingDirectory == null) ? file : new File(workingDirectory, path);
		if (inWorkingDirectory.exists()) {
			return inWorkingDirectory;
		}

		// 4. the file does not exist anywhere: tell where it should be (e.g. where config.cfg will be created)
		if (installationDirectory != null) {
			return new File(installationDirectory, path);
		}
		return inWorkingDirectory;
	}

	/**
	 * Obtains the installation directory of UnBBayes: the folder containing the
	 * jar file this class was loaded from (in the distribution zip, the folder
	 * that also holds <code>plugins</code> and <code>lib</code>).
	 * @return the folder of the UnBBayes jar, or null if this class was not loaded from a jar
	 * (e.g. from <code>target/classes</code> while developing) or if its location is unknown.
	 */
	public static File getInstallationDirectory() {
		try {
			CodeSource codeSource = ApplicationDirectory.class.getProtectionDomain().getCodeSource();
			if (codeSource == null) {
				return null;
			}
			return getInstallationDirectory(codeSource.getLocation());
		} catch (SecurityException e) {
			Debug.println(ApplicationDirectory.class, "Could not obtain the location of UnBBayes", e);
			return null;
		}
	}

	/**
	 * Obtains the installation directory from the location of the code (the jar
	 * or classes folder) UnBBayes was loaded from.
	 * @param codeLocation : location of the code, as given by {@link CodeSource#getLocation()}.
	 * @return the parent folder of codeLocation if it is a file (a jar); null if
	 * codeLocation is null, not a local file, or a folder (classes not packaged in a jar).
	 */
	static File getInstallationDirectory(URL codeLocation) {
		if (codeLocation == null || !"file".equalsIgnoreCase(codeLocation.getProtocol())) {
			return null;
		}
		File location;
		try {
			// toURI decodes escaped characters, such as %20 for spaces in folder names
			location = new File(codeLocation.toURI());
		} catch (URISyntaxException e) {
			location = new File(codeLocation.getPath());
		} catch (IllegalArgumentException e) {
			// e.g. a URI with authority (UNC path on Windows)
			location = new File(codeLocation.getPath());
		}
		if (!location.isFile()) {
			// a classes folder, not a jar: there is no installation directory
			return null;
		}
		return location.getAbsoluteFile().getParentFile();
	}
}
