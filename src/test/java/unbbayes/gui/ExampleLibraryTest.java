package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.ExampleLibrary.Example;
import unbbayes.io.BaseIO;
import unbbayes.io.DneIO;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Graph;

/** The lists of examples behind File &gt; Open Example (#2905): the app's own list is complete, and a bad list does no harm. */
public class ExampleLibraryTest {

	/** What goes to the download's examples folder (src/assembly/dist.xml), except the file below. */
	private static final File SHIPPED = new File("release-examples");

	/** dist.xml takes this one from the source's own examples folder. */
	private static final String FROM_SOURCE = "bn/net/Pathfinder.net";

	private static final List<String> OPENABLE = Arrays.asList("net", "xml");

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private void write(String path, String text) throws IOException {
		File file = new File(folder.getRoot(), path);
		file.getParentFile().mkdirs();
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

	private List<String> names(Locale locale) {
		List<String> names = new ArrayList<String>();
		for (Example example : ExampleLibrary.read(folder.getRoot(), OPENABLE, locale)) {
			names.add(example.getName());
		}
		return names;
	}

	/** Every example on the app's list is in the download, opens, and has its texts in both languages. */
	@Test
	public void everyExampleOfTheAppOpensAndIsTranslated() throws Exception {
		JSONArray entries = new JSONObject(new String(
				Files.readAllBytes(new File(SHIPPED, ExampleLibrary.LIST_FILE).toPath()), StandardCharsets.UTF_8))
				.getJSONArray("examples");
		assertTrue(entries.length() >= StartArea.EXAMPLES);
		Set<String> seen = new HashSet<String>();
		for (int i = 0; i < entries.length(); i++) {
			JSONObject entry = entries.getJSONObject(i);
			String path = entry.getString("file");
			assertTrue(path + " is on the list twice", seen.add(path));
			for (String key : new String[] { "name", "description" }) {
				for (String language : new String[] { "en", "pt" }) {
					assertFalse(path + ": empty " + key + " in " + language,
							entry.getJSONObject(key).getString(language).trim().isEmpty());
				}
			}
			File file = new File(path.equals(FROM_SOURCE) ? new File("examples") : SHIPPED, path);
			assertTrue(path + " is not in the download", file.isFile());
			BaseIO io = path.endsWith(".net") ? new NetIO() : path.endsWith(".dne") ? new DneIO() : new XMLBIFIO();
			Graph graph = io.load(file);
			assertTrue(path + " opened empty", graph.getNodeCount() > 0);
			assertEquals(path + ": the start page says how many nodes it has", graph.getNodeCount(), entry.getInt("nodes"));
		}
	}

	/** The start area shows the first three, as designed. */
	@Test
	public void theListStartsWithTheThreeOfTheStartArea() {
		List<Example> examples = ExampleLibrary.read(SHIPPED, OPENABLE, Locale.ENGLISH);
		assertEquals("Chest clinic", examples.get(0).getName());
		assertEquals("Oil wildcatter", examples.get(1).getName());
		assertEquals("Car buyer", examples.get(2).getName());
	}

	/** The user's language, else English; only listed files, in the list's order. */
	@Test
	public void aListGivesNamesInTheUsersLanguage() throws IOException {
		write("b.net", "");
		write("a.net", "");
		write("unlisted.net", "");
		write("examples.json", "{\"examples\": [{\"file\": \"b.net\", \"name\": {\"en\": \"Second\", \"pt\": \"Segundo\"}},"
				+ " {\"file\": \"a.net\", \"name\": {\"en\": \"First\"}}]}");
		assertEquals(Arrays.asList("Second", "First"), names(Locale.FRENCH));
		assertEquals(Arrays.asList("Segundo", "First"), names(new Locale("pt", "BR")));
	}

	/** An entry that is missing, or outside the folder, is left out; the others stay. */
	/** A plug-in says how large its model is in its own words, in the user's language (#4747). */
	@Test
	public void anEntryCanSayItsSize() throws IOException {
		write("a.net", "");
		write("examples.json", "{\"examples\": [{\"file\": \"a.net\", \"size\": {\"en\": \"8 MFrags\", \"pt\": \"8 MFrags!\"}}]}");
		assertEquals("8 MFrags", ExampleLibrary.read(folder.getRoot(), OPENABLE, Locale.ENGLISH).get(0).getSize());
		assertEquals("8 MFrags!", ExampleLibrary.read(folder.getRoot(), OPENABLE, new Locale("pt")).get(0).getSize());
	}

	@Test
	public void anEntryOutsideTheFolderIsIgnored() throws IOException {
		write("plugin/examples/a.net", "");
		write("plugin/secret.net", "");
		write("plugin/examples/examples.json", "{\"examples\": [{\"file\": \"../secret.net\", \"name\": {\"en\": \"Outside\"}},"
				+ " {\"file\": \"gone.net\", \"name\": {\"en\": \"Gone\"}}, {\"name\": {\"en\": \"No file\"}}, 7,"
				+ " {\"file\": \".\", \"name\": {\"en\": \"The folder itself\"}},"
				+ " {\"file\": \"a.net\", \"name\": {\"en\": \"Inside\"}}]}");
		List<Example> examples = ExampleLibrary.read(new File(folder.getRoot(), "plugin/examples"), OPENABLE, Locale.ENGLISH);
		assertEquals(1, examples.size());
		assertEquals("Inside", examples.get(0).getName());
	}

	/** The evidence of an entry keeps the list's order and language; a file that is missing or outside the folder is left out. */
	@Test
	public void anEntryListsItsEvidence() throws IOException {
		write("plugin/examples/a.net", "");
		write("plugin/examples/one.plm", "");
		write("plugin/examples/two.plm", "");
		write("plugin/secret.plm", "");
		write("plugin/examples/examples.json", "{\"examples\": [{\"file\": \"a.net\", \"evidence\": ["
				+ "{\"file\": \"two.plm\", \"name\": {\"en\": \"Two\", \"pt\": \"Dois\"}, \"description\": {\"en\": \"Both.\"}},"
				+ " {\"file\": \"../secret.plm\"}, {\"file\": \"gone.plm\"}, {\"file\": \".\"}, 7, {\"file\": \"one.plm\"}]}]}");
		List<OpenedExample.Evidence> evidence = ExampleLibrary
				.read(new File(folder.getRoot(), "plugin/examples"), OPENABLE, new Locale("pt", "BR")).get(0).getEvidence();
		assertEquals(2, evidence.size());
		assertEquals("Dois", evidence.get(0).getName());
		assertEquals("Both.", evidence.get(0).getDescription());
		assertEquals("two.plm", evidence.get(0).getFile().getName());
		assertEquals("one.plm", evidence.get(1).getName());
		assertEquals("", evidence.get(1).getDescription());
	}

	/** An example made of several files is one entry that names their folder. */
	@Test
	public void anEntryCanBeAFolder() throws IOException {
		write("msbn/part1.net", "");
		write("examples.json", "{\"examples\": [{\"file\": \"msbn\", \"name\": {\"en\": \"Star Trek\"}}]}");
		assertEquals(Arrays.asList("Star Trek"), names(Locale.ENGLISH));
	}

	/** Without a list, or with a broken one: the files UnBBayes can open, by file name; the folder too when names repeat. */
	@Test
	public void withoutAUsableListTheFilesShow() throws IOException {
		write("x/zone.net", "");
		write("y/zone.net", "");
		write("Alpha.XML", "");
		write("data.txt", "");
		write(".hidden.net", "");
		List<String> expected = Arrays.asList("Alpha.XML", "x/zone.net", "y/zone.net");
		assertEquals(expected, names(Locale.ENGLISH));
		for (String broken : new String[] { "{\"examples\": [", "{}", "" }) {
			write("examples.json", broken);
			assertEquals(expected, names(Locale.ENGLISH));
		}
	}

	/** No folder means no examples, not an error. */
	@Test
	public void aMissingFolderIsEmpty() {
		assertTrue(ExampleLibrary.read(new File(folder.getRoot(), "none"), OPENABLE, Locale.ENGLISH).isEmpty());
		assertTrue(ExampleLibrary.read(null, OPENABLE, Locale.ENGLISH).isEmpty());
	}
}
