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

	@Test
	public void twoValueFeaturesNestTheirIfsInsideBrackets() throws Exception {
		// Size gets a second parent, Level, on its own entity: 2 x 2 rows
		String two = THEORY2.replace("\"gate\":null,\"table\":[[0.5,0.5],[0.1,0.9]]",
				"\"gate\":null,\"table\":[[0.5,0.5],[0.1,0.9],[0.2,0.8],[0.3,0.7]]").replace("\"agg\":[\"VALUE\"]}]",
				"\"agg\":[\"VALUE\"]},{\"path\":[],\"attr\":\"Level\",\"agg\":[\"VALUE\"]}]");
		TheoryExporter exporter = new TheoryExporter();
		MultiEntityBayesianNetwork mebn = exporter.export(new JSONObject(two), "T");
		ResidentNode size = resident(mebn, "Size_MFrag", "Size");
		assertEquals(2, size.getParentInputNodesList().size());
		TheoryExporter.checkScript(size);
	}

	@Test
	public void aFamilyThatDisagreesWithTheSchemaIsRefused() {
		try {
			new TheoryExporter().export(new JSONObject(THEORY2.replace("\"states\":3", "\"states\":4")), "T");
			org.junit.Assert.fail("expected IllegalArgumentException");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("disagrees with the schema"));
		}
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
