package unbbayes.gui.mebn.editor;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.prefs.Preferences;

/**
 * The evidence files of a model of the user's own (#4741): those in the model's folder, and those used last with it, which
 * are remembered for each model, because evidence for another model rarely fits.
 */
final class EvidenceFiles {

	/** Where the files used last are remembered. Tests use another one, so that they leave the user's alone. */
	static Preferences remembered = Preferences.userNodeForPackage(EvidenceFiles.class).node("evidenceFiles");

	/** How many files each list has at most. */
	static final int MOST = 5;

	private EvidenceFiles() {
	}

	/**
	 * @param endings what the knowledge base can read
	 * @return the files in the model's folder with one of these endings, by name; subfolders aren't searched
	 */
	static List<File> inFolder(File model, String[] endings) {
		File[] all = model.getAbsoluteFile().getParentFile().listFiles(File::isFile);
		List<File> files = new ArrayList<File>();
		if (all == null || endings == null) {
			return files;
		}
		Arrays.sort(all, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
		for (File file : all) {
			String name = file.getName().toLowerCase(Locale.ROOT);
			for (String ending : endings) {
				if (files.size() < MOST && !file.equals(model.getAbsoluteFile())
						&& name.endsWith("." + ending.replaceFirst("^\\*?\\.", "").toLowerCase(Locale.ROOT))) {
					files.add(file);
					break;
				}
			}
		}
		return files;
	}

	/**
	 * @param listed the files that another list has already
	 * @return the files used last with this model that are still there, the newest first
	 */
	static List<File> usedLast(File model, List<File> listed) {
		List<File> files = new ArrayList<File>();
		for (File file : all(model)) {
			if (files.size() < MOST && file.isFile() && !listed.contains(file)) {
				files.add(file);
			}
		}
		return files;
	}

	/** @return the folder as a list says it: without the user's own folder before it, if it is inside that one */
	static String said(File folder) {
		Path path = folder.toPath(), home = Paths.get(System.getProperty("user.home"));
		return path.startsWith(home) && !path.equals(home) ? home.relativize(path).toString() : folder.getPath();
	}

	/**
	 * @param line    a word, a space and a folder, such as "in Documents/Exercises"
	 * @param longest the most characters it can have
	 * @return the line with folders left out at the start, and cut inside a name only if the last one alone is too long
	 */
	static String cutBetweenFolders(String line, int longest) {
		if (line.length() <= longest) {
			return line;
		}
		int space = line.indexOf(' ') + 1;
		String start = line.substring(0, space) + "\u2026" + File.separator, path = line.substring(space);
		for (int at = path.indexOf(File.separatorChar); at >= 0; at = path.indexOf(File.separatorChar, at + 1)) {
			if (start.length() + path.length() - at - 1 <= longest) {
				return start + path.substring(at + 1);
			}
		}
		String last = path.substring(path.lastIndexOf(File.separatorChar) + 1);
		return start.length() + last.length() <= longest ? start + last
				: start + last.substring(0, Math.max(0, longest - start.length() - 1)) + "\u2026";
	}

	/** Remembers that the file was used with this model now. */
	static void remember(File model, File used) {
		List<File> files = all(model);
		files.remove(used.getAbsoluteFile());
		files.add(0, used.getAbsoluteFile());
		StringBuilder text = new StringBuilder();
		for (File file : files.subList(0, Math.min(files.size(), 2 * MOST))) { // some may be listed by the folder
			if (text.length() + file.getPath().length() < Preferences.MAX_VALUE_LENGTH) {
				text.append(file.getPath()).append('\n');
			}
		}
		remembered.put(key(model), text.toString());
	}

	private static List<File> all(File model) {
		List<File> files = new ArrayList<File>();
		for (String path : remembered.get(key(model), "").split("\n")) {
			if (!path.isEmpty()) {
				files.add(new File(path));
			}
		}
		return files;
	}

	/** A key can't be as long as a path: its end, which names the model, with a number made of all of it. */
	private static String key(File model) {
		String path = model.getAbsolutePath();
		String number = Integer.toHexString(path.hashCode()) + " ";
		return number + path.substring(Math.max(0, path.length() - (Preferences.MAX_KEY_LENGTH - number.length())));
	}
}
