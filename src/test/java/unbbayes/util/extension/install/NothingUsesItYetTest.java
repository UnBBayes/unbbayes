package unbbayes.util.extension.install;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Test;

/**
 * Today's program can't notice this package: nothing in it names the package (#4066, the Uber TL's ruling in #1788). <b>Delete this test
 * with the pull request that uses the package first,</b> part 6 of the plug-in manager.
 */
public class NothingUsesItYetTest {

	private static final String PACKAGE = "unbbayes.util.extension.install";

	@Test
	public void nothingNamesThePackage() throws Exception {
		Path classes = Paths.get(PluginInstaller.class.getProtectionDomain().getCodeSource().getLocation().toURI());
		Path own = classes.resolve(PACKAGE.replace('.', '/'));
		assertTrue("the classes of UnBBayes are in a folder", Files.isDirectory(own));
		try (Stream<Path> all = Files.walk(classes)) {
			List<Path> files = all.filter(each -> Files.isRegularFile(each) && !each.startsWith(own)).collect(Collectors.toList());
			assertTrue("all of UnBBayes", files.size() > 1000);
			assertEquals(Collections.emptyList(), files.stream().filter(NothingUsesItYetTest::isNamedIn).collect(Collectors.toList()));
		}
		try (Stream<Path> ownFiles = Files.list(own)) {
			assertTrue("it would be found", ownFiles.anyMatch(NothingUsesItYetTest::isNamedIn));
		}
	}

	/** A class names another one with slashes; a text, such as a plugin.xml or the name for a reflection, with dots. */
	private static boolean isNamedIn(Path file) {
		try {
			String text = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1);
			return text.contains(PACKAGE) || text.contains(PACKAGE.replace('.', '/'));
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
