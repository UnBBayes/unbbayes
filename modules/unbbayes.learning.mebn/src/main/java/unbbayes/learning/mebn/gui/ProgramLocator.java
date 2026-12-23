package unbbayes.learning.mebn.gui;

import java.io.File;
import java.util.Locale;
import java.util.prefs.Preferences;

/**
 * Finds the {@code mebn-learning} program (#2582, Uber TL's condition 2): first the path saved in the plug-in's
 * setting, then the folders of {@code PATH}. The caller shows the install dialog when neither has it.
 */
public class ProgramLocator {

	/** The program's name on PATH. */
	public static final String PROGRAM = "mebn-learning";

	/** The preferences key of the saved path. */
	static final String KEY = "mebnLearningProgram";

	private final Preferences prefs;
	private final String path;
	private final boolean windows;

	/** Reads the user's saved setting and the process's PATH. */
	public ProgramLocator() {
		this(Preferences.userNodeForPackage(ProgramLocator.class), System.getenv("PATH"),
				System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows"));
	}

	/**
	 * @param prefs where the setting is kept
	 * @param path the PATH to search, or null
	 * @param windows whether to look for the Windows names (mebn-learning.exe, .cmd, .bat)
	 */
	public ProgramLocator(Preferences prefs, String path, boolean windows) {
		this.prefs = prefs;
		this.path = path;
		this.windows = windows;
	}

	/** @return the saved path, or null */
	public String getSetting() {
		String value = prefs.get(KEY, null);
		return value == null || value.trim().isEmpty() ? null : value.trim();
	}

	/** @param program the path to save; null or blank clears the setting */
	public void setSetting(String program) {
		if (program == null || program.trim().isEmpty()) {
			prefs.remove(KEY);
		} else {
			prefs.put(KEY, program.trim());
		}
	}

	/**
	 * @return the program to run: the setting when it names a file that can run, else the first match on PATH, else
	 *         null
	 */
	public File locate() {
		String setting = getSetting();
		if (setting != null) {
			File f = new File(setting);
			if (f.isFile() && f.canExecute()) {
				return f;
			}
		}
		if (path == null) {
			return null;
		}
		String[] names = windows
				? new String[] { PROGRAM + ".exe", PROGRAM + ".cmd", PROGRAM + ".bat" }
				: new String[] { PROGRAM };
		for (String dir : path.split(File.pathSeparator)) {
			if (dir.isEmpty()) {
				continue;
			}
			for (String name : names) {
				File f = new File(dir, name);
				if (f.isFile() && f.canExecute()) {
					return f;
				}
			}
		}
		return null;
	}
}
