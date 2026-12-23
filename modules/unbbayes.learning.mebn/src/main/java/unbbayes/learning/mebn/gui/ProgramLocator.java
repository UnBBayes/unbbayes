package unbbayes.learning.mebn.gui;

import java.io.File;
import java.util.Locale;
import java.util.prefs.Preferences;

/**
 * Finds the {@code mebn-learning} program (#2582, Uber TL's condition 2): first the path saved in the plug-in's
 * setting, then the folders of {@code PATH}. The caller shows the install dialog when neither has it.
 * <p>
 * On Windows only {@code mebn-learning.exe} is run, the program {@code uv tool install} and {@code pipx install} make. A
 * batch file ({@code .bat}, {@code .cmd}) is refused, as the setting and on PATH: Java starts one through
 * {@code cmd.exe}, which reads {@code & | ^ %} and quotes in its arguments, the chosen file paths, as commands
 * ("BatBadBut"), so a path holding one of them could run a command.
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
	 * @param windows whether this is Windows: look for mebn-learning.exe, and refuse batch files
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

	/** @return whether the file name is a Windows batch file (.bat or .cmd, any case) */
	public static boolean isBatch(String program) {
		String name = program == null ? "" : program.trim().toLowerCase(Locale.ROOT);
		return name.endsWith(".bat") || name.endsWith(".cmd");
	}

	/** @return whether this locator refuses the program: a batch file, on Windows */
	public boolean refuses(String program) {
		return windows && isBatch(program);
	}

	/**
	 * @return the program to run: the setting when it names a file that can run (and is not refused), else the first
	 *         match on PATH, else null
	 */
	public File locate() {
		String setting = getSetting();
		if (setting != null && !refuses(setting)) {
			File f = new File(setting);
			if (f.isFile() && f.canExecute()) {
				return f;
			}
		}
		if (path == null) {
			return null;
		}
		String name = windows ? PROGRAM + ".exe" : PROGRAM;
		for (String dir : path.split(File.pathSeparator)) {
			if (dir.isEmpty()) {
				continue;
			}
			File f = new File(dir, name);
			if (f.isFile() && f.canExecute()) {
				return f;
			}
		}
		return null;
	}
}
