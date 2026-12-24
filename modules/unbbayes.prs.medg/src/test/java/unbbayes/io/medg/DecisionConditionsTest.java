package unbbayes.io.medg;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Locale;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.exceptions.IOMebnException;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.builtInRV.BuiltInRVEqualTo;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.medg.MultiEntityDecisionNode;

/** What the message of a save that stops advises in MEDG: UnBBayes' own .ubf keeps a condition, but not a decision node (#3564). */
public class DecisionConditionsTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("Decisions");
	private final MFrag mFrag = new MFrag("Ship_MFrag", mebn);
	private OrdinaryVariable ship;
	private Locale locale;

	@Before
	public void make() throws Exception {
		locale = Locale.getDefault();
		Locale.setDefault(Locale.ENGLISH);
		mebn.addDomainMFrag(mFrag);
		ObjectEntity type = mebn.getObjectEntityContainer().createObjectEntity("Starship");
		ship = new OrdinaryVariable("s", type.getType(), mFrag);
		mFrag.addOrdinaryVariable(ship);
		// PR-OWL 2 files can't hold a comparison with an instance yet
		ObjectEntityInstance st0 = type.addInstance("ST0");
		mebn.getObjectEntityContainer().addEntityInstance(st0);
		NodeFormulaTree isSt0 = new NodeFormulaTree("=", EnumType.SIMPLE_OPERATOR, EnumSubType.EQUALTO, new BuiltInRVEqualTo());
		isSt0.addChild(new NodeFormulaTree("s", EnumType.OPERAND, EnumSubType.OVARIABLE, ship));
		isSt0.addChild(new NodeFormulaTree("ST0", EnumType.OPERAND, EnumSubType.ENTITY, st0));
		ContextNode context = new ContextNode("IsSt0", mFrag);
		mFrag.addContextNode(context);
		context.setFormulaTree(isSt0);
	}

	@After
	public void putLanguageBack() {
		Locale.setDefault(locale);
	}

	/** And the advice works: after the save that stopped, UnBBayes' own format has the whole condition. */
	@Test
	public void withoutDecisionsTheMessageNamesUbf() throws Exception {
		String message = failingSave();
		assertTrue(message, message.contains("IsSt0 in Ship_MFrag") && message.contains(".ubf"));

		ContextNode opened = savedAsPlainUbf().getContextNodeList().get(0);
		assertEquals("( s = ST0 )", opened.getFormulaTree().getFormulaViewText());
	}

	/** The plain format makes an ordinary node of a decision, so the message doesn't send anybody there. */
	@Test
	public void withADecisionItDoesNot() throws Exception {
		MultiEntityDecisionNode decision = new MultiEntityDecisionNode("Attack", mFrag);
		mFrag.addResidentNode(decision);
		decision.addArgument(ship, true);
		String message = failingSave();
		assertTrue(message, message.contains("IsSt0 in Ship_MFrag"));
		assertFalse(message, message.contains(".ubf"));

		ResidentNode opened = savedAsPlainUbf().getResidentNodeList().get(0);
		assertEquals("Attack", opened.getName());
		assertFalse(opened instanceof MultiEntityDecisionNode);
	}

	private MFrag savedAsPlainUbf() throws Exception {
		File ubf = new File(folder.getRoot(), "Plain.ubf");
		UbfIO.getInstance().saveMebn(ubf, mebn);
		return UbfIO.getInstance().loadMebn(ubf).getMFragByName("Ship_MFrag");
	}

	private String failingSave() throws Exception {
		try {
			((PROWL2DecisionIO) PROWL2DecisionIO.getInstance()).saveMebn(new File(folder.getRoot(), "My.owl"), mebn);
		} catch (IOMebnException e) {
			return e.getMessage();
		}
		fail("the condition was lost without a word");
		return null;
	}
}
