package unbbayes.simulation.montecarlo.yaml.model;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;


import unbbayes.io.BaseIO;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.distributions.samples.SampleUtils;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;

/**
 * /**
 * @author Alexandre B Barreto <adebarro@gmu.edu>
 * 
 * 
 * This interfaces handle the use complexity of UNBBayes and provides an adapter to external consumers 
 * which does not have a deep knowledge about Bayesian Network (BN)
 */
public class BayesianNetworkAdapter implements IBayesianNetwork {
	
	private static final String modelBN = "src/main/resources/bn/model.net";

	private String id;
	private String name;
	private String description;
	private Hashtable<String, Node> nodes;
	private Hashtable<String, Edge> edges;

	private boolean isCompiled = false;

	private ProbabilisticNetwork net = null;

	private JunctionTreeAlgorithm algo = null;

	private String algoName;

	public BayesianNetworkAdapter(String id, String name, String description, String algo, List<Node> nodeL,
			List<Edge> edgeL) {
		this.id = id;
		this.name = name;
		if (algo != null) {
			algoName = algo;
		}

		else {
			algoName = "JunctionTree";
		}

		this.description = description;
		this.nodes = new Hashtable<>();
		this.edges = new Hashtable<>();

		for (Node node : nodeL)
			createNode(node);

		for (Edge edge : edgeL)
			createEdge(edge);
	}

	public BayesianNetworkAdapter(String id, String name, String description, String algo) {
		this.id = id;
		this.name = name;
		if (algo != null) {
			algoName = algo;
		}

		else {
			algoName = "JunctionTree";
		}

		this.description = description;
		this.nodes = new Hashtable<>();
		this.edges = new Hashtable<>();
	}

	@Override
	public String getId() {
		return id;
	}

	@Override
	public String getName() {
		return name;
	}

	@Override
	public String getDescription() {
		return description;
	}

	@Override
	public void setAlgo(String algo) {
		this.algoName = algo;
	}

	@Override
	public ProbabilisticNetwork getProbabilisticNetwork() {
		return this.net;
	}

	public void setProbabilisticNetwork(ProbabilisticNetwork net) {
		this.net = net;
	}

	@Override
	public Hashtable<String, Node> getNodes() {
		return nodes;
	}

	@Override
	public Hashtable<String, Edge> getEdges() {
		return edges;
	}
	
	public JunctionTreeAlgorithm getAlgo() {
		return this.algo;
	}

	@Override
	public void createNode(Node node) {
		nodes.put(node.getId(), node);
	}

	@Override
	public void createEdge(Edge edge) {
		edges.put(edge.getId(), edge);
	}

	@Override
	public Hashtable<String, Node> updateBN(List<Node> nodeL, List<Edge> edgeL) {
		IBayesianNetwork nBn = BayesianNetworkFactory.createBN(this.id, this.algoName, this.description, nodeL, edgeL);
		this.net=nBn.getProbabilisticNetwork();
		this.algo=nBn.getAlgo();
		return compile();
	}

	@Override
	public boolean save(String bnPath, String bnName) {
		if (net != null) {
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
				//netFormat.save(file_net, net);
				xmlFormat.save(file_xml, net);

				xmlFormat = null;
			//	netFormat = null;

				return true;

			} catch (IOException e) {
				System.out.println(e.toString());
				return false;
			}

		}

