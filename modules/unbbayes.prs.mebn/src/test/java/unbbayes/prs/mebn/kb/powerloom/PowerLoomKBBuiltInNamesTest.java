package unbbayes.prs.mebn.kb.powerloom;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import edu.isi.powerloom.PLI;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;

/**
 * A node or an instance may have a name that PowerLoom uses itself, such as {@code Total} (#4171). PowerLoom then asks
 * "Do it anyway?" on the standard input before it shadows its own term: it waited for ever there, or, with no input,
 * defined nothing and gave wrong answers. The model is the one of {@link PowerLoomKBInsertFindingsTest}: the boolean
 * node RX2(OX2), OX2 of type EX2.
 */
public class PowerLoomKBBuiltInNamesTest {

	/** @return the model, with its node RX2 renamed */
	private MultiEntityBayesianNetwork load(String nodeName) throws Exception {
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance()
				.load(new File(getClass().getResource("/PowerLoomKBInsertFindingsTest.ubf").toURI()));
		mebn.getDomainResidentNode("RX2").setName(nodeName);
		return mebn;
	}

	/** Gives the node a true finding about a new instance, and checks that the knowledge base answers with it. */
	private void findingIsAnswered(PowerLoomKB kb, MultiEntityBayesianNetwork mebn, ResidentNode node, String instanceName)
			throws Exception {
		ObjectEntityInstance instance = mebn.getObjectEntityContainer().getObjectEntityByName("EX2").addInstance(instanceName);
		mebn.getObjectEntityContainer().addEntityInstance(instance);
		kb.insertEntityInstance(instance);
		kb.insertRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] { instance },
				mebn.getBooleanStatesEntityContainer().getTrueStateEntity(), mebn));
		assertTrue(node.getName() + ": " + instanceName + " exists", kb.existEntity(instanceName));
		assertFindingOn(kb, node, instanceName);
	}

	private void assertFindingOn(PowerLoomKB kb, ResidentNode node, String instanceName) throws Exception {
		OrdinaryVariable ox2 = node.getOrdinaryVariableList().get(0);
		StateLink value = kb.searchFinding(node, Arrays.asList(
				OVInstance.getInstance(ox2, LiteralEntityInstance.getInstance(instanceName, ox2.getValueType()))));
		assertNotNull(node.getName() + "(" + instanceName + ") has a finding", value);
		assertEquals(node.getName() + "(" + instanceName + ")", "true", value.getState().getName());
	}

	/** A model with a node Total answers, and its findings are saved and loaded without a change. */
	@Test(timeout = 60000)
	public void aNodeNamedTotal() throws Exception {
		MultiEntityBayesianNetwork mebn = load("Total");
		PowerLoomKB kb = PowerLoomKB.getNewInstanceKB();
		kb.createGenerativeKnowledgeBase(mebn);
		findingIsAnswered(kb, mebn, mebn.getDomainResidentNode("Total"), "I1");

		File first = File.createTempFile("total", ".plm"), second = File.createTempFile("total", ".plm");
		first.deleteOnExit();
		second.deleteOnExit();
		kb.saveFindings(mebn, first);
		PowerLoomKB loaded = PowerLoomKB.getNewInstanceKB();
		loaded.createGenerativeKnowledgeBase(mebn);
		loaded.loadModule(first, true);
		assertFindingOn(loaded, mebn.getDomainResidentNode("Total"), "I1");
		loaded.saveFindings(mebn, second);
		// the files differ in the number of the module only
		assertArrayEquals(withoutModuleNumber(first), withoutModuleNumber(second));
	}

	private static String[] withoutModuleNumber(File file) throws Exception {
		List<String> lines = Files.readAllLines(file.toPath(), java.nio.charset.Charset.defaultCharset());
		for (int i = 0; i < lines.size(); i++) {
			lines.set(i, lines.get(i).replaceAll("_MODULE_\\d+", "_MODULE"));
		}
		return lines.toArray(new String[0]);
	}

	/** Every relation and concept that PowerLoom defines itself works as the name of a node and of an instance. */
	@Test(timeout = 300000)
	public void everyNameThatPowerLoomDefines() throws Exception {
		PowerLoomKB kb = PowerLoomKB.getNewInstanceKB();
		String answer = String.valueOf(PLI.sEvaluate("(retrieve all ?x (Relation ?x))",
				kb.getModule(true).moduleFullName, null));
		Set<String> names = new LinkedHashSet<String>();
		Matcher found = Pattern.compile("\\?X=(?:/\\S*/)?([A-Za-z0-9_\\-]+)\\s").matcher(answer + "\n");
		while (found.find()) {
			names.add(found.group(1));
		}
		assertTrue("PowerLoom's own names: " + names, names.size() > 100 && names.contains("TOTAL"));

		List<String> failed = new ArrayList<String>();
		for (String name : names) {
			try {
				MultiEntityBayesianNetwork mebn = load(name);
				kb = PowerLoomKB.getNewInstanceKB();
				kb.createGenerativeKnowledgeBase(mebn);
				findingIsAnswered(kb, mebn, mebn.getDomainResidentNode(name), "I1");
				findingIsAnswered(kb, mebn, mebn.getDomainResidentNode(name), name);
			} catch (Exception | AssertionError e) {
				failed.add(name + ": " + e.getMessage());
			}
		}
		assertEquals("names that don't work", "[]", failed.toString());
	}
}
