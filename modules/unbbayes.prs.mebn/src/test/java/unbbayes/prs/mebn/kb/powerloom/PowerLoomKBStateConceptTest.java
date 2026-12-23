package unbbayes.prs.mebn.kb.powerloom;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import junit.framework.TestCase;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;

/**
 * The states of a categorical resident node become a PowerLoom concept with one assertion per state (#2517). The former
 * {@code (?z) :<=> (member-of ?z (setof ...))} definition made PowerLoom fail with a NullPointerException in
 * {@code Proposition.eradicateHoldsProposition} when it read {@code StarTrek_Laxmi.ubf} with {@code KB_Laxmi.plm}, whose
 * starship ST2 is Cardassian.
 */
public class PowerLoomKBStateConceptTest extends TestCase {

	private static final File EXAMPLES = new File("../../examples/mebn/StarTrek");

	/**
	 * Asserting the states one by one leaves the state concept open: PowerLoom accepts a situation value that is not one
	 * of the node's states. fillFindings must skip that finding, with no exception and no state put in its place, and
	 * still fill the others.
	 */
	public void testAValueThatIsNotAStateIsSkipped() throws Exception {
		String situation = new String(Files.readAllBytes(new File(EXAMPLES, "KB_Laxmi.plm").toPath()), StandardCharsets.UTF_8);
		String cardassian = "(ASSERT (= (OPERATORSPECIES ST2) CARDASSIAN))";
		assertTrue(situation.contains(cardassian));
		File plm = File.createTempFile("KB_Laxmi_vulcan", ".plm");
		plm.deleteOnExit();
		Files.write(plm.toPath(), situation.replace(cardassian, "(ASSERT (= (OPERATORSPECIES ST2) VULCAN))")
				.getBytes(StandardCharsets.UTF_8));
		assertEquals("[ST0=Romulan, ST1=Friend, ST3=Friend, ST4=Romulan]", operatorSpecies(plm));
	}

	public void testTheLaxmiSituationFillsEveryOperatorSpecies() throws Exception {
		assertEquals("[ST0=Romulan, ST1=Friend, ST2=Cardassian, ST3=Friend, ST4=Romulan]",
				operatorSpecies(new File(EXAMPLES, "KB_Laxmi.plm")));
	}

	private static String operatorSpecies(File situation) throws Exception {
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance()
				.load(new File(EXAMPLES, "StarTrek_Laxmi.ubf"));
		PowerLoomKB kb = PowerLoomKB.getNewInstanceKB();
		try {
			kb.createGenerativeKnowledgeBase(mebn);
			kb.loadModule(situation, true);
			ResidentNode species = mebn.getDomainResidentNode("OperatorSpecies");
			kb.fillFindings(species);

			List<String> findings = new ArrayList<String>();
			for (RandomVariableFinding finding : species.getRandomVariableFindingList()) {
				findings.add(finding.getArguments()[0].getInstanceName() + "=" + finding.getState().getName());
			}
			java.util.Collections.sort(findings);
			return findings.toString();
		} finally {
			kb.destroy();
		}
	}
}
