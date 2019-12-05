/**
 * 
 */
package unbbayes.prs.mebn.prowl2;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import unbbayes.TextModeRunner;
import unbbayes.io.mebn.MebnIO;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.prs.mebn.ssbn.ISSBNGenerator;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure;
import unbbayes.util.Debug;

/**
 * 
 * This class runs UnBBayes in text-mode
 * Currently, it works only for UnBBayes-MEBN and PR-OWL 2 by
 * loading a UBF version 2 (i.e. UBF + PR-OWL 2), 
 * generating SSBN using Laskey algorithm and HermiT,
 * and printing into sysout the result.
 * 
 * It may not be useful now, but it might a good sample as API.
 * 
 * Currently, it works only for a single query.
 * 
 * We are expecting to extend this class in order to execute
 * other modules as text mode as well.
 * @author Shou Matsumoto
 *
 */
public class PROWL2TextModeRunner extends TextModeRunner {

	/**
	 * Default constructor
	 */
	public PROWL2TextModeRunner() {
		super();

		try {
			// customize SSBN generator
			ISSBNGenerator generator = getSSBNgenerator();
			if (generator == null) {
				LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
				parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
				parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
				parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
				parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
				generator = new LaskeySSBNGenerator(parameters);
				setSSBNgenerator(generator);
			}
			if (generator instanceof LaskeySSBNGenerator) {
				// add support for polymorphism
				((LaskeySSBNGenerator) generator).setBuilderStructure(AliasNodeBuilderStructure.newInstance());
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to customize SSBN generator in constructor: " + e.getMessage()
					+ ". This exception will be ignored...");
		}

	}
	
	/**
	 * @deprecated use {@link #executeQueryLaskeyAlgorithm(java.util.List, KnowledgeBase, MultiEntityBayesianNetwork)}
	 * with {@link #buildQuery(MultiEntityBayesianNetwork, String, String...)}
	 */
	@Deprecated
	@Override
	public ProbabilisticNetwork callLaskeyAlgorithm(MultiEntityBayesianNetwork mebn, KnowledgeBase kb,
			Collection<QueryNodeNameAndArguments> queryNodeNamesAndParameters) throws Exception {
		return super.callLaskeyAlgorithm(mebn, kb, queryNodeNamesAndParameters);
	}
	
	/**
	 * Helper method to build an instance of {@link Query}
	 * to be used in {@link #executeQueryLaskeyAlgorithm(List, KnowledgeBase, MultiEntityBayesianNetwork)}
	 * @param mebn
	 * @param nodeName
	 * @param arguments
	 * @return
	 */
	public Query buildQuery(MultiEntityBayesianNetwork mebn, String nodeName, String...arguments) {
		
		if (mebn == null) {
			throw new NullPointerException("MEBN should not be null");
		}
		if (nodeName == null 
				|| nodeName.isEmpty()) {
			throw new IllegalArgumentException("Queried resident node name should not be null/empty");
		}
		if (arguments == null) {
			arguments = new String[0];
		}
		
		// extract the resident node to query
		ResidentNode resident = mebn.getDomainResidentNode(nodeName);
		
		// check if arguments are matching
		if (arguments.length != resident.getOrdinaryVariableList().size()) {
			throw new IllegalArgumentException("Expected number of arguments of node " + resident 
					+ " is " + resident.getOrdinaryVariableList().size()
					+ ", but " + arguments.length + " was provided.");
		}
		
		// convert list of names of arguments to actual arguments of OVInstance
		List<OVInstance> actualArgs = new ArrayList<>();
		for (int argIndex = 0; argIndex < arguments.length; argIndex++) {
			// extract the variable of argument in current index
			OrdinaryVariable ov = resident.getOrdinaryVariableByIndex(argIndex);
			// create the argument
			actualArgs.add(OVInstance.getInstance(ov,
					LiteralEntityInstance.getInstance(arguments[argIndex], ov.getValueType())));
		}
		
		// return the query
		return new Query(resident, actualArgs);
	}

	/**
	 * Reads a UBF + PR-OWL 2, and executes a query using laskey's algorithm + HermiT
	 * @param args : ubfVer2File queryNodeName [argumentsOfQuery]+
	 */
	public static void main(String[] args) {
		if (args.length < 2) {
			System.err.println("params: <ubfVer2File> <queryNodeName> [<argumentsOfQuery>]*");
			return;
		}
		try {
			
			PROWL2TextModeRunner textModeRunner = new PROWL2TextModeRunner();
			
			// load owl2 only (content in ubf is not needed when not using GUI)
			MebnIO mebnIO = OWLAPICompatiblePROWL2IO.newInstance();
			File owlFile = new File(args[0]);
			
			
			MultiEntityBayesianNetwork mebn = mebnIO.loadMebn(owlFile);

			
			// initialize kb
			KnowledgeBase knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn, null);
			knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
			
			// load kb
			knowledgeBase.loadModule(owlFile, true);
			
			
			knowledgeBase = textModeRunner.fillFindings(mebn,knowledgeBase);
			
			
			// extract params for queries
			String[] queryParam = new String[args.length - 2];
			for (int i = 0; i < queryParam.length; i++) {
				queryParam[i] = args[i+2];
			}
			
			ProbabilisticNetwork net = textModeRunner.executeQueryLaskeyAlgorithm(
					Collections.singletonList(textModeRunner.buildQuery(mebn, args[1], queryParam)), 
					knowledgeBase, mebn);
			
			// printing the probabilities
			for (Node node : net.getNodes()) {
				if (node instanceof ProbabilisticNode) {
					ProbabilisticNode probNode = (ProbabilisticNode) node;
					System.out.println(probNode + " : ");
					for (int state = 0; state < probNode.getStatesSize(); state++) {
						System.out.println("\t State = " + probNode.getStateAt(state) + ", prob = " + probNode.getMarginalAt(state));
					}
				}
			}
			
		} catch (Exception e) {
			e.printStackTrace();
		}
		
	}

}
