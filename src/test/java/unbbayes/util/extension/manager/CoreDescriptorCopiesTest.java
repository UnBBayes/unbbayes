package unbbayes.util.extension.manager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * Issue #2310: the modules keep a copy of the core's descriptor at {@code modules/<module>/plugins/unbbayes.core/plugin.xml}.
 * Each module's IDE launcher ({@code src/test/java/UnBBayesMainDelegator}) starts UnBBayes with the module folder as
 * working directory, so JPF reads that module's {@code plugins} folder, and a plug-in that imports the core needs
 * the core's descriptor there. The copies are read by nothing else: the plug-in ZIPs ({@code dist.xml}) take only the
 * module's own plug-in, the descriptor check ({@code PluginDescriptorCheck}) and {@code tools/release/set_versions.py}
 * leave them alone.
 * <p>
 * They were old snapshots (they lacked the {@code resourceBundle} parameter of #645, so a module's translated panel was
 * silently not offered in a launcher run; #1037). This test keeps them from drifting again: a copy equals the
 * core's descriptor in everything but the root {@code version} attribute, which each copy pins on purpose (#475), and
 * the line endings. To fix a failure, copy the core's descriptor over the copy and put the copy's version back.
 */
public class CoreDescriptorCopiesTest {

	private static final File CORE = new File("plugins/unbbayes.core/plugin.xml");

	/** The root element's {@code version="..."}, the one thing a copy may differ in. */
	private static final Pattern VERSION = Pattern.compile("(<plugin [^>]*?\\bversion=\")[^\"]*(\")");

	private static String normalised(Path file) throws IOException {
		String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8).replace("\r\n", "\n");
		return VERSION.matcher(text).replaceFirst("$1*$2");
	}

	private static List<Path> copies() throws IOException {
		final List<Path> found = new ArrayList<Path>();
		Files.walkFileTree(new File("modules").toPath(), new SimpleFileVisitor<Path>() {
			@Override
			public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
				String name = dir.getFileName().toString();
				// build output and vendored copies are not the repository's own files
				return name.equals("target") || name.equals("mvn_lib") || name.equals("node_modules")
						? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
				if (file.endsWith("plugins/unbbayes.core/plugin.xml")) {
					found.add(file);
				}
				return FileVisitResult.CONTINUE;
			}
		});
		Collections.sort(found);
		return found;
	}

	@Test
	public void everyModuleCopyOfTheCoreDescriptorEqualsTheCoreDescriptor() throws IOException {
		String core = normalised(CORE.toPath());
		List<Path> copies = copies();
		// the walk really finds them: 34 on the day of the fix
		assertTrue("copies found: " + copies.size(), copies.size() >= 30);
		List<String> stale = new ArrayList<String>();
		for (Path copy : copies) {
			if (!core.equals(normalised(copy))) {
				stale.add(copy.toString());
			}
		}
		assertEquals("copies that differ from " + CORE + " (apart from version and line endings); copy the core's "
				+ "descriptor over each and keep the copy's own version", new ArrayList<String>(), stale);
	}

	/** The comparison is not vacuous: a copy missing a declaration is told apart from the core. */
	@Test
	public void aCopyMissingTheResourceBundleParameterDiffers() throws IOException {
		String core = normalised(CORE.toPath());
		assertTrue(core.contains("<parameter-def id=\"resourceBundle\""));
		assertTrue(!core.equals(core.replace("<parameter-def id=\"resourceBundle\" multiplicity=\"none-or-one\" />", "")));
	}
}
