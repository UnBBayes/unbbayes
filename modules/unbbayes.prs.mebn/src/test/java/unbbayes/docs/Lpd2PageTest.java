package unbbayes.docs;

import static org.junit.Assert.assertEquals;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Checker;
import unbbayes.prs.mebn.compiler.lpd.Lpd2Compiler;
import unbbayes.prs.mebn.compiler.lpd.LpdDiagnostic;

/** Every script of the LPD 2 guide ({@code docs/user-guide/lpd2.md} and {@code docs/pt/lpd2.md}) compiles for the node it is about (#2594). */
public class Lpd2PageTest {

	private static List<String> scripts(String path) throws Exception {
		String page = new String(Files.readAllBytes(TutorialPage.projectFile(path).toPath()), StandardCharsets.UTF_8).replace("\r", "");
		Matcher block = Pattern.compile("```lpd\n(.*?)\n```", Pattern.DOTALL).matcher(page);
		List<String> found = new ArrayList<String>();
		while (block.find()) {
			found.add(block.group(1).replaceAll("//.*", "")); // only the comments are translated
		}
		return found;
	}

	@Test
	public void theScriptsCompile() throws Exception {
		ResidentNode danger = UbfIO.getInstance().loadMebn(TutorialPage.projectFile(MebnPageTest.MTHEORY)).getDomainResidentNode("DangerToSelf");
		List<String> scripts = scripts("docs/user-guide/lpd2.md");
		assertEquals(4, scripts.size());
		for (String script : scripts) {
			Lpd2Checker.Result found = Lpd2Compiler.check(script, danger);
			assertEquals(script, Collections.emptyList(), found.getErrors());
			assertEquals(script, Collections.emptyList(), found.getWarnings());
		}
		assertEquals("the same scripts in Portuguese", scripts, scripts("docs/pt/lpd2.md"));
	}

	/** The picture of an error, and its text, say line 3, column 28 (#3950). */
	@Test
	public void theErrorInThePictureIsWhereThePageSays() throws Exception {
		ResidentNode danger = UbfIO.getInstance().loadMebn(TutorialPage.projectFile(MebnPageTest.MTHEORY)).getDomainResidentNode("DangerToSelf");
		String script = scripts("docs/user-guide/lpd2.md").get(0).replace("HarmPotential", "HarmPotentail");
		List<LpdDiagnostic> errors = Lpd2Compiler.check(script, danger).getErrors();
		assertEquals(1, errors.size());
		assertEquals(3, errors.get(0).getLine());
		assertEquals(28, errors.get(0).getColumn());
	}
}
