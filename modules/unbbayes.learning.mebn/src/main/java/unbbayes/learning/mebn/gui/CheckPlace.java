package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Where one {@link TablesCheck} lets the program write (#3019): a folder of its own beside the user's choices. {@code check-data} writes a copy there of
 * every row that would be used, which is removed as soon as it ends. What it found about the tables, with their first rows and the rows left out, stays
 * for the page. Only the user can read the folder, and it is removed with the page, or when UnBBayes ends. After a crash it stays until tables
 * are opened again: a lock says whether a folder is still in use, also by another UnBBayes. The questions of {@link AskCommand} have such folders
 * too, at a place of their own (#3994).
 */
final class CheckPlace {

	private static final String PREFIX = "now-", LOCK = "in-use";
	/** Those of this UnBBayes. Their lock files must not be opened again: on macOS and Linux, closing the second channel would free the lock. */
	private static final Set<File> MINE = Collections.synchronizedSet(new HashSet<File>());

	private final File dir;
	private final FileChannel channel;

	private CheckPlace(File dir, FileChannel channel) {
		this.dir = dir;
		this.channel = channel;
	}

	/**
	 * Makes a place that is in use until it is {@link #remove removed}.
	 *
	 * @param places where UnBBayes keeps what it knows about all sources; only the user can read it from now on
	 * @param home the part of it for one source
	 */
	static CheckPlace make(File places, File home) throws IOException {
		Files.createDirectories(places.toPath());
		forTheUserAlone(places);
		for (int tries = 0;; tries++) {
			File dir = new File(home, PREFIX + UUID.randomUUID().toString().substring(0, 8));
			Files.createDirectories(dir.toPath());
			FileChannel channel = null;
			boolean mine = false;
			MINE.add(dir);
			try {
				channel = FileChannel.open(new File(dir, LOCK).toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
				mine = channel.tryLock() != null && new File(dir, LOCK).exists(); // another UnBBayes that cleans up can come first
				if (mine) {
					return new CheckPlace(dir, channel);
				}
			} catch (IOException e) {
				if (tries > 5) {
					throw e;
				}
			} finally {
				if (!mine) {
					MINE.remove(dir);
					if (channel != null) {
						channel.close();
					}
				}
			}
			if (tries > 5) {
				throw new IOException(dir + " can't be locked");
			}
		}
	}

	private static void forTheUserAlone(File dir) throws IOException {
		if (Files.getFileStore(dir.toPath()).supportsFileAttributeView("posix")) { // not on Windows, where a user's folder is closed to others
			Files.setPosixFilePermissions(dir.toPath(), PosixFilePermissions.fromString("rwx------"));
		}
	}

	File getDir() {
		return dir;
	}

	File file(String name) {
		return new File(dir, name);
	}

	/** Removes the folder. The program that writes in it must have ended. */
	void remove() throws IOException {
		try {
			empty(dir);
		} finally {
			channel.close(); // and with it the lock: Windows doesn't remove an open file
			MINE.remove(dir);
		}
		remove(dir);
	}

	/** Removes what is in the folder but the lock: one without a lock then never holds data. */
	private static void empty(File dir) throws IOException {
		for (File f : list(dir)) {
			if (!f.getName().equals(LOCK)) {
				remove(f);
			}
		}
	}

	/** Removes what checks have left that didn't get to do it: their UnBBayes was killed. One that can't be removed doesn't keep the others. */
	static void sweep(File places) {
		for (File home : list(places)) {
			for (File dir : list(home)) {
				try {
					if (dir.getName().startsWith(PREFIX) && !MINE.contains(dir) && new File(dir, LOCK).exists() && emptied(dir)) {
						remove(dir);
					}
				} catch (IOException e) {
					e.printStackTrace(); // the next sweep tries again
				}
			}
		}
	}

	/** @return whether no other UnBBayes uses the folder, and it was emptied */
	private static boolean emptied(File dir) throws IOException {
		try (FileChannel channel = FileChannel.open(new File(dir, LOCK).toPath(), StandardOpenOption.WRITE)) {
			if (channel.tryLock() == null) {
				return false;
			}
			empty(dir);
			return true;
		}
	}

	private static File[] list(File dir) {
		File[] inside = Files.isSymbolicLink(dir.toPath()) ? null : dir.listFiles();
		return inside == null ? new File[0] : inside;
	}

	/** Removes a folder of these classes' own. A link in it is removed, and what it leads to is left alone. */
	static void remove(File dir) throws IOException {
		if (!Files.exists(dir.toPath(), LinkOption.NOFOLLOW_LINKS)) {
			return;
		}
		Files.walkFileTree(dir.toPath(), new SimpleFileVisitor<Path>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
				Files.delete(file);
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult postVisitDirectory(Path d, IOException e) throws IOException {
				if (e != null) {
					throw e;
				}
				Files.delete(d);
				return FileVisitResult.CONTINUE;
			}
		});
	}
}
