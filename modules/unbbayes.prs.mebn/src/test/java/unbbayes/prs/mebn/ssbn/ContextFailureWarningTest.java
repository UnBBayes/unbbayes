package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.entity.TypeContainer;
import unbbayes.prs.mebn.ssbn.exception.ImplementationRestrictionException;
import unbbayes.prs.mebn.ssbn.exception.MFragContextFailException;

/**
 * When the context nodes of an MFrag instance cannot be evaluated, SSBN construction uses the
 * default distribution and now records one warning naming the MFrag (#339).
 */
public class ContextFailureWarningTest {

	private SSBN ssbn;

	private MFragInstance evaluateWithFailure(final Exception failure) throws Exception {
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("TestMEBN");
		MFrag mFrag = new MFrag("Starship_MFrag", mebn);
		OrdinaryVariable st = new OrdinaryVariable("st", TypeContainer.getDefaultType(), mFrag);
		MFragInstance instance = MFragInstance.getInstance(mFrag);
		instance.addOVValue(st, "ST4");

		ssbn = new SSBN();
		BuilderStructureImpl builder = BuilderStructureImpl.newInstance();
		builder.setSSBN(ssbn);
		builder.setContextEvaluationFactory(new IMFragContextNodeEvaluationFactory() {
			public IMFragContextNodeAvaliator getInstance(SSBN ssbn) {
				return new IMFragContextNodeAvaliator() {
					public MFragInstance evaluateMFragContextNodes(MFragInstance mFragInstance)
							throws ImplementationRestrictionException, MFragContextFailException {
						if (failure instanceof ImplementationRestrictionException) {
							throw (ImplementationRestrictionException) failure;
						}
						throw (MFragContextFailException) failure;
					}
				};
			}
		});
		builder.evaluateMFragInstance(instance, null);
		return instance;
	}

	private void assertOneWarning(MFragInstance instance, Exception failure) {
		assertTrue(instance.isUsingDefaultDistribution());
		assertEquals(1, ssbn.getWarningList().size());
		SSBNWarning warning = ssbn.getWarningList().get(0);
		assertEquals(SSBNWarning.CONTEXT_NODE_FAILURE, warning.getCode());
		assertSame(failure, warning.getException());
		assertSame(instance, warning.getArguments()[0]);
		assertTrue(warning.getExplanation().length() > 0);
		String details = warning.getDetalhedExplanation();
		assertTrue(details, details.contains("Starship_MFrag"));
		assertTrue(details, details.contains("ST4"));
		assertTrue(details, details.contains(failure.getMessage()));
	}

	@Test
	public void contextFailureIsAWarning() throws Exception {
		Exception failure = new MFragContextFailException("no entity satisfies the context");
		assertOneWarning(evaluateWithFailure(failure), failure);
	}

	@Test
	public void implementationRestrictionIsAWarning() throws Exception {
		Exception failure = new ImplementationRestrictionException("more than one value for st");
		assertOneWarning(evaluateWithFailure(failure), failure);
	}

	@Test
	public void warningPanelShowsAWarningWithoutANode() throws Exception {
		Exception failure = new MFragContextFailException("no entity satisfies the context");
		evaluateWithFailure(failure);
		unbbayes.gui.mebn.WarningPanel panel = new unbbayes.gui.mebn.WarningPanel(null);
		panel.setListWarningAndUpdateText(ssbn.getWarningList());
		assertTrue(panel.getDescriptionText(), panel.getDescriptionText().contains("Starship_MFrag"));
	}
}
