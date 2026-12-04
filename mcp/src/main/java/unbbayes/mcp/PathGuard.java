package unbbayes.mcp;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * Allows only regular files inside the --root folders (rule 6 of #138).
 * <br/><br/>
 * The path is checked twice: first as written (normalised, so that {@code ..} cannot leave a root
 * and nothing about files outside the roots is revealed, not even whether they exist), then with
 * symbolic links resolved, so that a link inside a root cannot point outside it.
 */
public final class PathGuard {

	private final List<Path> roots;

	/** @param roots real paths of existing folders */
	public PathGuard(List<Path> roots) {
		if (roots == null || roots.isEmpty()) {
			throw new IllegalArgumentException("at least one root is required");
		}
		this.roots = roots;
	}

	/**
	 * @param path absolute, or relative to the first root
	 * @return the real path of an existing regular file inside a root
	 */
	public Path check(String path) throws ToolException {
		if (path == null || path.trim().isEmpty()) {
			throw new ToolException(ToolException.INVALID_ARGUMENTS, "path is empty");
		}
		Path candidate;
		try {
			candidate = Paths.get(path);
		} catch (InvalidPathException e) {
			throw new ToolException(ToolException.INVALID_ARGUMENTS, "not a valid path: " + e.getMessage());
		}
		if (!candidate.isAbsolute()) {
			candidate = roots.get(0).resolve(candidate);
		}
		candidate = candidate.toAbsolutePath().normalize();
		if (!insideRoot(candidate)) {
			throw notAllowed(path);
		}
		if (!Files.exists(candidate, LinkOption.NOFOLLOW_LINKS) && !Files.exists(candidate)) {
			throw new ToolException(ToolException.FILE_NOT_FOUND, "no such file: " + path);
		}
		Path real;
		try {
			real = candidate.toRealPath();
		} catch (IOException e) {
			throw new ToolException(ToolException.FILE_NOT_FOUND, "cannot open " + path + ": " + e.getMessage());
		}
		if (!insideRoot(real)) {
			// a symbolic link that leaves the allowed folders
			throw notAllowed(path);
		}
		if (!Files.isRegularFile(real)) {
			throw new ToolException(ToolException.FILE_NOT_FOUND, "not a regular file: " + path);
		}
		return real;
	}

	private boolean insideRoot(Path path) {
		for (Path root : roots) {
			// Path.startsWith compares whole name elements: /data/a does not contain /data/ab
			if (path.startsWith(root)) {
				return true;
			}
		}
		return false;
	}

	private ToolException notAllowed(String path) {
		return new ToolException(ToolException.PATH_NOT_ALLOWED,
				"path is outside the allowed folders: " + path + " (allowed: " + roots + ")");
	}
}
