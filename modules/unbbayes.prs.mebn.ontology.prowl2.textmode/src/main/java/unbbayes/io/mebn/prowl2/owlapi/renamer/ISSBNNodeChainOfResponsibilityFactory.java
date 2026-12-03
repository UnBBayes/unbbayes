package unbbayes.io.mebn.prowl2.owlapi.renamer;

import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * Common interface for classes that will instantiate
 * {@link ISSBNNodeChainOfResponsibility}
 * 
 * @author cardialfly
 */
public interface ISSBNNodeChainOfResponsibilityFactory {

	public ISSBNNodeChainOfResponsibility getInstance(MultiEntityBayesianNetwork mebn);

}
