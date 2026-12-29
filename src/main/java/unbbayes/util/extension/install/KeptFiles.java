package unbbayes.util.extension.install;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.util.Debug;

/**
 * Keeps the files that the user saved in a plug-in's folder. People open a model in <code>examples</code> and save it there, often without
 * knowing where it is. {@link PluginExchange} moves the folders that go to {@value PluginExchange#REPLACED}; this class finds the user's
 * files there, moves them to <code>~/.unbbayes/kept/NAME-VERSION</code>, and only then deletes the rest.
 * <ul>
 * <li><b>The user's are those that were added or changed</b> since the plug-in was installed, by the SHA-256 in its note.</li>
 * <li><b>Without a note, nobody can tell,</b> as for a plug-in that was added by hand. Then everything is kept.</li>
 * <li><b>A kept model has to open.</b> One example can be many files, such as a class of an object-oriented network in each. So if one file
 * of an example is the user's, that whole example is kept. Its folder is somewhere inside {@value #EXAMPLES}.</li>
 * <li><b>Nothing in <code>kept</code> is written over or deleted.</b> If the name is taken, the next one ends in <code>-2</code>.</li>
 * </ul>
 * Only files that are the same as the published ones are deleted, one by one, after the user's are in their place. When the program is
 * stopped, or a file is in use, the next start goes on.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class KeptFiles {

	static final String EXAMPLES = "examples";
	/** in the place of one plug-in: the user's files, until all of them are together */
	private static final String TOGETHER = "keep";
	/** in the same place: which files are the user's, and where they go */
	private static final String PLAN = "keep.json";
	/** in <code>kept</code>: a copy that isn't complete yet */
	private static final String PART = ".part-";
	/** The systems write these into any folder that somebody opens. Nobody made them. */
	private static final Set<String> OF_THE_SYSTEM = new HashSet<String>(Arrays.asList(".DS_Store", "Thumbs.db", "desktop.ini"));

	/** What was kept of one plug-in. */
	public static final class Kept {

		private final String plugin;
		private final File folder;
		private final boolean whole;
		private final List<String> files;

		private Kept(String plugin, File folder, boolean whole, Collection<String> files) {
			this.plugin = plugin;
			this.folder = folder;
			this.whole = whole;
			this.files = Collections.unmodifiableList(new ArrayList<String>(files));
		}

		/** @return the name and the version that went, as <code>unbbayes.learning-2.0.0</code> */
		public String getPlugin() {
			return plugin;
		}

		/** @return where the files are now */
		public File getFolder() {
			return folder;
		}

		/** @return whether everything was kept, because nobody can tell which files are the user's */
		public boolean isWhole() {
			return whole;
		}

		/**
		 * @return the user's files, with the names they had in the folder for plug-ins; empty if {@link #isWhole()}. What was only kept so
		 *         that an example still opens isn't here
		 */
		public List<String> getFiles() {
			return files;
		}

		@Override
		public String toString() {
			return plugin + " " + (whole ? "all" : files.toString()) + " in " + folder.getName();
		}
	}

	private final Path plugins;
	private final Path kept;
	private final Disk disk;

	private KeptFiles(File plugins, File kept, Disk disk) {
		this.plugins = plugins.toPath().toAbsolutePath().normalize();
		this.kept = kept.toPath().toAbsolutePath().normalize();
		this.disk = disk;
	}

	/** @return <code>~/.unbbayes/kept</code>, the same for each version of UnBBayes; null if the home folder is unknown */
	public static File getFolder() {
		String home = System.getProperty("user.home");
		return home == null ? null : new File(new File(home, ".unbbayes"), "kept");
	}

	/**
	 * Call it at the start, after {@link PluginExchange#run} and before any plug-in is loaded.
	 * @param plugins the folder for the user's plug-ins, see {@link PluginInstaller#getFolder(int)}
	 * @param kept see {@link #getFolder()}. If it is null, everything stays where it is
	 * @param lock of the folder for plug-ins. If it isn't {@linkplain PluginFolderLock#isAlone() alone}, nothing is done
	 * @return what was kept now; empty if there was nothing of the user's. What couldn't be kept stays where it is, and the next start tries
	 *         again
	 */
	public static List<Kept> keep(File plugins, File kept, PluginFolderLock lock) {
		return keep(plugins, kept, lock.isAlone(), new Disk());
	}

	/** For tests: a disk that stops the program. */
	static List<Kept> keep(File plugins, File kept, boolean alone, Disk disk) {
		if (!alone || kept == null) {
			return Collections.emptyList();
		}
		return new KeptFiles(plugins, kept, disk).keep();
	}

	private List<Kept> keep() {
		List<Kept> all = new ArrayList<Kept>();
		List<Path> finished = new ArrayList<Path>();
		Path replaced = plugins.resolve(PluginExchange.REPLACED);
		// while there is a journal, the next start may have to move these folders back
		if (!Files.isDirectory(replaced) || Files.exists(plugins.resolve(PluginInstaller.ARRIVING).resolve(PluginExchange.JOURNAL))) {
			return all;
		}
		try {
			for (Path place : list(replaced)) {
				if (Files.isDirectory(place, LinkOption.NOFOLLOW_LINKS)) {
					try {
						keep(place, all);
						finished.add(place);
					} catch (IOException | JSONException e) { // one that can't be moved now doesn't stop the others
						Debug.println(KeptFiles.class, "Not finished, and tried again at the next start: " + place, e);
					}
				}
			}
			for (Path place : finished) { // only now: if the program is stopped before, nobody has told the user, and the next start does
				disk.delete(place.resolve(PLAN));
				disk.delete(place);
			}
		} catch (IOException e) {
			Debug.println(KeptFiles.class, "Not finished, and tried again at the next start: " + replaced, e);
		}
		return all;
	}

	/** Does all for one plug-in, but its plan stays. Whatever a stopped start has done already isn't there any more, so it is not done twice. */
	private void keep(Path place, List<Kept> all) throws IOException {
		Path files = place.resolve(PluginInstaller.FILES);
		Plan plan = new Plan(place.resolve(PLAN));
		List<Path> published = new ArrayList<Path>();
		if (Files.isDirectory(files)) {
			Map<String, String> note = readNote(place.resolve(PluginInstaller.NOTE), plan);
			if (note == null) {
				takeAll(files, place.resolve(TOGETHER), plan);
			} else {
				takeOwn(files, note, place.resolve(TOGETHER), plan, published);
			}
		}
		String plugin = place.getFileName().toString().replaceFirst("-[0-9a-f]{8}$", "");
		Path folder = bring(place, plugin, plan);
		if (folder != null) {
			all.add(new Kept(plugin, folder.toFile(), plan.whole, plan.files));
		}
		// the user's files are safe. The note goes after the files, because without it all that is left would be kept
		try {
			for (Path each : published) {
				disk.delete(each);
			}
			deleteEmptyFolders(files);
			disk.delete(place.resolve(PluginInstaller.NOTE));
		} catch (IOException e) {
			disk.delete(plan.file); // this start tells the user, so the next one doesn't need to
			throw e;
		}
	}

	/** What is to be kept of one plug-in, written down so that a stopped start isn't forgotten. */
	private final class Plan {

		private final Path file;
		private boolean whole;
		private final Set<String> files = new TreeSet<String>();
		/** the name in <code>kept</code>; null if it isn't chosen yet */
		private String to;
		/** how many folders the plug-in's ZIP had. Not written down: it is in the note */
		private int folders;

		private Plan(Path file) throws IOException {
			this.file = file;
			if (Files.exists(file)) {
				JSONObject text = new JSONObject(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
				whole = text.getBoolean("whole");
				for (Object each : text.getJSONArray("files")) {
					files.add(each.toString());
				}
				to = text.has("to") ? text.getString("to") : null;
			}
		}

		private void write() throws IOException {
			disk.write(file, new JSONObject().put("whole", whole).put("files", new JSONArray(files)).put("to", to).toString(1));
		}
	}

	/** @return the SHA-256 of each file as it was installed, by its name now; null if that isn't known */
	private static Map<String, String> readNote(Path note, Plan plan) {
		if (!Files.isRegularFile(note)) {
			return null;
		}
		try {
			JSONObject text = new JSONObject(new String(Files.readAllBytes(note), StandardCharsets.UTF_8));
			JSONObject folders = text.getJSONObject("folders"); // a folder can have got another name when it was installed
			JSONObject files = text.getJSONObject("files");
			Map<String, String> all = new HashMap<String, String>();
			for (String each : files.keySet()) {
				int slash = each.indexOf('/');
				String folder = each.substring(0, Math.max(slash, 0));
				if (folders.has(folder)) {
					all.put(folders.getString(folder) + each.substring(slash), files.getString(each));
				}
			}
			plan.folders = folders.length();
			return all;
		} catch (IOException | JSONException e) {
			Debug.println(KeptFiles.class, "Can't read " + note + ", so everything is kept", e);
			return null;
		}
	}

	private void takeAll(Path files, Path together, Plan plan) throws IOException {
		List<Path> all = list(files);
		if (all.isEmpty()) {
			return;
		}
		plan.whole = true;
		plan.write();
		if (all.size() == 1 && Files.isDirectory(all.get(0), LinkOption.NOFOLLOW_LINKS) && !Files.exists(together)) {
			disk.move(all.get(0), together);
			return;
		}
		Files.createDirectories(together);
		for (Path each : all) {
			disk.move(each, together.resolve(each.getFileName()));
		}
	}

	/** @param published gets the files that can be deleted */
	private void takeOwn(Path files, Map<String, String> note, Path together, Plan plan, List<Path> published) throws IOException {
		Set<String> moves = new LinkedHashSet<String>();
		List<String> same = new ArrayList<String>();
		Set<String> folders = note.keySet().stream().map(each -> each.substring(0, each.lastIndexOf('/'))).collect(Collectors.toSet());
		for (String each : listFiles(files)) {
			Path file = files.resolve(each);
			if (OF_THE_SYSTEM.contains(file.getFileName().toString()) || isSame(file, note.get(each))) {
				same.add(each);
			} else {
				plan.files.add(each);
				moves.add(getExample(each, folders));
			}
		}
		// a model of two files directly in examples, such as or.ubf and or.owl, only opens with both (#4072)
		Set<String> models = moves.stream().filter(KeptFiles::isDirectlyInExamples).map(KeptFiles::withoutSuffix).collect(Collectors.toSet());
		for (Iterator<String> all = same.iterator(); all.hasNext();) {
			String each = all.next();
			if (note.containsKey(each) && isDirectlyInExamples(each) && models.contains(withoutSuffix(each))) {
				moves.add(each);
				all.remove();
			}
		}
		if (!moves.isEmpty()) {
			plan.write(); // before the first move: a file that was moved isn't found again
		}
		for (String each : moves) {
			int slash = each.indexOf('/');
			// the name of the only folder says nothing that the name in kept doesn't say
			Path to = together.resolve(plan.folders == 1 && slash > 0 ? each.substring(slash + 1) : each);
			Files.createDirectories(to.getParent());
			disk.move(files.resolve(each), to);
		}
		for (String each : same) { // those that went with their example aren't here any more
			published.add(files.resolve(each));
		}
	}

	/**
	 * @param folders those that have a published file directly in them
	 * @return the whole example that a file belongs to, with everything below it. That is the topmost folder inside {@value #EXAMPLES} with
	 *         published files of its own: <code>examples/mebn</code> only groups the examples, and
	 *         <code>examples/mebn/LahoreBombing</code> is one. The file itself if it isn't in such a folder
	 */
	private static String getExample(String file, Set<String> folders) {
		List<String> parts = Arrays.asList(file.split("/"));
		int examples = parts.indexOf(EXAMPLES);
		for (int length = examples + 2; examples > 0 && length < parts.size(); length++) {
			String folder = String.join("/", parts.subList(0, length));
			if (folders.contains(folder)) {
				return folder;
			}
		}
		return file;
	}

	private static boolean isDirectlyInExamples(String file) {
		List<String> parts = Arrays.asList(file.split("/"));
		return parts.size() > 1 && parts.get(parts.size() - 2).equals(EXAMPLES);
	}

	/** @return the folder and the name up to the first dot */
	private static String withoutSuffix(String file) {
		int name = file.lastIndexOf('/') + 1;
		int dot = file.indexOf('.', name);
		return dot < 0 ? file : file.substring(0, dot);
	}

	private static boolean isSame(Path file, String published) {
		try {
			return published != null && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) && published.equals(sha256(file));
		} catch (IOException e) { // nobody can tell, so it is kept
			Debug.println(KeptFiles.class, "Can't read " + file, e);
			return false;
		}
	}

	/** @return where the files are in <code>kept</code>; null if there are none */
	private Path bring(Path place, String plugin, Plan plan) throws IOException {
		Path together = place.resolve(TOGETHER);
		boolean isHere = Files.exists(together);
		if (plan.to != null && Files.exists(kept.resolve(plan.to), LinkOption.NOFOLLOW_LINKS)) {
			// the last start was stopped after they had arrived, or somebody else has taken the name since
			if (!isHere) {
				return kept.resolve(plan.to);
			}
			if (isIn(together, kept.resolve(plan.to))) {
				deleteAll(together);
				return kept.resolve(plan.to);
			}
		}
		if (!isHere) {
			return null;
		}
		Files.createDirectories(kept);
		plan.to = plugin;
		for (int i = 2; Files.exists(kept.resolve(plan.to), LinkOption.NOFOLLOW_LINKS); i++) {
			plan.to = plugin + "-" + i;
		}
		plan.write();
		Path to = kept.resolve(plan.to);
		try {
			disk.move(together, to);
		} catch (AtomicMoveNotSupportedException e) { // the folder for plug-ins can be on another disk
			Path part = kept.resolve(PART + place.getFileName());
			deleteAll(part); // from a start that was stopped
			copyAll(together, part);
			disk.move(part, to);
			deleteAll(together);
		}
		return to;
	}

	/**
	 * Moves a whole folder to <code>kept</code>, also if that is on another disk. Nothing there is written over.
	 * @param name what it is called there; with <code>-2</code> after it if that is taken, then <code>-3</code>
	 * @return where it is now
	 */
	static Path bring(Path folder, Path kept, String name, Disk disk) throws IOException {
		Files.createDirectories(kept);
		Path to = kept.resolve(name);
		for (int i = 2; Files.exists(to, LinkOption.NOFOLLOW_LINKS); i++) {
			to = kept.resolve(name + "-" + i);
		}
		try {
			disk.move(folder, to);
		} catch (AtomicMoveNotSupportedException e) {
			KeptFiles files = new KeptFiles(folder.toFile(), kept.toFile(), disk);
			Path part = kept.resolve(PART + name);
			files.deleteAll(part); // from one that was stopped
			files.copyAll(folder, part);
			disk.move(part, to);
			files.deleteAll(folder);
		}
		return to;
	}

	/** Copies a folder, and compares the copy with it. */
	private void copyAll(Path from, Path to) throws IOException {
		Files.walkFileTree(from, new SimpleFileVisitor<Path>() {
			@Override
			public FileVisitResult preVisitDirectory(Path folder, BasicFileAttributes attributes) throws IOException {
				Files.createDirectory(to.resolve(from.relativize(folder)));
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
				disk.copy(file, to.resolve(from.relativize(file)));
				return FileVisitResult.CONTINUE;
			}
		});
		if (!isIn(from, to)) {
			throw new IOException(to + " isn't the same as " + from);
		}
	}

	/** @return whether every file of a folder is in the other one too, and the same */
	private static boolean isIn(Path folder, Path other) throws IOException {
		for (String each : listFiles(folder)) {
			Path one = folder.resolve(each);
			Path two = other.resolve(each);
			boolean isLink = Files.isSymbolicLink(one);
			if (isLink != Files.isSymbolicLink(two) || !Files.exists(two, LinkOption.NOFOLLOW_LINKS)
					|| !(isLink ? Files.readSymbolicLink(one).equals(Files.readSymbolicLink(two)) : sha256(one).equals(sha256(two)))) {
				return false;
			}
		}
		return true;
	}

	private void deleteAll(Path folder) throws IOException {
		if (Files.exists(folder)) {
			for (String each : listFiles(folder)) {
				disk.delete(folder.resolve(each));
			}
			deleteEmptyFolders(folder);
		}
	}

	/** Deletes no file. If one has come in the meantime, this fails, and the next start looks at it. */
	private void deleteEmptyFolders(Path folder) throws IOException {
		if (!Files.exists(folder)) {
			return;
		}
		List<Path> all = new ArrayList<Path>();
		Files.walkFileTree(folder, new SimpleFileVisitor<Path>() {
			@Override
			public FileVisitResult postVisitDirectory(Path each, IOException problem) {
				all.add(each);
				return FileVisitResult.CONTINUE;
			}
		});
		for (Path each : all) {
			disk.delete(each);
		}
	}

	/** @return the files in a folder and below it, with slashes. A link is a file here, wherever it points */
	private static List<String> listFiles(Path folder) throws IOException {
		List<String> all = new ArrayList<String>();
		Files.walkFileTree(folder, new SimpleFileVisitor<Path>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
				all.add(folder.relativize(file).toString().replace('\\', '/'));
				return FileVisitResult.CONTINUE;
			}
		});
		Collections.sort(all);
		return all;
	}

	private static List<Path> list(Path folder) throws IOException {
		List<Path> all = new ArrayList<Path>();
		try (DirectoryStream<Path> each = Files.newDirectoryStream(folder)) {
			each.forEach(all::add);
		}
		Collections.sort(all);
		return all;
	}

	static String sha256(Path file) throws IOException {
		MessageDigest digest = PluginDownload.sha256();
		byte[] buffer = new byte[1 << 16];
		try (InputStream in = Files.newInputStream(file)) {
			for (int count = in.read(buffer); count >= 0; count = in.read(buffer)) {
				digest.update(buffer, 0, count);
			}
		}
		return PluginDownload.hex(digest);
	}
}
