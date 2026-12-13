package unbbayes.build;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Test;

/**
 * Checks the {@code examples/} folder that {@code dist.xml} copies, file for file, into the plug-in ZIP (#709).
 * <p>
 * A user who unzips the plug-in should see, in each example folder, which file to open and nothing they
 * should not open. Before #709 the folder shipped an {@code MDA/old/} backup, a byte-identical copy of the
 * SPL model under {@code requirements/} whose import did not resolve there (it took 17 minutes to open),
 * and a {@code catalog-v001.xml} that mapped only a path on its author's {@code E:} drive.
 * <p>
 * The test reads files only; loading every model takes minutes and is left to the tutorial tests
 * ({@code Prowl2ProtegePageTest} opens VehicleIdentification).
 */
public class ShippedExamplesTest {

	/** The examples folder, from the module folder (Surefire's working directory). */
	private static final File EXAMPLES = new File("examples");

	/** A .ubf names its ontology on a line such as {@code PrOwl="VehicleIdentification.owl"}. */
	private static final Pattern PROWL_LINE = Pattern.compile("^PrOwl=\"([^\"]+)\"", Pattern.MULTILINE);

	/** A catalog entry maps an IRI to a file next to the catalog: {@code uri="unbbayes.owl"}. */
	private static final Pattern CATALOG_URI = Pattern.compile("<uri [^>]*\\buri=\"([^\"]+)\"");

	/** A README says which model to open: {@code Open VehicleIdentification.ubf in UnBBayes.} */
	private static final Pattern OPEN_LINE = Pattern.compile("^Open (.+\\.ubf) in UnBBayes\\.", Pattern.MULTILINE);

	/** No backup folders ship: a user cannot tell them from the models. */
	@Test
	public void noOldFolders() throws IOException {
		List<String> old = files(EXAMPLES.toPath(), Files::isDirectory).stream()
				.filter(p -> p.getFileName().toString().equalsIgnoreCase("old"))
				.map(Path::toString).collect(Collectors.toList());
		assertEquals("Backup folders in examples/", new ArrayList<String>(), old);
	}

	/** The top README exists and names every example folder, so the list cannot fall behind. */
	@Test
	public void topReadmeListsEveryFolder() throws IOException {
		String readme = read(new File(EXAMPLES, "README.txt").toPath());
		for (File folder : exampleFolders()) {
			assertTrue("examples/README.txt does not list " + folder.getName(),
					readme.contains("- " + folder.getName() + ":"));
		}
	}

	/**
	 * Every example folder has a README. A folder with models names each of its .ubf files on an
	 * "Open X.ubf in UnBBayes." line, and every file it names exists.
	 */
	@Test
	public void eachFolderSaysWhichFileToOpen() throws IOException {
		for (File folder : exampleFolders()) {
			File readmeFile = new File(folder, "README.txt");
			assertTrue("Missing " + readmeFile, readmeFile.isFile());
			String readme = read(readmeFile.toPath());

			// the .ubf files the README tells the user to open
			List<String> named = new ArrayList<String>();
			Matcher open = OPEN_LINE.matcher(readme);
			while (open.find()) {
				named.add(open.group(1));
				assertTrue(readmeFile + " names a missing file: " + open.group(1),
						new File(folder, open.group(1)).isFile());
			}

			// the .ubf files the folder holds, at any depth, by path from the folder
			for (Path ubf : files(folder.toPath(), p -> p.toString().endsWith(".ubf"))) {
				String relative = folder.toPath().relativize(ubf).toString().replace(File.separatorChar, '/');
				assertTrue(readmeFile + " does not say to open " + relative, named.contains(relative));
			}
		}
	}

	/** Each .ubf reads the ontology named on its PrOwl line from its own folder. */
	@Test
	public void eachModelFindsItsOntology() throws IOException {
		for (Path ubf : files(EXAMPLES.toPath(), p -> p.toString().endsWith(".ubf"))) {
			Matcher prowl = PROWL_LINE.matcher(read(ubf));
			assertTrue("No PrOwl line in " + ubf, prowl.find());
			assertTrue(ubf + " reads a missing " + prowl.group(1),
					ubf.resolveSibling(prowl.group(1)).toFile().isFile());
		}
	}

	/** Every file a catalog-v001.xml maps to is shipped next to it: a catalog is kept only where it resolves imports. */
	@Test
	public void eachCatalogEntryResolves() throws IOException {
		for (Path catalog : files(EXAMPLES.toPath(), p -> p.getFileName().toString().equals("catalog-v001.xml"))) {
			Matcher uri = CATALOG_URI.matcher(read(catalog));
			while (uri.find()) {
				assertTrue(catalog + " maps to a missing " + uri.group(1),
						catalog.resolveSibling(uri.group(1)).toFile().isFile());
			}
		}
	}

	/** No model ships twice: two byte-identical .ubf files in different folders are one model and a stale copy. */
	@Test
	public void noDuplicateModels() throws IOException {
		Map<String, Path> byContent = new HashMap<String, Path>();
		for (Path ubf : files(EXAMPLES.toPath(), p -> p.toString().endsWith(".ubf"))) {
			String content = read(ubf);
			Path earlier = byContent.put(content, ubf);
			assertTrue(ubf + " is a copy of " + earlier, earlier == null);
		}
	}

	/** @return the folders directly under examples/, sorted by name */
	private static List<File> exampleFolders() {
		File[] folders = EXAMPLES.listFiles(File::isDirectory);
		assertTrue("Missing " + EXAMPLES.getAbsolutePath(), folders != null && folders.length > 0);
		Arrays.sort(folders);
		return Arrays.asList(folders);
	}

	/**
	 * @param root the folder to walk
	 * @param filter which paths to keep
	 * @return the matching paths under root (root itself excluded), sorted
	 */
	private static List<Path> files(Path root, java.util.function.Predicate<Path> filter) throws IOException {
		try (Stream<Path> walk = Files.walk(root)) {
			return walk.filter(p -> !p.equals(root)).filter(filter).sorted().collect(Collectors.toList());
		}
	}

	/** @return the file as text; the examples are UTF-8 or ASCII */
	private static String read(Path file) throws IOException {
		return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
	}
}
