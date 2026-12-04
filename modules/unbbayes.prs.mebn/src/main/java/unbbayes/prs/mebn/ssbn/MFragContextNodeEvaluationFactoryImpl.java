package unbbayes.prs.mebn.ssbn;

/**
 * Default implementation of {@link IMFragContextNodeEvaluationFactory}.
 * This factory instantiates {@link MFragContextNodeAvaliator2}.
 * @author cardialfly
 */
public class MFragContextNodeEvaluationFactoryImpl implements IMFragContextNodeEvaluationFactory {

	/**
	 * Default constructor of factories should be public,
	 * to enable easy instantiation by reflection.
	 */
	public MFragContextNodeEvaluationFactoryImpl() {}

	@Override
	public IMFragContextNodeAvaliator getInstance(SSBN ssbn) {
		return new MFragContextNodeAvaliator2(ssbn);
	}

}
