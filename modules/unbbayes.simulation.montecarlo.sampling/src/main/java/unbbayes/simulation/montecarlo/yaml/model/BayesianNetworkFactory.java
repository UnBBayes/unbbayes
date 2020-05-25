package unbbayes.simulation.montecarlo.yaml.model;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import unbbayes.io.XMLBIFIO;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;

/**
 * @author Alexandre B Barreto <adebarro@gmu.edu>
 * 
 * */
public class BayesianNetworkFactory {
	
	public static IBayesianNetwork createBN (String id, String name, String description, 
			List<Node> nodeL,
			List<Edge> edgeL) {
		IBayesianNetwork bn = new BayesianNetworkAdapter(id, name, description, null,nodeL, edgeL);
		
		if (bn.checkInconsistencies(nodeL).size() != 0)
			return null;
		
		ProbabilisticNetwork net = BayesianNetworkAdapter.loadEmptyBN();
		
		if (net == null)
			return null;

		// insert nodes into BN
		for (Node node : nodeL) {
			ProbabilisticNode nodePb = (ProbabilisticNode) net.getNode(node.getName());
			if (nodePb == null) {
				nodePb = new ProbabilisticNode();
				nodePb.setName(node.getId());
				nodePb.setDescription(node.getDescription());
				nodePb.setPosition(node.getPosX(), node.getPosY());
				nodePb.setColor(node.getColor());

				for (String state : node.getStates()) {
					nodePb.appendState(state);
				}
				
				nodePb.getProbabilityFunction().addVariable(nodePb);

				net.addNode(nodePb);
				
			}
		}

		// insert edges into BN
		for (Edge edge : edgeL) {
			String fromNodeName = edge.getParentNode().getId();
			String toNodeName = edge.getChildNode().getId();
			unbbayes.prs.Node fromNode = net.getNode(fromNodeName);
			unbbayes.prs.Node toNode = net.getNode(toNodeName);

			unbbayes.prs.Edge edgePb = net.getEdge(fromNode, toNode);
			if (edgePb == null) {
				edgePb = new unbbayes.prs.Edge(fromNode, toNode);
			}
			try {
				net.addEdge(edgePb);
			} catch (InvalidParentException e) {
				e.printStackTrace();
				return null;
			}
		}

		for (Node node :nodeL) {
			BayesianNetworkAdapter.updateCPT(node, net);
		}

		
		bn.setProbabilisticNetwork(net);
		bn.initAlgo();
		return bn;
		
	}
	
	public static IBayesianNetwork createBNFromFile(String bnPath, String bnName) {
		IBayesianNetwork bn = null;
		ProbabilisticNetwork net = null;
		XMLBIFIO io = new XMLBIFIO();

		String bnFullName = null;

		if (bnPath != null) {
			bnFullName = bnPath + bnName;
		}

		else {
			return null;
		}

		try {
			net = (ProbabilisticNetwork) io.load(new File(bnFullName));
		} catch (IOException e) {
			e.printStackTrace();
			return null;
		}

		String id = net.getId();
		String name = net.getName();
		String description = net.getName();
		String algo = null;
		
		
		
		bn = new BayesianNetworkAdapter(id, name, description, algo);
		bn.setProbabilisticNetwork(net);

		// load nodes
		for (unbbayes.prs.Node node : net.getNodes()) {
			String nId = node.getName();
			String nName = node.getName();
			String nDescription = node.getDescription();

			Node nNode = new Node(nId, nName, nDescription, "ProbabilisticVariable");

			int statesSize = node.getStatesSize();
			for (int i = 0; i < statesSize; i++) {
				String state = node.getStateAt(i);
				nNode.setState(state);

			}

			Color color = node.getColor();
			nNode.setColor(color);

			double x = node.getPosition().x;
			double y = node.getPosition().y;
			nNode.setPosX(x);
			nNode.setPosY(y);

			ProbabilisticNode probNode = (ProbabilisticNode) node;
			PotentialTable cptTb = probNode.getProbabilityFunction();
			float[] cptValues = cptTb.getValues();
			nNode.setCpt(cptValues);
			


			bn.createNode(nNode);
		}

		// load edges
		for (unbbayes.prs.Edge edge : net.getEdges()) {
			unbbayes.prs.Node parentNode = edge.getOriginNode();
			String pId = parentNode.getName();
			Node pNode = bn.getNodes().get(pId);

			unbbayes.prs.Node childNode = edge.getDestinationNode();
			String cId = childNode.getName();
			Node cNode = bn.getNodes().get(cId);

			Edge edgeAd = new Edge(pId + "-" + cId, pNode, cNode);
		//	cNode.addParents(pNode);
			bn.createEdge(edgeAd);
		}
		
		List<Node> nodeL = new ArrayList<>(bn.getNodes().values());
		
		if (bn.checkInconsistencies(nodeL).size() != 0)
			return null;
		
		bn.initAlgo();
		
		return bn;
	}
	
	
	
	
	
	

}
