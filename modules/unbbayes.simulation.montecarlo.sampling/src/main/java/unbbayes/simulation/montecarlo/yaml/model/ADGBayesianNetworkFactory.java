package unbbayes.simulation.montecarlo.yaml.model;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.List;

import unbbayes.io.BaseIO;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.distributions.samples.SampleUtils;

/**
 * @author Alexandre B Barreto <adebarro@gmu.edu>
 * 
 */
public class ADGBayesianNetworkFactory {
	private static final String modelBN = "src/main/resources/bn/model.net";
	
	
	public static ProbabilisticNetwork createBN(String name, String label, 
			List<ProbabilisticNode> nodeL, List<Edge> edgeL) {

		ProbabilisticNetwork bn = loadEmptyBN();
		if (bn == null)
			return null;

		bn.setName(name);
		bn.setLabel(label);

		// insert nodes into BN
		for (Node node : nodeL) {
			ProbabilisticNode nodePb = (ProbabilisticNode) bn.getNode(node.getName());
			if (nodePb == null) {
				nodePb = (ProbabilisticNode) node;

				nodePb.getProbabilityFunction().addVariable(nodePb);

				bn.addNode(nodePb);

			}
		}

		// insert edges into BN
		for (Edge edge : edgeL) {
			Node fromNode = edge.getOriginNode();
			Node toNode = edge.getDestinationNode();

			Edge edgePb = bn.getEdge(fromNode, toNode);
			if (edgePb == null) {
				edgePb = edge;
			}
			try {
				bn.addEdge(edgePb);
			} catch (InvalidParentException e) {
				e.printStackTrace();
				return null;
			}
		}
		
		// a node may come without numbers, which means that every state has the same probability; compiling refuses zeros (UnBBayes#4250)
		for (Node node : bn.getNodes()) {
			new NormalizeTableFunction().applyFunction(((ProbabilisticNode) node).getProbabilityFunction());
		}

		JunctionTreeAlgorithm junctTree = new JunctionTreeAlgorithm(bn);
		try {
			junctTree.run();
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
		
		return bn;

	}
	
	public static ProbabilisticNetwork createBNFromFile(String bnPath, String bnName) {
		ProbabilisticNetwork bn = null;
		XMLBIFIO io = new XMLBIFIO();

		String bnFullName = null;

		if (bnPath != null) {
			bnFullName = bnPath + bnName;
		}

		else {
			return null;
		}

		try {
			bn = (ProbabilisticNetwork) io.load(new File(bnFullName));
		} catch (IOException e) {
			e.printStackTrace();
			return null;
		}
		
		JunctionTreeAlgorithm junctTree = new JunctionTreeAlgorithm(bn);
		junctTree.run();

		return bn;
	}

	public static boolean save(ProbabilisticNetwork bn, String bnPath, String bnName) {
		if (bn != null) {
			if (compileBN(bn).equals("OK") == false)
				return false;

			String directory = bnPath + bnName + "/";
			File dir = new File(directory);
			if (dir.exists() == false) {
				dir.mkdirs();
			}

			System.out.println("Saving the BN in the folder...");

			String bnName_xml = directory + bnName + ".xml";

			File file_xml = new File(bnName_xml);

			XMLBIFIO xmlFormat = new XMLBIFIO();

			try {
				// netFormat.save(file_net, net);
				xmlFormat.save(file_xml, bn);

				xmlFormat = null;
				// netFormat = null;

				return true;

			} catch (IOException e) {
				System.out.println(e.toString());
				return false;
			}

		}

		return true;
	}

	@SuppressWarnings("deprecation")
	public static String compileBN(ProbabilisticNetwork bn) {
		try {
			
			/*if (checkInconsistencies(convert(bn.getNodes())).size() != 0)
				return "NOK - List of Nodes inconsistent!!";
		*/
			bn.compile();
			return "OK";
		} catch (Exception e) {
			return e.toString();
		}
	}


	

	/*public static List<NodeADG> getADGNodeLisat(ProbabilisticNetwork bn) {
		List<NodeADG> nodeL = new ArrayList<>();
		for (Node node : bn.getNodes()) {
			ProbabilisticNode probNode = (ProbabilisticNode) node;
			NodeADG nodeADG = (NodeADG) probNode;
			int statesSize = node.getStatesSize();
			for (int i = 0; i < statesSize; i++) {
				
				double x = node.getPosition().x;
				double y = node.getPosition().y;
				nodeADG.setPosition(x, y);

				PotentialTable cptTb = probNode.getProbabilityFunction();
				float[] cptValues = cptTb.getValues();
				nodeADG.setCpt(cptValues);

			}

			nodeL.add(nodeADG);

			checkInconsistencies(nodeL);

		}
		return nodeL;
	}*/

	public static List<Edge> getEdges(ProbabilisticNetwork bn) {
		return bn.getEdges();
	}
	
	public static void setEvidences(ProbabilisticNetwork bn,Hashtable<ProbabilisticNode,Integer> evidences) {
		Enumeration<ProbabilisticNode> evEnum = evidences.keys();
		while (evEnum.hasMoreElements()) {
			ProbabilisticNode pNode = evEnum.nextElement();
			pNode.resetEvidence();
			pNode.resetLikelihood();
			
			int evidence = evidences.get(pNode).intValue();
			pNode.addFinding(evidence);
			
		}
		
		JunctionTreeAlgorithm algo = new JunctionTreeAlgorithm(bn);
		algo.propagate();
		
	}

	
	protected static ProbabilisticNetwork loadEmptyBN() {
		ProbabilisticNetwork net = null;
		BaseIO io = new NetIO();

		try {
			net = (ProbabilisticNetwork) io.load(new File(modelBN));
		} catch (IOException e) {
			e.printStackTrace();
		}
		io = null;

		return net;
	}

	/**
	 * This method check the nodes to find these kind of inconsistencies: - check if
	 * the cpt has a correct value - check if the sum of probabilities is equal 1.
	 * 
	 * @param list of nodes
	 * @return Hashtable which nodes and errors founded.
	 */
	private static Hashtable<ProbabilisticNode, String> checkInconsistencies(List<ProbabilisticNode> nodeL) {
		Hashtable<ProbabilisticNode, String> inconsistences = new Hashtable<>();

		for (Node nnode : nodeL) {
			ProbabilisticNode node = (ProbabilisticNode)nnode;
			List<String> errors = new ArrayList<>();

			int cptSize = node.getStatesSize();
			List<Node> parentL = node.getParents();

			for (int i = 0; i < parentL.size(); i++) {
				Node parent = parentL.get(i);
				cptSize = cptSize * parent.getStatesSize();
			}

			// check if cpt has correct size
			float[] cpt = node.getProbabilityFunction().getValues();
			if (cpt.length != cptSize) {
				String error = "cpt need to have " + cptSize + " however has " + cpt.length;
				errors.add(error);
			}

			else {
				// check if sum of probabilities is different than zero
				for (int i = 0; i < cpt.length;) {
					float sum = 0;
					float[] testValues = new float[node.getStatesSize()];
					for (int j = 0; j < node.getStatesSize(); j++, i++) {
						sum = sum + cpt[i];
						testValues[j] = cpt[i];
					}

					if (Math.round(sum) != 1) {
						String errosValues = SampleUtils.parseToString(testValues);
						String error = "the sum of probabilities is difference than zero - probability table: ["
								+ errosValues + "]";
						errors.add(error);
					}
				}

			}

			if (errors.size() > 0)
				inconsistences.put(node, errors.toString());
		}

		return inconsistences;
	}

	
	
	public static List<ProbabilisticNode> convert(List<Node>nodeL){
		List<ProbabilisticNode> pnodeL = new ArrayList<>();
		
		for (Node node : nodeL) {
			ProbabilisticNode pnode = (ProbabilisticNode)node;
			pnodeL.add(pnode);
		}
		
		return pnodeL;
	}

}
