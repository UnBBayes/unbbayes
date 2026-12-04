package unbbayes.actions;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Which files a session may open and save (issue #486). In the editor and in a Java program
 * any file is allowed ({@link #unrestricted()}); a server such as the MCP server passes the
 * folders it was started with, and every path must then be inside one of them, after
 * symbolic links are resolved.
 */
public final class FileAccess {

	private final List<Path> roots;

	private FileAccess(List<Path> roots) {
		this.roots = roots;
	}

	/** Any file may be opened and saved. */
	public static FileAccess unrestricted() {
		return new FileAccess(null);
	}

	/**
	 * Only files inside {@code folders} (and their subfolders).
	 *
	 * @param folders existing folders; relative paths are resolved against the first
	 * @throws IOException if a folder does not exist
	 */
	public static FileAccess within(List<File> folders) throws IOException {
		List<Path> roots = new ArrayList<Path>();
		for (File folder : folders) {
			roots.add(folder.toPath().toRealPath());
		}
		return new FileAccess(Collections.unmodifiableList(roots));
	}

	/** True if any path is allowed. */
	public boolean isUnrestricted() {
		return roots == null;
	}

	/** The allowed folders; empty when unrestricted. */
	public List<Path> getRoots() {
		return roots == null ? Collections.<Path>emptyList() : roots;
	}

	/**
	 * Resolves {@code path} and checks it is allowed. A relative path is resolved against the
	 * first allowed folder (or the working directory when unrestricted).
	 *
	 * @param path      the path as the client gave it
	 * @param mustExist true to open a file, false to save one (then its folder must exist)
	 * @return the absolute, normalised file
	 * @throws ActionException {@link ActionException#PATH_NOT_ALLOWED} outside the folders,
	 *                         {@link ActionException#IO_ERROR} if it does not exist
	 */
	public File resolve(String path, boolean mustExist) throws ActionException {
		Path given = Paths.get(path);
		if (!given.isAbsolute() && roots != null && !roots.isEmpty()) {
			given = roots.get(0).resolve(given);
		}
		Path absolute = given.toAbsolutePath().normalize();
		// refuse paths outside the folders before looking at the file system, so the answer
		// does not tell whether a file exists outside them
		checkInside(path, absolute, false);
		Path real;
		try {
			// resolve symbolic links: of the file if it exists, else of its folder
			if (Files.exists(absolute)) {
				real = absolute.toRealPath();
			} else if (mustExist) {
				throw new ActionException(ActionException.IO_ERROR, "no such file: " + path);
			} else if (absolute.getParent() != null && Files.isDirectory(absolute.getParent())) {
				real = absolute.getParent().toRealPath().resolve(absolute.getFileName());
			} else {
				throw new ActionException(ActionException.IO_ERROR, "no such folder: " + absolute.getParent());
			}
		} catch (IOException e) {
			throw new ActionException(ActionException.IO_ERROR, "cannot resolve " + path + ": " + e.getMessage());
		}
		// and again after resolving symbolic links, which may point outside
		checkInside(path, real, true);
		return real.toFile();
	}

	/**
	 * Fails if {@code candidate} is outside every root. Before links are resolved, a root is
	 * also matched by its unresolved form's parent chain: {@code /tmp/x} and its real path
	 * {@code /private/tmp/x} on macOS both count.
	 */
	private void checkInside(String path, Path candidate, boolean resolved) throws ActionException {
		if (roots == null) {
			return;
		}
		for (Path root : roots) {
			if (candidate.startsWith(root)) {
				return;
			}
			if (!resolved) {
				// the candidate is not resolved yet: compare with the real path of its longest
				// existing ancestor, so a root given through a link still matches
				Path existing = candidate;
				while (existing != null && !Files.exists(existing)) {
					existing = existing.getParent();
				}
				try {
					if (existing != null && existing.toRealPath().resolve(existing.relativize(candidate)).startsWith(root)) {
						return;
					}
				} catch (IOException e) {
					// treated as outside
				}
			}
		}
		throw new ActionException(ActionException.PATH_NOT_ALLOWED, path + " is outside the folders this session may use",
				"Use a path inside " + roots + ".");
	}
}
