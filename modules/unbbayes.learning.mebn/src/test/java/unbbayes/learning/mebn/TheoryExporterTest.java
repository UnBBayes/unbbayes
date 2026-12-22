package unbbayes.learning.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

public class TheoryExporterTest {

	@org.junit.Rule
	public org.junit.rules.TemporaryFolder tmp = new org.junit.rules.TemporaryFolder();


	private static final String THEORY = "{\"format\":\"mebn-learning-theory/1\","
			+ "\"schema\":{\"types\":[\"Person\",\"Course\"],\"fks\":[],\"attrs\":[],\"subs\":{},\"order\":[]},"
			+ "\"families\":{}}";

	@Test
	public void theEntityTypesBecomeObjectEntities() {
		MultiEntityBayesianNetwork mebn = new TheoryExporter().export(new JSONObject(THEORY), "T");
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("Person"));
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("Course"));
	}

	@Test
	public void theMTheoryIsSavedAsUbfAndLoadsBack() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY), "T");
		File dir = tmp.newFolder();
		File ubf = new File(dir, "T.ubf");
		exporter.save(mebn, ubf);
		assertTrue(ubf.exists());
		MultiEntityBayesianNetwork loaded = UbfIO.getInstance().loadMebn(ubf);
		assertNotNull(loaded.getObjectEntityContainer().getObjectEntityByName("Person"));
		assertNotNull(loaded.getObjectEntityContainer().getObjectEntityByName("Course"));
		assertEquals(mebn.getName(), loaded.getName());
	}

	@Test
	public void anotherFormatIsRefused() {
		try {
			new TheoryExporter().export(new JSONObject("{\"format\":\"other/2\"}"), "T");
			fail("expected IllegalArgumentException");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("other/2"));
		}
	}

	@Test
	public void aDuplicateEntityTypeIsRefused() {
		String dup = THEORY.replace("\"Course\"", "\"Person\"");
		try {
			new TheoryExporter().export(new JSONObject(dup), "T");
			fail("expected IllegalArgumentException");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("Duplicate"));
		}
	}

	/** Two types, one foreign key Course -> Person, and two attributes without parents; one has parents. */
	private static final String THEORY2 = "{\"format\":\"mebn-learning-theory/1\","
			+ "\"schema\":{\"types\":[\"Person\",\"Course\"],"
			+ "\"fks\":[{\"name\":\"teacher\",\"src\":\"Course\",\"dst\":\"Person\"}],"
			+ "\"attrs\":[{\"name\":\"Age\",\"etype\":\"Person\",\"r\":3},"
			+ "{\"name\":\"Level\",\"etype\":\"Course\",\"r\":2},{\"name\":\"Size\",\"etype\":\"Course\",\"r\":2}],"
			+ "\"subs\":{},\"order\":[\"Age\",\"Level\",\"Size\"]},"
			+ "\"families\":{"
			+ "\"Age\":{\"entity_type\":\"Person\",\"states\":3,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,"
			+ "\"table\":[[0.2,0.3,0.5]]}},"
			+ "\"Level\":{\"entity_type\":\"Course\",\"states\":2,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,"
			+ "\"table\":[[0.0901639344262295,0.9098360655737705]]}},"
			+ "\"Size\":{\"entity_type\":\"Course\",\"states\":2,\"arcs\":[{}],\"map\":{\"features\":[{\"path\":[],"
			+ "\"attr\":\"Level\",\"agg\":[\"VALUE\"]}],\"gate\":null,\"table\":[[0.5,0.5],[0.1,0.9]]}}}}";

	private static ResidentNode resident(MultiEntityBayesianNetwork mebn, String mfrag, String name) {
		for (MFrag m : mebn.getDomainMFragList()) {
			if (m.getName().equals(mfrag)) {
				return m.getDomainResidentNodeByName(name);
			}
		}
		return null;
	}

	@Test
	public void aRelationIsAResidentNodeWithEntityValuesAndNoParents() {
		MultiEntityBayesianNetwork mebn = new TheoryExporter().export(new JSONObject(THEORY2), "T");
		ResidentNode teacher = resident(mebn, "teacher_MFrag", "teacher");
		assertNotNull(teacher);
		assertEquals(1, teacher.getOrdinaryVariableList().size());
		assertEquals("Course_label", teacher.getOrdinaryVariableList().get(0).getValueType().getName());
		assertEquals(1, teacher.getPossibleValueList().size());
		assertEquals("Person", teacher.getPossibleValueList().get(0).getName());
		assertTrue(teacher.getParentInputNodesList().isEmpty());
	}

	@Test
	public void anAttributeWithoutParentsHasCategoricalStatesAndOneTableThatCompiles() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY2), "T");
		ResidentNode age = resident(mebn, "Age_MFrag", "Age");
		assertNotNull(age);
		assertEquals(Arrays.asList("Age_s0", "Age_s1", "Age_s2"), names(age));
		TheoryExporter.checkScript(age);
		assertTrue(age.getTableFunction(), age.getTableFunction().contains("Age_s2 = 0.500000000"));
		ResidentNode level = resident(mebn, "Level_MFrag", "Level");
		TheoryExporter.checkScript(level);
		assertTrue(level.getTableFunction(), level.getTableFunction().contains("Level_s0 = 0.090163934"));
	}

	private static java.util.List<String> names(ResidentNode node) {
		java.util.List<String> out = new java.util.ArrayList<String>();
		for (unbbayes.prs.mebn.entity.Entity e : node.getPossibleValueList()) {
			out.add(e.getName());
		}
		return out;
	}

	@Test
	public void aFamilyWithAValueParentOnItsOwnEntityHasAnInputNodeAndACompilingScript() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY2), "T");
		assertTrue(exporter.getNotExported().toString(), exporter.getNotExported().isEmpty());
		ResidentNode size = resident(mebn, "Size_MFrag", "Size");
		assertNotNull(size);
		assertEquals(1, size.getParentInputNodesList().size());
		TheoryExporter.checkScript(size);
		assertTrue(size.getTableFunction(), size.getTableFunction().contains("if any"));
		assertTrue(size.getTableFunction(), size.getTableFunction().contains("Size_s1 = 0.900000000"));
	}

	/** Age of the teacher of a course is a parent of Size: a path of one relation, with its context node. */
	private static final String THEORY3 = THEORY2.replace("\"path\":[],\"attr\":\"Level\"",
			"\"path\":[{\"fk\":\"teacher\",\"fwd\":true}],\"attr\":\"Age\"").replace("[[0.5,0.5],[0.1,0.9]]",
			"[[0.5,0.5],[0.1,0.9],[0.3,0.7]]");

	@Test
	public void aValueParentOverARelationNeedsAContextNodeThatTiesTheTwoEntities() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY3), "T");
		assertTrue(exporter.getNotExported().toString(), exporter.getNotExported().isEmpty());
		ResidentNode size = resident(mebn, "Size_MFrag", "Size");
		assertEquals(1, size.getMFrag().getContextNodeList().size());
		assertEquals(2, size.getMFrag().getOrdinaryVariableList().size());
		TheoryExporter.checkScript(size);
		File ubf = new File(tmp.newFolder(), "T.ubf");
		exporter.save(mebn, ubf);
		MultiEntityBayesianNetwork loaded = UbfIO.getInstance().loadMebn(ubf);
		ResidentNode again = resident(loaded, "Size_MFrag", "Size");
		assertEquals(1, again.getMFrag().getContextNodeList().size());
		assertEquals(1, again.getParentInputNodesList().size());
	}

	/**
	 * Person Age (3 states); Course teacher -> Person; Course Level; Course Size has two features, ANY(0) of the Level of
	 * the courses of the same teacher (a path against a relation and back: the sibling is another course) and VALUE of
	 * the teacher's Age, and is gated by the subclass Course_s (false: the default row).
	 */
	private static final String THEORY4 = "{\"format\":\"mebn-learning-theory/1\","
			+ "\"schema\":{\"types\":[\"Person\",\"Course\"],"
			+ "\"fks\":[{\"name\":\"teacher\",\"src\":\"Course\",\"dst\":\"Person\"}],"
			+ "\"attrs\":[{\"name\":\"Age\",\"etype\":\"Person\",\"r\":3},"
			+ "{\"name\":\"Level\",\"etype\":\"Course\",\"r\":2},{\"name\":\"Size\",\"etype\":\"Course\",\"r\":2}],"
			+ "\"subs\":{\"Course\":[\"Course_s\"]},\"order\":[\"Age\",\"Level\",\"Size\"]},"
			+ "\"families\":{"
			+ "\"Age\":{\"entity_type\":\"Person\",\"states\":3,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.2,0.3,0.5]]}},"
			+ "\"Level\":{\"entity_type\":\"Course\",\"states\":2,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.4,0.6]]}},"
			+ "\"Size\":{\"entity_type\":\"Course\",\"states\":2,\"arcs\":[{},{}],\"map\":{\"features\":["
			+ "{\"path\":[{\"fk\":\"teacher\",\"fwd\":true},{\"fk\":\"teacher\",\"fwd\":false}],\"attr\":\"Level\",\"agg\":[\"ANY\",0]},"
			+ "{\"path\":[{\"fk\":\"teacher\",\"fwd\":true}],\"attr\":\"Age\",\"agg\":[\"VALUE\"]}],"
			+ "\"gate\":{\"sub\":\"Course_s\",\"positive\":false},\"gate_probability\":0.25,\"table\":["
			+ "[0.1,0.9],[0.2,0.8],[0.3,0.7],[0.4,0.6],[0.5,0.5],[0.6,0.4],[0.7,0.3]]}}}}";

	@Test
	public void anAnyFeatureOverASiblingPathAndAGateExportWithTheDefaultRowInTheElseBranch() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		exporter.setHubCounts(false); // the direct form: one helper over the siblings (the hub form is HubCountTest's)
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY4), "T");
		assertTrue(exporter.getNotExported().toString(), exporter.getNotExported().isEmpty());
		// an ANY first feature cannot use the native route (the default must be the last block): input node
		assertEquals(TheoryExporter.GATE_AS_INPUT_NODE, exporter.getGateAs().get("Size"));
		// the subclass, and the helper of the ANY over the to-many slot (#1756, slice 7)
		assertEquals(2, exporter.getAddedByExporter().size());
		assertTrue(exporter.getAddedByExporter().get(0), exporter.getAddedByExporter().get(0).contains("added by the exporter, deterministic, not learned"));
		assertTrue(exporter.getAddedByExporter().get(1), exporter.getAddedByExporter().get(1).contains("added by the exporter, not learned"));
		ResidentNode size = resident(mebn, "Size_MFrag", "Size");
		assertEquals(3, size.getParentInputNodesList().size());
		// the family keeps the teacher context of Age only; the sibling slot and "the sibling is not the course itself" are the helper's
		assertEquals(1, size.getMFrag().getContextNodeList().size());
		assertEquals(3, resident(mebn, "Size_any0_MFrag", "Size_any0").getMFrag().getContextNodeList().size());
		TheoryExporter.checkScript(resident(mebn, "Size_any0_MFrag", "Size_any0"));
		String script = size.getTableFunction();
		TheoryExporter.checkScript(size);
		assertTrue(script, script.indexOf("Course_s = false") >= 0);
		assertTrue(script, script.endsWith("[\n   Size_s0 = 0.700000000,\n   Size_s1 = 0.300000000\n]"));
		String golden = new String(Files.readAllBytes(new File("src/test/resources/golden/Size.lpd").toPath()),
				java.nio.charset.StandardCharsets.UTF_8);
		assertEquals(golden.replace("\r\n", "\n"), script.replace("\r\n", "\n") + "\n");
		ResidentNode sub = resident(mebn, "Course_s_MFrag", "Course_s");
		assertEquals(unbbayes.prs.mebn.IResidentNode.BOOLEAN_RV_STATES, sub.getTypeOfStates());
		TheoryExporter.checkScript(sub);
		File ubf = new File(tmp.newFolder(), "T.ubf");
		exporter.save(mebn, ubf);
		MultiEntityBayesianNetwork loaded = UbfIO.getInstance().loadMebn(ubf);
		assertEquals(1, resident(loaded, "Size_MFrag", "Size").getMFrag().getContextNodeList().size());
		assertEquals(size.getTableFunction(), resident(loaded, "Size_MFrag", "Size").getTableFunction());
	}

	@Test
	public void theExportNotesSayWhatANativeGateDoesWhenTheSubclassIsNotObserved() {
		String gated = THEORY4.replace("[\"ANY\",0]", "[\"VALUE\"]").replace("\"path\":[{\"fk\":\"teacher\",\"fwd\":true},{\"fk\":\"teacher\",\"fwd\":false}],\"attr\":\"Level\"",
				"\"path\":[],\"attr\":\"Level\"").replace("[0.1,0.9],[0.2,0.8],[0.3,0.7],[0.4,0.6],[0.5,0.5],[0.6,0.4],[0.7,0.3]",
				"[0.1,0.9],[0.2,0.8],[0.3,0.7],[0.4,0.6],[0.5,0.5],[0.6,0.4],[0.7,0.3]");
		TheoryExporter exporter = new TheoryExporter();
		exporter.export(new JSONObject(gated), "T");
		assertEquals(TheoryExporter.GATE_AS_CONTEXT_NODE, exporter.getGateAs().get("Size"));
		boolean said = false;
		for (String note : exporter.getExportNotes()) {
			said |= note.contains("silently uses the gate-false");
		}
		assertTrue(exporter.getExportNotes().toString(), said);
	}

	@Test
	public void aSubclassShareOutOfRangeIsRefused() {
		for (String bad : new String[] { "1.5", "-0.1", "0", "1" }) {
			String theory = THEORY4.replace("\"families\":{", "\"subclass_shares\":{\"Course_s\":" + bad + "},\"families\":{");
			try {
				new TheoryExporter().export(new JSONObject(theory), "T");
				fail("expected IllegalArgumentException for " + bad);
			} catch (IllegalArgumentException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().contains("subclass_shares"));
			}
		}
	}

	@Test
	public void aFamilyThatDisagreesWithTheSchemaIsRefused() {
		try {
			new TheoryExporter().export(new JSONObject(THEORY2.replace("\"states\":3", "\"states\":4")), "T");
			fail("expected IllegalArgumentException");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("disagrees with the schema"));
		}
	}

	@Test
	public void aParentThatIsNotExportedMakesTheChildNotExportedInsteadOfFailingTheTheory() {
		// Level has a MODE parent on Age, so it is not exported; Size has Level as a VALUE parent
		String theory = THEORY2.replace("\"Level\":{\"entity_type\":\"Course\",\"states\":2,\"arcs\":[],\"map\":{\"features\":[],",
				"\"Level\":{\"entity_type\":\"Course\",\"states\":2,\"arcs\":[{}],\"map\":{\"features\":[{\"path\":[{\"fk\":\"teacher\",\"fwd\":true}],\"attr\":\"Age\",\"agg\":[\"MODE\"]}],")
				.replace("[[0.0901639344262295,0.9098360655737705]]", "[[0.1,0.9],[0.2,0.8],[0.3,0.7],[0.4,0.6]]");
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(theory), "T");
		assertNull(resident(mebn, "Level_MFrag", "Level"));
		assertNull(resident(mebn, "Size_MFrag", "Size"));
		assertEquals(2, exporter.getNotExported().size());
		assertTrue(exporter.getNotExported().get(1), exporter.getNotExported().get(1).equals("Size: parent Level is not exported (not exported yet)"));
	}

	/** Size has two VALUE parents on its own course, Level then Kind, two states each: 2 x 2 distinct rows. */
	private static final String THEORY5 = THEORY2
			.replace("{\"name\":\"Size\",\"etype\":\"Course\",\"r\":2}]", "{\"name\":\"Size\",\"etype\":\"Course\",\"r\":2},{\"name\":\"Kind\",\"etype\":\"Course\",\"r\":2}]")
			.replace("\"order\":[\"Age\",\"Level\",\"Size\"]", "\"order\":[\"Age\",\"Level\",\"Kind\",\"Size\"]")
			.replace("\"Size\":{\"entity_type\"", "\"Kind\":{\"entity_type\":\"Course\",\"states\":2,\"arcs\":[],\"map\":{\"features\":[],\"gate\":null,\"table\":[[0.5,0.5]]}},\"Size\":{\"entity_type\"")
			.replace("\"gate\":null,\"table\":[[0.5,0.5],[0.1,0.9]]", "\"gate\":null,\"table\":[[0.1,0.9],[0.2,0.8],[0.3,0.7],[0.4,0.6]]")
			.replace("\"agg\":[\"VALUE\"]}]", "\"agg\":[\"VALUE\"]},{\"path\":[],\"attr\":\"Kind\",\"agg\":[\"VALUE\"]}]");

	@Test
	public void eachRowOfATwoByTwoTableLandsInItsOwnBranchFirstFeatureMostSignificant() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY5), "T");
		assertTrue(exporter.getNotExported().toString(), exporter.getNotExported().isEmpty());
		ResidentNode size = resident(mebn, "Size_MFrag", "Size");
		assertEquals(2, size.getParentInputNodesList().size());
		TheoryExporter.checkScript(size);
		String script = size.getTableFunction();
		// row = 2 * (state of Level) + (state of Kind): Level is the outer if, Kind the inner one
		int level1 = script.indexOf(" ]\nelse"); // the end of the Level = s0 branch; the last state is the bare else
		assertTrue(script, level1 > 0);
		int[] at = new int[4];
		String[] rows = { "0.100000000", "0.200000000", "0.300000000", "0.400000000" };
		for (int r = 0; r < 4; r++) {
			at[r] = script.indexOf("Size_s0 = " + rows[r]);
			assertTrue(rows[r] + " in " + script, at[r] >= 0);
		}
		// rows 0 and 1 (Level = s0) come before the Level = s1 test, rows 2 and 3 after it
		assertTrue(script, at[0] < at[1] && at[1] < level1 && level1 < at[2] && at[2] < at[3]);
		// inside each Level branch, Kind = s0 is the "if" and Kind = s1 the else: row 0 is (0,0), row 1 is (0,1)
		int kind0 = script.indexOf("Kind = Kind_s0");
		assertTrue(script, kind0 < at[0] && at[0] < at[1]);
	}

	@Test
	public void aFamilyWithAMostCommonValueAggregatorIsListedAsNotExportedYet() {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY2.replace("[\"VALUE\"]", "[\"MODE\"]")), "T");
		assertNull(resident(mebn, "Size_MFrag", "Size"));
		assertEquals(1, exporter.getNotExported().size());
		assertTrue(exporter.getNotExported().get(0).startsWith("Size:"));
	}

	@Test
	public void theExportedMTheorySavesAndLoadsBackWithItsNodesAndTables() throws Exception {
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(THEORY2), "T");
		File ubf = new File(tmp.newFolder(), "T.ubf");
		exporter.save(mebn, ubf);
		MultiEntityBayesianNetwork loaded = UbfIO.getInstance().loadMebn(ubf);
		ResidentNode age = resident(loaded, "Age_MFrag", "Age");
		assertNotNull(age);
		assertEquals(Arrays.asList("Age_s0", "Age_s1", "Age_s2"), names(age));
		assertTrue(age.getTableFunction(), age.getTableFunction().contains("Age_s1 = 0.300000000"));
		ResidentNode teacher = resident(loaded, "teacher_MFrag", "teacher");
		assertNotNull(teacher);
		assertEquals("Person", teacher.getPossibleValueList().get(0).getName());
	}
}
