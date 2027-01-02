package unbbayes.io.xmlbif;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.io.FileWriter;
import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ExplanationPhrase;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * Tests that XMLBIF 0.5 and 0.6 files open when Java's default locale is Turkish, where
 * {@code "i".toUpperCase()} is a dotted capital I (UnBBayes/unbbayes#3853).
 */
public class XMLBIFTurkishLocaleTest {

	private static final int[] EVIDENCE_TYPES = { ExplanationPhrase.TRIGGER_EVIDENCE_TYPE,
			ExplanationPhrase.EXCLUSIVE_EVIDENCE_TYPE, ExplanationPhrase.NECESSARY_EVIDENCE_TYPE,
			ExplanationPhrase.COMPLEMENTARY_EVIDENCE_TYPE };

	/** Holds the saved networks; deleted after each test. */
	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private Locale previous;

	@Before
	public void useTurkishLocale() {
		previous = Locale.getDefault();
		Locale.setDefault(new Locale("tr", "TR"));
	}

	@After
	public void restoreLocale() {
		Locale.setDefault(previous);
	}

	/** Proves the public reader and writer round-trip a network. */
	@Test
	public void savedNetworkOpens() throws Exception {
		File file = tmp.newFile("net.xml");
		new unbbayes.io.XMLBIFIO().save(file, network());
		assertSameNodes(new unbbayes.io.XMLBIFIO().load(file));
	}

	/** Proves the 0.6 reader reads the node types and evidence types. */
	@Test
	public void version6KeepsNodeAndEvidenceTypes() throws Exception {
		File file = tmp.newFile("v6.xml");
		try (FileWriter writer = new FileWriter(file)) {
			unbbayes.io.xmlbif.version6.XMLBIFIO.saveXML(writer, network());
		}
		ProbabilisticNetwork loaded = new ProbabilisticNetwork("loaded");
		unbbayes.io.xmlbif.version6.XMLBIFIO.loadXML(file, loaded);
		assertSameNodes(loaded);
	}

	/** Proves the 0.5 reader reads the node types and evidence types. */
	@Test
	public void version5KeepsNodeAndEvidenceTypes() throws Exception {
		File file = tmp.newFile("v5.xml");
		try (FileWriter writer = new FileWriter(file)) {
			unbbayes.io.xmlbif.version5.XMLBIFIO.saveXML(writer, network());
		}
		ProbabilisticNetwork loaded = new ProbabilisticNetwork("loaded");
		unbbayes.io.xmlbif.version5.XMLBIFIO.loadXML(file, loaded);
		assertSameNodes(loaded);
	}

	/** A chance node with one explanation phrase of each type, a decision and a utility. */
	private static ProbabilisticNetwork network() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("turkish");
		ProbabilisticNode chance = new ProbabilisticNode();
		chance.setName("Disease");
		chance.setDescription("Disease");
		chance.appendState("yes");
		chance.appendState("no");
		PotentialTable table = chance.getProbabilityFunction();
		table.addVariable(chance);
		table.setValue(0, 0.5f);
		table.setValue(1, 0.5f);
		net.addNode(chance);

		chance.setInformationType(Node.EXPLANATION_TYPE);
		chance.setExplanationDescription("why");
		for (int type : EVIDENCE_TYPES) {
			ExplanationPhrase phrase = new ExplanationPhrase();
			phrase.setNode("finding" + type);
			phrase.setPhrase("comment");
			phrase.setEvidenceType(type);
			chance.addExplanationPhrase(phrase);
		}

		DecisionNode decision = new DecisionNode();
		decision.setName("Test");
		decision.setDescription("Test");
		decision.appendState("yes");
		decision.appendState("no");
		net.addNode(decision);

		UtilityNode utility = new UtilityNode();
		utility.setName("Value");
		utility.setDescription("Value");
		utility.getProbabilityFunction().addVariable(utility);
		net.addNode(utility);
		net.addEdge(new Edge(decision, utility));
		return net;
	}

	private static void assertSameNodes(ProbabilisticNetwork loaded) throws Exception {
		assertEquals(ProbabilisticNode.class, loaded.getNode("Disease").getClass());
		assertEquals(DecisionNode.class, loaded.getNode("Test").getClass());
		assertEquals(UtilityNode.class, loaded.getNode("Value").getClass());
		ProbabilisticNode chance = (ProbabilisticNode) loaded.getNode("Disease");
		for (int type : EVIDENCE_TYPES) {
			assertEquals(type, chance.getExplanationPhrase("finding" + type).getEvidenceType());
		}
	}
}
