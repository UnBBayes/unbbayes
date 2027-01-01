package unbbayes.learning.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.StructureConstraints;

public class ClassifierShapeTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void theTreeJoinsTheCluesThatGoTogether() throws Exception {
		List<String> lines = new ArrayList<String>();
		lines.add("D,A,B,C");
		for (int i = 0; i < 64; i++) {
			String a = (i & 1) == 0 ? "x" : "y";
			// B is A nearly always, C has nothing to do with them
			String b = i % 16 == 15 ? "x" : a;
			lines.add(((i & 8) == 0 ? "p" : "q") + "," + a + "," + b + "," + ((i & 2) == 0 ? "u" : "v"));
		}
		lines.add("p,?,x,u");
		File file = folder.newFile();
		Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
		Map<String, String> tree = ClassifierShape.tree(LearningData.read(file), "D", Arrays.asList("A", "B", "C"));
		// three clues: one is the root, each other one has one parent among them
		assertEquals(2, tree.size());
		assertTrue(tree.toString(), "A".equals(tree.get("B")) || "B".equals(tree.get("A")));
		assertTrue(ClassifierShape.tree(LearningData.read(file), "D", Arrays.asList("A")).isEmpty());
	}

	@Test
	public void asTheDataSayRequiresAnArcToEachClue() {
		StructureConstraints knowledge = ClassifierShape.asTheDataSay("D", Arrays.asList("A", "B"));
		assertTrue(knowledge.isRequired("D", "A") && knowledge.isRequired("D", "B"));
		assertTrue(!knowledge.isAllowed("A", "D"));
	}
}
