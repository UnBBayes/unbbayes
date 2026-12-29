package unbbayes.util.extension.install;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.util.Debug;
import unbbayes.util.extension.install.PluginDownload.Progress;
import unbbayes.util.extension.install.PluginInstallException.Kind;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * Downloads a plug-in, checks it and unpacks it, all below the folder {@value #ARRIVING} in the user's folder for plug-ins:
 *
 * <pre>
 * ~/.unbbayes/5/plugins/
 *     .arriving/
 *         a1b2-c3d4.part/                       while it works; deleted when something goes wrong
 *         ready/
 *             unbbayes.learning-2.0.0/     complete: it comes here in one step, at the very end
 *                 files/                   the folders from the ZIP, one for each plug-in
 *                 files.json               the plug-in, its version, and the SHA-256 of each file
 * </pre>
 *
 * UnBBayes looks for plug-ins only in the folders and files directly in <code>plugins</code>, and {@value #ARRIVING} has no
 * <code>plugin.xml</code>. So nothing here is taken for a plug-in, complete or not. The folder is inside <code>plugins</code>, and not
 * beside it, so that everything is on one disk and can be moved in one step.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginInstaller {

	static final String ARRIVING = ".arriving";
	static final String READY = "ready";
	static final String FILES = "files";
	static final String NOTE = "files.json";
	private static final String PART = ".part";
	private static final String OLD = ".old" + PART;

	/**
	 * Held while something in {@value #READY} is moved, or compared with what waits. The download of a window that was closed can still end
	 * while the next window works in the same folder.
	 */
	static final Object MOVES = new Object();

	private final Path arriving;
	private final PluginDownload download;
	private final PluginUnpacker unpacker;
	private final Disk disk;

	/** @param plugins the folder for the user's plug-ins, see {@link #getFolder(int)}. It is made when it is needed */
	public PluginInstaller(File plugins) {
		this(plugins, new PluginDownload(), new PluginUnpacker(), new Disk());
	}

	/** For tests: with a server on this computer, small limits, a full disk, or a file that is in use. */
	PluginInstaller(File plugins, PluginDownload download, PluginUnpacker unpacker, Disk disk) {
		this.arriving = plugins.toPath().toAbsolutePath().normalize().resolve(ARRIVING);
		this.download = download;
		this.unpacker = unpacker;
		this.disk = disk;
	}

	/**
	 * Each major version of UnBBayes has its own folder, so that an update here takes nothing away from UnBBayes 4, which uses
	 * <code>~/.unbbayes/plugins</code>. Only a folder chosen with {@value UnBBayesPluginContextHolder#USER_PLUGINS_PROPERTY} is used
	 * as it is.
	 * @param major the major version of the UnBBayes that is running
	 * @return <code>~/.unbbayes/5/plugins</code> for UnBBayes 5; null if the home folder is unknown. It may not exist yet
	 */
	public static File getFolder(int major) {
		String chosen = System.getProperty(UnBBayesPluginContextHolder.USER_PLUGINS_PROPERTY);
		if (chosen != null && !chosen.trim().isEmpty()) {
			return new File(chosen.trim());
		}
		String home = System.getProperty("user.home");
		return home == null ? null : new File(new File(new File(home, ".unbbayes"), String.valueOf(major)), "plugins");
	}

	/**
	 * Gets a plug-in ready. The installed ones stay as they are. It takes as long as the download, so don't call it on the interface
	 * thread, and not twice at once for the same plug-in: one of the two is complete then, and the other can fail.
	 * @param progress hears about the download, on this thread; null if nobody wants to know
	 * @return the folder in {@value #READY}. If the same version was ready before, the new one takes its place
	 * @throws PluginInstallException if it isn't ready. Then nothing of it is left, and what was ready before still is
	 */
	public File prepare(PluginRelease release, Progress progress) throws PluginInstallException {
		download.check(release); // before there is any folder
		if (Files.exists(arriving.resolve(PluginExchange.JOURNAL))) { // its moves are told by what is where, also in READY
			throw new PluginInstallException(Kind.RESTART_FIRST, release + ": the next start has to finish the last changes first");
		}
		Path part = null;
		try {
			Files.createDirectories(arriving);
			synchronized (MOVES) {
				deleteLeftovers();
			}
			part = Files.createDirectory(arriving.resolve(UUID.randomUUID() + PART));
			Path zip = part.resolve("download");
			try (OutputStream out = unpacker.create(zip)) {
				download.download(release, out, progress);
			}
			Path files = Files.createDirectory(part.resolve(FILES));
			Map<String, String> unpacked = unpacker.unpack(zip, files);
			Files.delete(zip);
			writeNote(part.resolve(NOTE), release, unpacked);
			Path ready = Files.createDirectories(arriving.resolve(READY)).resolve(release.getName() + "-" + release.getVersion());
			Path old = part.resolveSibling(part.getFileName() + OLD);
			synchronized (MOVES) {
				// canceled after its last byte: somebody else can be getting the same plug-in ready by now
				if (progress != null && !progress.update(release.getSize(), release.getSize())) {
					throw new PluginInstallException(Kind.CANCELED, release + ": canceled after the download");
				}
				if (Files.exists(ready)) {
					disk.move(ready, old); // in one step, so that it is never half of one
				}
				try {
					disk.move(part, ready);
				} catch (IOException e) {
					putBack(old, ready, e);
					throw e;
				}
			}
			deleteQuietly(old);
			return ready.toFile();
		} catch (PluginInstallException e) {
			throw e;
		} catch (IOException e) {
			throw new PluginInstallException(Kind.NOT_SAVED, release + " isn't saved in " + arriving.getParent() + ": " + e, e);
		} finally {
			if (part != null) {
				deleteQuietly(part); // it isn't there any more if all went well
			}
		}
	}

	/** @param problem hears about it if that fails too */
	private void putBack(Path old, Path ready, IOException problem) {
		if (Files.exists(old)) {
			try {
				disk.move(old, ready);
			} catch (IOException e) {
				problem.addSuppressed(e);
			}
		}
	}

	/**
	 * A version that was ready is moved away just before a new download takes its place. If the program was stopped between these two
	 * moves, or a file was in use at both, it is still there under another name. This moves it back.
	 * @return those that can't be moved back now. They must not be deleted: nothing else is left of what was ready
	 */
	static Set<Path> putBackWhatWasReady(Path arriving, Disk disk) {
		Set<Path> left = new HashSet<Path>();
		if (!Files.isDirectory(arriving) || Files.exists(arriving.resolve(PluginExchange.JOURNAL))) { // its moves are told by what is where
			return left;
		}
		try (DirectoryStream<Path> all = Files.newDirectoryStream(arriving, "*" + OLD)) {
			for (Path old : all) {
				try {
					JSONObject note = new JSONObject(new String(Files.readAllBytes(old.resolve(NOTE)), StandardCharsets.UTF_8));
					Path ready = Files.createDirectories(arriving.resolve(READY)).resolve(note.getString("name") + "-" + note.getString("version"));
					if (!Files.exists(ready)) { // otherwise the new one came, and this one is a leftover
						left.add(old);
						disk.move(old, ready);
						left.remove(old);
					}
				} catch (IOException | JSONException e) { // without its note, it isn't complete
					Debug.println(PluginInstaller.class, "Not moved back: " + old, e);
				}
			}
		} catch (IOException | DirectoryIteratorException e) {
			Debug.println(PluginInstaller.class, "Can't look for what was ready in " + arriving, e);
		}
		return left;
	}

	/** With this note, a file that the user added or changed later can be told from those that came with the plug-in. */
	private void writeNote(Path note, PluginRelease release, Map<String, String> files) throws IOException {
		JSONObject text = new JSONObject().put("format", 1).put("name", release.getName()).put("version", release.getVersion())
				.put("sha256", release.getSha256()).put("files", new JSONObject(files));
		try (OutputStream out = unpacker.create(note)) {
			out.write(text.toString(1).getBytes(StandardCharsets.UTF_8));
		}
	}

	/** What a program left that was stopped in the middle. Another UnBBayes may be working on a younger one. */
	private void deleteLeftovers() throws IOException {
		Set<Path> kept = putBackWhatWasReady(arriving, disk);
		long yesterday = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1);
		try (DirectoryStream<Path> parts = Files.newDirectoryStream(arriving, "*" + PART)) {
			for (Path each : parts) {
				if (!kept.contains(each) && Files.getLastModifiedTime(each).toMillis() < yesterday) {
					deleteQuietly(each);
				}
			}
		}
	}

	/** On Windows, a virus scanner can hold a file for a moment. What stays isn't taken for a plug-in, and goes another day. */
	static void deleteQuietly(Path folder) {
		if (!Files.exists(folder)) {
			return;
		}
		try {
			Files.walkFileTree(folder, new SimpleFileVisitor<Path>() {
				@Override
				public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
					Files.delete(file);
					return FileVisitResult.CONTINUE;
				}

				@Override
				public FileVisitResult postVisitDirectory(Path each, IOException problem) throws IOException {
					Files.delete(each);
					return FileVisitResult.CONTINUE;
				}
			});
		} catch (IOException e) {
			Debug.println(PluginInstaller.class, "Could not delete " + folder, e);
		}
	}
}
