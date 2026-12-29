package unbbayes.learning.mebn.gui;

import java.io.File;
import java.util.Locale;
import java.util.prefs.Preferences;

/**
 * Finds the {@code mebn-learning} program (#2582, Uber TL's condition 2): first the path saved in the plug-in's
 * setting, then the folders of {@code PATH}. The caller shows the install dialog when neither has it.
 * <p>
 * On Windows only an {@code .exe} is run (on PATH, {@code mebn-learning.exe}, the program {@code uv tool install} and
 * {@code pipx install} make), as an allowlist (#2735, the Uber TL's ruling). Java starts a batch file ({@code .bat},
 * {@code .cmd}) through {@code cmd.exe}, which reads {@code & | ^ %} and quotes in its arguments, the chosen file paths,
 * as commands ("BatBadBut"), so a path holding one of them could run a command. A blocklist of batch extensions misses
 * other spellings Windows also resolves to a batch file ({@code x.cmd.}, {@code x.bat }, {@code x.cmd::$DATA}), so the
 * name is first normalized as Windows does (trailing dots and spaces dropped), a {@code :} after the drive letter (an
 * alternate data stream) is refused, and then only a name ending in {@code .exe} passes.
 */
public class ProgramLocator {

	/** The program's name on PATH. */
	public static final String PROGRAM = "mebn-learning";

	/** The preferences key of the saved path. */
	static final String KEY = "mebnLearningProgram";

	/** The preferences key of the older program the user went on with, and the plug-in's version then (#3252). */
	static final String WENT_ON = "mebnLearningWentOn";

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
	 * @param windows whether this is Windows: look for mebn-learning.exe, and run nothing but an .exe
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

	/** @return whether the user chose to go on with this older program, for this version of the plug-in */
	boolean wentOn(String program, String plugin) {
		return (program + ' ' + plugin).equals(prefs.get(WENT_ON, null));
	}

	/** Remembers that the user goes on with an older program. A newer plug-in asks again. */
	void goOn(String program, String plugin) {
		prefs.put(WENT_ON, program + ' ' + plugin);
	}

	/**
	 * How a program is written in a line for the terminal (#3252): its name alone when that finds it on the PATH, else its full path. This is the
	 * PATH of UnBBayes, which can be shorter than the terminal's: then the line is longer than it needs to be, and works too. On Windows a path in
	 * quotes gets the {@code &} that PowerShell, its usual terminal, needs to run it.
	 */
	String inTerminal(File program, File home) {
		String name = program.getName(), plain = windows && name.toLowerCase(Locale.ROOT).endsWith(".exe") ? name.substring(0, name.length() - 4) : name;
		for (String dir : (path == null ? "" : path).split(File.pathSeparator)) {
			File f = new File(dir, name);
			if (!dir.isEmpty() && f.isFile() && f.canExecute()) {
				if (f.getAbsoluteFile().equals(program.getAbsoluteFile())) {
					return plain;
				}
				break; // another one comes first
			}
		}
		String full = program.getAbsolutePath(), inHome = home.getAbsolutePath() + File.separator;
		return !windows && full.startsWith(inHome) ? "~/" + quoted(full.substring(inHome.length())) : (windows && !quoted(full).equals(full) ? "& " : "") + quoted(full); // in quotes, ~ isn't the home folder
	}

	private String quoted(String path) {
		if (path.matches("[\\p{L}\\p{N}/\\\\:._+@%-]*")) {
			return path;
		}
		return '"' + (windows ? path : path.replaceAll("[\\\\\"$`]", "\\\\$0")) + '"';
	}

	/**
	 * Whether Windows may run the program: after Windows' own normalization of the name (trailing dots and spaces
	 * dropped), it has no {@code :} but the drive letter's and its file name ends in {@code .exe}, any case. A device
	 * path ({@link #isDevicePath}) is refused first: Windows does not normalize it, and it may have no colon at all
	 * ({@code \\?\UNC\server\share\x.exe}, {@code \\.\pipe\x.exe}, {@code \\?\GLOBALROOT\...}).
	 *
	 * @param program the path, as typed or saved (surrounding spaces are ignored, as the setting stores it trimmed)
	 * @return whether the path names an .exe Windows will run as itself
	 */
	public static boolean isWindowsExe(String program) {
		if (program == null || isDevicePath(program)) {
			return false;
		}
		String path = program.trim();
		int end = path.length();
		while (end > 0 && (path.charAt(end - 1) == '.' || path.charAt(end - 1) == ' ')) {
			end--;
		}
		path = path.substring(0, end);
		int colon = path.indexOf(':');
		boolean drive = colon == 1 && Character.isLetter(path.charAt(0));
		if (colon >= 0 && (!drive || path.indexOf(':', 2) >= 0)) {
			return false; // an alternate data stream (x.cmd::$DATA), or a name Windows reads some other way
		}
		int slash = Math.max(path.lastIndexOf('\\'), path.lastIndexOf('/'));
		String name = path.substring(slash + 1).toLowerCase(Locale.ROOT);
		return name.length() > ".exe".length() && name.endsWith(".exe");
	}

	/**
	 * @return whether the path is written with a Windows device prefix ({@code \\?\} or {@code \\.\}), which
	 *         {@link #isWindowsExe} refuses as a fail-safe: the dialog asks for the normal path instead (#2735, the
	 *         Uber TL's ruling)
	 */
	public static boolean isDevicePath(String program) {
		String path = program == null ? "" : program.trim().replace('/', '\\');
		return path.startsWith("\\\\?\\") || path.startsWith("\\\\.\\");
	}

	/** @return whether this locator refuses the program: on Windows, anything but an .exe ({@link #isWindowsExe}) */
	public boolean refuses(String program) {
		return windows && !isWindowsExe(program);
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
			if (f.isFile() && f.canExecute() && !refuses(f.getPath())) {
				return f;
			}
		}
		return null;
	}
}
