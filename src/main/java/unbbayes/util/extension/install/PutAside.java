package unbbayes.util.extension.install;

import java.io.File;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.java.plugin.registry.Version;

/**
 * <i>Put them aside and restart</i>: the way out when what the last start wrote down can't be read (#4070).
 * <p>
 * Which changes had begun stands only in the file that can't be read, so this doesn't guess. What waited goes to
 * <code>kept/{@value #NAME}</code>. If no copy of a plug-in is left, its newest old copy comes back. Nothing else is moved, and <b>nothing is
 * deleted</b>. So one that was just removed can come back, and can be removed again.
 * <p>
 * It only moves folders that aren't in place, so none of them is in use. When it is stopped in the middle, the files that can't be read are
 * still there, and it can be done again.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PutAside {

	/** The name of the folder in <code>kept</code>. */
	static final String NAME = "not-changed";

	private final Path plugins;
	private final Path arriving;
	private final Path kept;
	private final Collection<PluginCopy> others;
	private final Disk disk;

	private PutAside(File plugins, Collection<PluginCopy> others, File kept, Disk disk) {
		this.plugins = plugins.toPath().toAbsolutePath().normalize();
		this.arriving = this.plugins.resolve(PluginInstaller.ARRIVING);
		this.kept = kept.toPath().toAbsolutePath().normalize();
		this.others = others;
		this.disk = disk;
	}

	/**
	 * Call it only if this UnBBayes {@linkplain PluginFolderLock#mayChange() may change} plug-ins, and restart then.
	 * @param plugins the folder for the user's plug-ins
	 * @param others the plug-ins in the other folders that UnBBayes loads
	 * @param kept see {@link KeptFiles#getFolder()}
	 * @return where it is now what waited; null if everything could be read, and nothing was done
	 * @throws IOException if a file couldn't be moved. It can be done again
	 */
	public static File run(File plugins, Collection<PluginCopy> others, File kept) throws IOException {
		return run(plugins, others, kept, new Disk());
	}

	/** For tests: a disk that stops the program. */
	static File run(File plugins, Collection<PluginCopy> others, File kept, Disk disk) throws IOException {
		PluginExchange.Trouble trouble = PluginExchange.getTrouble(plugins);
		if (trouble == null || trouble.isReadable()) {
			return null;
		}
		synchronized (PluginInstaller.MOVES) {
			return new PutAside(plugins, others, kept, disk).run();
		}
	}

	private File run() throws IOException {
		Path aside = Files.createDirectories(arriving.resolve(NAME));
		if (!takeBackWhatIsKnown(aside)) {
			bringBackWhatIsGone();
		}
		for (Path each : list(arriving)) {
			String name = each.getFileName().toString();
			if (!name.equals(NAME) && !name.equals(PluginFolderLock.FILE) && !name.equals(WaitingChanges.CHANGES) && !name.equals(PluginExchange.JOURNAL)) {
				disk.move(each, aside.resolve(name));
			}
		}
		// what can't be read says that something is wrong, so it stays until everything else is done. A journal that could be read is gone by now
		Path[] unreadable = { arriving.resolve(WaitingChanges.CHANGES), arriving.resolve(PluginExchange.JOURNAL) };
		for (Path each : unreadable) {
			if (Files.exists(each)) {
				disk.delete(aside.resolve(each.getFileName())); // from one that was stopped
				disk.copy(each, aside.resolve(each.getFileName()));
			}
		}
		Path to = KeptFiles.bring(aside, kept, NAME, disk);
		for (Path each : unreadable) {
			disk.delete(each);
		}
		return to.toFile();
	}

	/**
	 * Only one of the two files may be damaged. If the journal can be read, or if there is none because nothing had begun, nobody has to look
	 * for what is missing.
	 * @param aside gets a copy of the journal
	 * @return false if there is a journal that can't be read
	 */
	private boolean takeBackWhatIsKnown(Path aside) throws IOException {
		Path file = arriving.resolve(PluginExchange.JOURNAL);
		if (!Files.exists(file)) {
			return true;
		}
		PluginExchange.Journal journal;
		try {
			journal = new PluginExchange.Journal(plugins);
		} catch (IOException e) {
			return false;
		}
		Path copy = aside.resolve(PluginExchange.JOURNAL);
		disk.delete(copy); // from one that was stopped
		disk.copy(file, copy);
		if (!journal.done) {
			PluginExchange.takeBack(journal.moves, disk);
		}
		// it must not be used again after "ready" is moved. The other file can't be read, so this can still be done again
		disk.delete(file);
		return true;
	}

	/** One plug-in in a folder that was moved away. */
	private static final class Old {

		private final Path place;
		private final String folder;
		private final Version version;

		private Old(Path place, String folder, Version version) {
			this.place = place;
			this.folder = folder;
			this.version = version;
		}
	}

	private void bringBackWhatIsGone() throws IOException {
		Path replaced = plugins.resolve(PluginExchange.REPLACED);
		if (!Files.isDirectory(replaced)) {
			return;
		}
		Set<String> there = new HashSet<String>();
		others.forEach(each -> there.addAll(each.getContains().keySet()));
		PluginCopy.readUserFolder(plugins.toFile()).forEach(each -> there.addAll(each.getContains().keySet()));
		Map<String, Old> newest = new LinkedHashMap<String, Old>();
		for (Path place : list(replaced)) {
			for (PluginCopy each : PluginCopy.readOtherFolder(place.resolve(PluginInstaller.FILES).toFile())) {
				each.getContains().forEach((id, version) -> {
					Old before = newest.get(id);
					if (!there.contains(id) && (before == null || version.compareTo(before.version) > 0)) {
						newest.put(id, new Old(place, each.getFolders().get(0), version));
					}
				});
			}
		}
		Map<Path, Set<String>> back = new LinkedHashMap<Path, Set<String>>();
		newest.values().forEach(each -> back.computeIfAbsent(each.place, one -> new HashSet<String>()).add(each.folder));
		for (Path place : back.keySet()) { // the notes first: one without its folders counts for nothing, and folders without it are added by hand
			Path note = place.resolve(PluginInstaller.NOTE);
			Path to = Files.exists(note) && list(place.resolve(PluginInstaller.FILES)).stream()
					.allMatch(each -> back.get(place).contains(each.getFileName().toString())) ? getPlaceOf(note) : null;
			if (to != null && !Files.exists(to)) {
				Files.createDirectories(to.getParent());
				disk.move(note, to);
			}
		}
		for (Old each : newest.values()) {
			disk.move(each.place.resolve(PluginInstaller.FILES).resolve(each.folder),
					PluginExchange.getFreePlace(plugins, each.folder, Collections.<Path>emptySet(), Collections.<Path>emptySet()));
		}
	}

	/** @return where a note belongs, by the name in it; null if it can't be read, and then its plug-in counts as added by hand */
	private Path getPlaceOf(Path note) {
		String name = PluginCopy.getNameIn(note);
		return name == null ? null : plugins.resolve(PluginCopy.INSTALLED).resolve(name + ".json");
	}

	private static List<Path> list(Path folder) throws IOException {
		List<Path> all = new ArrayList<Path>();
		if (Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) {
			try (DirectoryStream<Path> each = Files.newDirectoryStream(folder)) {
				each.forEach(all::add);
			}
			Collections.sort(all);
		}
		return all;
	}
}
