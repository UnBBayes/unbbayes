import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.LikelihoodExtractor;

/** The junction tree, with the calls of the network window. */
class JunctionTreeMethod extends UnBBayesMethod {

	protected JunctionTreeAlgorithm algorithm;

	JunctionTreeMethod() {
		this("junction-tree");
	}

	protected JunctionTreeMethod(String name) {
		super(name);
	}

	@Override
	public boolean takes(Kind kind) {
		return true;
	}

	@Override
	public boolean has(Situation situation) {
		return situation != Situation.EARLY;
	}

	@Override
	protected void compile() throws Exception {
		algorithm = new JunctionTreeAlgorithm(network);
		algorithm.run();
	}

	@Override
	protected void compileAgain() throws Exception {
		network.setFirstInitialization(true); // the window does it; without it, Clear evidence shows the old tables (#3365)
		algorithm.run();
	}

	@Override
	public void enter(int node, Kind kind, int state, float[] numbers) throws Exception {
		// the choice "Use soft evidence instead of likelihood evidence"
		if (kind == Kind.NEW_PROBABILITIES) {
			algorithm.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
		} else if (kind == Kind.UNCERTAIN) {
			algorithm.setLikelihoodExtractor(LikelihoodExtractor.newInstance());
		}
		super.enter(node, kind, state, numbers);
	}

	@Override
	public void takeBack(int node) throws Exception {
		super.takeBack(node);
		algorithm.removeVirtualNodes(node(node));
	}

	@Override
	public void clear() throws Exception {
		algorithm.reset();
	}

	@Override
	public Shown calculate(long samples) throws Refused, Exception {
		try {
			algorithm.propagate();
			JunctionTreeAlgorithm.checkEvidence(algorithm);
		} catch (ImpossibleEvidenceException e) {
			throw new Refused(e);
		}
		return new Shown(marginals(), null, 0);
	}

	@Override
	public Shown shown() {
		return new Shown(marginals(), null, 0);
	}
}
