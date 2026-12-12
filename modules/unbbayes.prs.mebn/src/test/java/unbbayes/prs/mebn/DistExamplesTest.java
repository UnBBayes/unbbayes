package unbbayes.prs.mebn;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * Checks the example files the plug-in zip ships, as {@code dist.xml} lists them one by one (#569).
 * <p>
 * The zip is what users install, so a tutorial that opens an example only works if that file is in it.
 * The MEBN tutorial (#420) opens the Starship model with its situation {@code KnowledgeBase_Situation1.plm},
 * which the zip once left out.
 */
public class DistExamplesTest {

	/** The assembly descriptor of the plug-in zip, from the module folder (Maven's working folder). */
	private static final File DIST = new File("dist.xml");

	/** The examples folder the descriptor's file set reads from. */
	private static final File EXAMPLES = new File("examples");

	/** The Starship files the MEBN tutorial loads must be in the zip. */
	@Test
	public void zipHasTheTutorialExamples() throws Exception {
		List<String> included = exampleIncludes();
		for (String file : new String[] { "mebn/StarTrek/StarTrek.ubf", "mebn/StarTrek/StarTrek.owl",
				"mebn/StarTrek/KnowledgeBase_Situation1.plm" }) {
			assertTrue("dist.xml must ship examples/" + file + "; it ships " + included, included.contains(file));
		}
	}

	/** Every example the descriptor names exists, so a renamed or moved file does not vanish from the zip. */
	@Test
	public void everyListedExampleExists() throws Exception {
		for (String file : exampleIncludes()) {
			assertTrue("dist.xml lists examples/" + file + ", which does not exist", new File(EXAMPLES, file).isFile());
		}
	}

	/** @return the {@code include} entries of the file set whose directory is {@code examples/} */
	private static List<String> exampleIncludes() throws Exception {
		String xml = new String(Files.readAllBytes(DIST.toPath()), StandardCharsets.UTF_8);
		// drop comments, so a commented-out include does not count
		xml = xml.replaceAll("(?s)<!--.*?-->", "");
		Matcher fileSet = Pattern.compile("(?s)<fileSet>\\s*<directory>examples/?</directory>(.*?)</fileSet>")
				.matcher(xml);
		assertTrue("dist.xml has no file set for examples/", fileSet.find());
		List<String> includes = new ArrayList<String>();
		Matcher include = Pattern.compile("<include>\\s*(.*?)\\s*</include>").matcher(fileSet.group(1));
		while (include.find()) {
			includes.add(include.group(1));
		}
		return includes;
	}
}