		return true;
	}

	@Override
	public boolean print(String path, String fileName, String fileFormat) {
		// TODO Auto-generated method stub
		return false;
	}

	
	/**
	 *This method check all inconsistencies that can exists in the code 
	 *and starts the inference algorithm, which calculates the marginal table for each node in the BN.
	 *@return a Hashtable which nodes with their marginal table set. 
	 */
	@Override
	public Hashtable<String, Node> compile() {
		List<Node> nodeL = new ArrayList<>(nodes.values());

		if (checkInconsistencies(nodeL).size() != 0) {
			return null;
		}

		else {

			algo.run();

			for (int i = 0; i < net.getNodes().size(); i++) {
				ProbabilisticNode pNode = (ProbabilisticNode) net.getNodes().get(i);
				String id = pNode.getName();

				int state_size = pNode.getStatesSize();
				float[] marginal = new float[state_size];
				for (int j = 0; j < state_size; j++) {
					marginal[j] = pNode.getMarginalAt(j);
				}

				Node node = this.nodes.get(id);
				node.setMarginal(marginal);
			}
			isCompiled = true;
			return nodes;
		}

	}

	/**
	 * This method set the evidences passed as parameter, apply the inference engine, which propagated them into BN.
	 * After it all node has this new knowledge set in their marginal probabilities.
	 * @param list of evidences
	 * @return Hashtable which nodes with the new marginal tables 
	 * */
	@Override
	public Hashtable<String, Node> setEvidences(List<Evidence> evidences) {
		List<Node> nodeL = new ArrayList<>(nodes.values());

		if (checkInconsistencies(nodeL).size() != 0) {
			return null;
		}

		if (algo == null) {
			algo = new JunctionTreeAlgorithm(net);
			algo.run();
		}
		
		else {
			algo.resetEvidences(net);
		}

		if (isCompiled == false)
			compile();
		
		
		

		// reset all evidences
		for (unbbayes.prs.Node node : net.getNodes()) {
			ProbabilisticNode pNode = (ProbabilisticNode) node;
			pNode.resetEvidence();
			pNode.resetLikelihood();
		}

		for (Evidence evidence : evidences) {
			String nodeId = evidence.getNodeID();
			int statusIndex = evidence.getStatusID();

			ProbabilisticNode pNode = (ProbabilisticNode) net.getNode(nodeId);
			pNode.addFinding(statusIndex);
		}

		algo.propagate();

		for (int i = 0; i < net.getNodes().size(); i++) {
			ProbabilisticNode pNode = (ProbabilisticNode) net.getNodes().get(i);
			String id = pNode.getName();

			int state_size = pNode.getStatesSize();
			float[] marginal = new float[state_size];
			for (int j = 0; j < state_size; j++) {
				marginal[j] = pNode.getMarginalAt(j);
			}

			Node node = this.nodes.get(id);
			node.setMarginal(marginal);
		}

		return nodes;
	}

	/**
	 * This method check the nodes to find these kind of inconsistencies:
	 * 		- check if the cpt has a correct value
	 * 		- check if the sum of probabilities is equal 1.
	 * @param list of nodes
	 * @return Hashtable which nodes and errors founded. 
	 * */
	public Hashtable<Node, String> checkInconsistencies(List<Node> nodeL) {
		Hashtable<Node, String> inconsistences = new Hashtable<>();

		for (Node node : nodeL) {
			List<String> errors = new ArrayList<>();

			int cptSize = node.getStates().size();
			for (Node parent : node.getParents()) {
				cptSize = cptSize * parent.getStates().size();
			}

			// check if cpt has correct size
			float[] cpt = node.getCpt();
			if (cpt.length != cptSize) {
				String error = "cpt need to have " + cptSize + " however has " + cpt.length;
				errors.add(error);
			}

			else {
				// check if sum of probabilities is different than zero
				for (int i = 0; i < cpt.length;) {
					float sum = 0;
					float[] testValues = new float[node.getStates().size()];
					for (int j = 0; j < node.getStates().size(); j++, i++) {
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

	/**
	 * @return return a empty (template) BN
	 */

	public static ProbabilisticNetwork loadEmptyBN() {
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

	/*
	 * private boolean createBN() { net = loadEmptyBN();
	 * 
	 * if (net == null) return false;
	 * 
	 * // insert nodes into BN for (Node node : new ArrayList<>(nodes.values())) {
	 * ProbabilisticNode nodePb = (ProbabilisticNode) net.getNode(node.getName());
	 * if (nodePb == null) { nodePb = new ProbabilisticNode();
	 * nodePb.setName(node.getId()); nodePb.setDescription(node.getDescription());
	 * nodePb.setPosition(node.getPosX(), node.getPosY());
	 * nodePb.setColor(node.getColor());
	 * 
	 * for (String state : node.getStates()) { nodePb.appendState(state); }
	 * 
	 * net.addNode(nodePb); } }
	 * 
	 * // insert edges into BN for (Edge edge : new ArrayList<>(edges.values())) {
	 * String fromNodeName = edge.getParentNode().getId(); String toNodeName =
	 * edge.getChildNode().getId(); unbbayes.prs.Node fromNode =
	 * net.getNode(fromNodeName); unbbayes.prs.Node toNode =
	 * net.getNode(toNodeName);
	 * 
	 * unbbayes.prs.Edge edgePb = net.getEdge(fromNode, toNode); if (edgePb == null)
	 * { edgePb = new unbbayes.prs.Edge(fromNode, toNode); } try {
	 * net.addEdge(edgePb); } catch (InvalidParentException e) {
	 * e.printStackTrace(); return false; } }
	 * 
	 * for (Node node : new ArrayList<>(nodes.values())) { updateCPT(node);
	 * 
	 * }
	 * 
	 * return true;
	 * 
	 * }
	 */

	public static void updateNotWorkCPT(Node node, ProbabilisticNetwork net) {
		unbbayes.prs.Node pNode = net.getNode(node.getId());
		PotentialTable cptTb = ((ProbabilisticNode) pNode).getProbabilityFunction();

		int parent_number = node.getParents().size();

		if (parent_number == 0) {
			int[] coordinate = cptTb.getMultidimensionalCoord(0);// coord.lengh = 1
			coordinate[0]=0;
			cptTb.setValue(coordinate, 0.7f);
			cptTb.setValue(coordinate, 0.3f);
			

			/*for (int i = 0; i < pNode.getStatesSize(); i++) {
				String statePb = pNode.getStateAt(i);
				int index = node.getStates().indexOf(statePb);
				cptTb.setValue(coordinate[0], node.getCpt()[index]);
			}*/
				
		}

		else {
			int[] coordinate = cptTb.getMultidimensionalCoord(0);// coord.lengh = n dimensions

			for (int i = 0; i < pNode.getStatesSize(); i++) {
				String statePb = pNode.getStateAt(i);
				int index = node.getStates().indexOf(statePb);
				cptTb.setValue(coordinate, node.getCpt()[index]);
				for (int j=1; j<coordinate.length;j++) {
					ProbabilisticNode parent = (ProbabilisticNode) pNode.getParents().get(j-1);
					for (int k=0; k<parent.getStatesSize();k++) {
						String stateParent = parent.getStateAt(k);
						String parentName = parent.getName();
						
						for (Node parentNode : node.getParents()) {
							if (parentNode.getId().equals(parentName)) {
								int indexParent = parentNode.getStates().indexOf(stateParent);
								cptTb.setValue(coordinate, parentNode.getCpt()[indexParent]);
							}
						}
						
						
					}
					
				}
			}

		}
		/*
		 * para o no 1 int [] coordinate =
		 * cptTb.getMultidimensionalCoord(0);//coord.lengh = 1 coordinate[0]=1;
		 * cptTb.setValue(coordinate, 0.7f);
		 * 
		 * coordinate[0]=0; 
		 * cptTb.setValue(coordinate, 0.3f);
		 * 
		 * //para o no 3 coordinate = cptTb.getMultidimensionalCoord(0);//coord.lengh =
		 * 3 //... pra cada iteracao do for (for 3 dimensoes) //(n3 = true, n1=true,
		 * n2=false) coordinate[0]=1; coordinate [1]=1; coordinate[2]=0;
		 * cptTb.setValue(coordinate, 0.3f);
		 * 
		 * //(n3 = true, n1=false, n2=false) coordinate[0]=1; coordinate [1]=0;
		 * coordinate[2]=0; cptTb.setValue(coordinate, 0.6f);
		 * 
		 * //(n3 = novoestado, n1=false, n2=false) coordinate[0]=2; coordinate [1]=0;
		 * coordinate[2]=0; cptTb.setValue(coordinate, 0.6f);
		 * 
		 * 
		 * Node nodex = (Node) cptTb.getVariableAt(0); if
		 * (nodex.getStates().get(0).equals("false")) {
		 * 
		 * }
		 * 
		 * 
		 * 
		 */

		/*float[] cptValues = node.getCpt();

		for (int i = 0; i < cptValues.length; i++) {
			if (i < cptTb.tableSize())
				cptTb.setValue(i, cptValues[i]);
			else
				cptTb.addValueAt(i, cptValues[i]);
		}*/
	}

	/**
	 * This method update the cpt using a hard code method.
	 * In this method the cpt is build using follow procedure.
	 * 
	 * 	Ex. p1 2 states and there is no father
	 * 
	 * 				| state 1 |
	 * 	p1 state1	|	0	  |
	 *  p1 state2	|	1	  |
	 *  p1 state3	|	2	  |	
	 * 	
	 * Ex. (p2 && p3) |p1
	 * 	p1 (3 states)
	 * 	p2 (2 states)
	 * 	p3	(2 states)
	 * 
	 * 				|	n2 - state1	   	 |		n2_state2		|
	 * 				|n1 state1|n1-state2 |n1 state1|  n1-state2 |
	 * 	p1 state 1	|	0	  |    3     |    6     |	9       |
	 * 	p1 state 2	|	1	  |    4     |    7     |   10      |
	 *  p1 state 3	|	2	  |    5     |    8 	|   11      |	

	 * Ex. (p2 && p3) |p1
	 * 	p1 (2 states)
	 * 	p2 (2 states)
	 * 	p3	(2 states)
	 * 
	 * 				|	n2 - state1	   	 |		n2_state2		|
	 * 				|n1 state1|n1-state2 |n1 state1|  n1-state2 |
	 * 	p1 state 1	|	0	  |    2     |    4     |	6       |
	 * 	p1 state 2	|	1	  |    3     |    5     |   7      |

	 * 
	 * After it all node has their cpt set.
	 * @param list of nodes and a probabilistic network
	 * */
	public static void updateCPT(Node node, ProbabilisticNetwork net) {
		ProbabilisticNode pNode = (ProbabilisticNode) net.getNode(node.getId());
		PotentialTable cptTb = pNode.getProbabilityFunction();

		float[] cptValues = node.getCpt();

		for (int i = 0; i < cptValues.length; i++) {
			if (i < cptTb.tableSize())
				cptTb.setValue(i, cptValues[i]);
			else
				cptTb.addValueAt(i, cptValues[i]);
		}
	}

	public void initAlgo() {
		if (algoName.equals("JunctionTree")) {
			this.algo = new JunctionTreeAlgorithm(net);
		}
	}
	
	

}
