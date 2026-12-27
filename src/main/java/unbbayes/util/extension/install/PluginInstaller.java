package unbbayes.util.extension.install;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Map;
import java.util.concurrent.TimeUnit;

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
 *         1234567.part/                    while it works; deleted when something goes wrong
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

	private final Path arriving;
	private final PluginDownload download;
	private final PluginUnpacker unpacker;

	/** @param plugins the folder for the user's plug-ins, see {@link #getFolder(int)}. It is made when it is needed */
	public PluginInstaller(File plugins) {
		this(plugins, new PluginDownload(), new PluginUnpacker());
	}

	/** For tests: with a server on this computer, small limits or a full disk. */
	PluginInstaller(File plugins, PluginDownload download, PluginUnpacker unpacker) {
		this.arriving = plugins.toPath().toAbsolutePath().normalize().resolve(ARRIVING);
		this.download = download;
		this.unpacker = unpacker;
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
	 * thread.
	 * @param progress hears about the download, on this thread; null if nobody wants to know
	 * @return the folder in {@value #READY}. If the same version was ready before, the new one takes its place
	 * @throws PluginInstallException if it isn't ready. Then nothing of it is left
	 */
	public File prepare(PluginRelease release, Progress progress) throws PluginInstallException {
		download.check(release); // before there is any folder
		Path part = null;
		try {
			Files.createDirectories(arriving);
			deleteLeftovers();
			part = Files.createTempDirectory(arriving, "").toAbsolutePath();
			part = Files.move(part, part.resolveSibling(part.getFileName() + PART));
			Path zip = part.resolve("download");
			try (OutputStream out = unpacker.create(zip)) {
				download.download(release, out, progress);
			}
			Path files = Files.createDirectory(part.resolve(FILES));
			Map<String, String> unpacked = unpacker.unpack(zip, files);
			Files.delete(zip);
			writeNote(part.resolve(NOTE), release, unpacked);
			Path ready = Files.createDirectories(arriving.resolve(READY)).resolve(release.getName() + "-" + release.getVersion());
			if (Files.exists(ready)) {
				Files.move(ready, part.resolveSibling(part.getFileName() + ".old" + PART)); // in one step, so that it is never half of one
			}
			Files.move(part, ready, StandardCopyOption.ATOMIC_MOVE);
			deleteQuietly(part.resolveSibling(part.getFileName() + ".old" + PART));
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
		long yesterday = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1);
		try (DirectoryStream<Path> parts = Files.newDirectoryStream(arriving, "*" + PART)) {
			for (Path each : parts) {
				if (Files.getLastModifiedTime(each).toMillis() < yesterday) {
					deleteQuietly(each);
				}
			}
		}
	}

	/** On Windows, a virus scanner can hold a file for a moment. What stays isn't taken for a plug-in, and goes another day. */
	private static void deleteQuietly(Path folder) {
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
