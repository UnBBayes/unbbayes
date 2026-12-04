package unbbayes.util.extension.bn.inference;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import junit.framework.TestCase;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.cpt.impl.UniformTableFunction;
import unbbayes.prs.exception.InvalidParentException;

public class ICIFactorizationJunctionTreeAlgorithmTest extends TestCase {

	public ICIFactorizationJunctionTreeAlgorithmTest(String name) {
		super(name);
	}

	protected void setUp() throws Exception {
		super.setUp();
		
	}

	protected void tearDown() throws Exception {
		super.tearDown();
	}

	/**
	 * Tests and compares the junction tree build time and evidence propagation time
	 * of {@link JunctionTreeAlgorithm} and {@link ICIFactorizationJunctionTreeAlgorithm}
	 * for a 2-level network like the following:
	 * <pre>
	 * P1 P2 P3 ... Pk
	 *  |  |  | ... |
	 *  V  V  V     V
	 *  ( Noisy_Max )--->C1--->C2
	 * </pre>
	 * Nodes P1,...,Pk are common parent of Noisy_Max, which has noisy-max distribution.
	 */
	public final void testPropagate() {
		int maxK = 11;	// the max number of K
		int numParentStates = 3;	// how many states P1,...,Pk will have
		int numChildStates = 2;		// how many states N1,...,Nk will have
		long seed = System.currentTimeMillis();
		Random random = new Random(seed);
		
		System.out.println("***************************************");
		System.out.println("Seed = " + seed);
		System.out.println("***************************************");
		
		// just create the net. Use 2 nets, so that one won't interfere the other
		ProbabilisticNetwork netJT = new ProbabilisticNetwork("JT");
		ProbabilisticNetwork netICI = new ProbabilisticNetwork("ICI");
		List<ProbabilisticNode> parentsJT = new ArrayList<ProbabilisticNode>(maxK);	// list of P1,...,Pk
		List<ProbabilisticNode> parentsICI = new ArrayList<ProbabilisticNode>(maxK);	// list of P1,...,Pk
		
		
		// the printing format will be:
		// <K> , <time to compile JT> , <time to compile ICI> , <mean time to propagate evidence JT> , <mean time to propagate evidence ICI>
		
		// create common children
		ProbabilisticNode childJT = new ProbabilisticNode();
		ProbabilisticNode childICI = new ProbabilisticNode();
		childJT.setName("NoisyMax");
		childICI.setName("NoisyMax");
		childJT.setDescription(childJT.getName());
		childICI.setDescription(childICI.getName());
		for (int j = 0; j < numChildStates; j++) {
			childJT.appendState(""+j);
			childICI.appendState(""+j);
		}
		childJT.getProbabilityFunction().addVariable(childJT);
		childICI.getProbabilityFunction().addVariable(childICI);
		netJT.addNode(childJT);
		netICI.addNode(childICI);
		

		
		// create parents P1,...,Pk for this iteration
		for (int i = 0; i < maxK; i++) {
			ProbabilisticNode nodeJT = new ProbabilisticNode();
			ProbabilisticNode nodeICI = new ProbabilisticNode();
			nodeJT.setName("P" + i );
			nodeICI.setName("P"+ i );
			nodeJT.setDescription(nodeJT.getName());
			nodeICI.setDescription(nodeICI.getName());
			for (int j = 0; j < numParentStates; j++) {
				nodeJT.appendState(""+j);
				nodeICI.appendState(""+j);
			}
			nodeJT.getProbabilityFunction().addVariable(nodeJT);
			nodeICI.getProbabilityFunction().addVariable(nodeICI);
			netJT.addNode(nodeJT);
			netICI.addNode(nodeICI);
			
			// connect to child
			try {
				netJT.addEdge(new Edge(nodeJT, childJT));
				netICI.addEdge(new Edge(nodeICI, childICI));
			} catch (InvalidParentException e) {
				throw new RuntimeException(e);
			}
			
			parentsJT.add(nodeJT);
			parentsICI.add(nodeICI);
		}
		
		// create descendants C1 and C2
		ProbabilisticNode nodeC1JT = new ProbabilisticNode();
		ProbabilisticNode nodeC1ICI = new ProbabilisticNode();
		nodeC1JT.setName("C1");
		nodeC1ICI.setName("C1");
		nodeC1JT.setDescription(nodeC1JT.getName());
		nodeC1ICI.setDescription(nodeC1ICI.getName());
		for (int j = 0; j < numParentStates; j++) {
			nodeC1JT.appendState(""+j);
			nodeC1ICI.appendState(""+j);
		}
		nodeC1JT.getProbabilityFunction().addVariable(nodeC1JT);
		nodeC1ICI.getProbabilityFunction().addVariable(nodeC1ICI);
		netJT.addNode(nodeC1JT);
		netICI.addNode(nodeC1ICI);
		
		// connect 
		try {
			netJT.addEdge(new Edge(childJT, nodeC1JT));
			netICI.addEdge(new Edge(childICI, nodeC1ICI));
		} catch (InvalidParentException e) {
			throw new RuntimeException(e);
		}
		
		ProbabilisticNode nodeC2JT = new ProbabilisticNode();
		ProbabilisticNode nodeC2ICI = new ProbabilisticNode();
		nodeC2JT.setName("C2");
		nodeC2ICI.setName("C2");
		nodeC2JT.setDescription(nodeC2JT.getName());
		nodeC2ICI.setDescription(nodeC2ICI.getName());
		for (int j = 0; j < numParentStates; j++) {
			nodeC2JT.appendState(""+j);
			nodeC2ICI.appendState(""+j);
		}
		nodeC2JT.getProbabilityFunction().addVariable(nodeC2JT);
		nodeC2ICI.getProbabilityFunction().addVariable(nodeC2ICI);
		netJT.addNode(nodeC2JT);
		netICI.addNode(nodeC2ICI);
		
		// connect 
		try {
			netJT.addEdge(new Edge(nodeC1JT, nodeC2JT));
			netICI.addEdge(new Edge(nodeC1ICI, nodeC2ICI));
		} catch (InvalidParentException e) {
			throw new RuntimeException(e);
		}
		
		
		// fill CPT of all nodes with uniform distribution
		System.out.println("Filling CPT of JT with uniform dist");
		UniformTableFunction uniformFunction = new UniformTableFunction();
		NoisyMaxCPTConverter noisyMax = new NoisyMaxCPTConverter();
		for (Node node : netJT.getNodes()) {
			uniformFunction.applyFunction((ProbabilisticTable) ((ProbabilisticNode)node).getProbabilityFunction());
			// convert CPT of children to uniform noisy-max distribution
			if (node.getParentNodes().size() > 1) {
				System.out.println("Filling " + node + " with noisy max ");
				noisyMax.forceCPTToIndependenceCausalInfluence(((ProbabilisticNode)node).getProbabilityFunction());
			}
		}
		System.out.println("Filling CPT of ICI with uniform dist");
		for (Node node : netICI.getNodes()) {
			uniformFunction.applyFunction((ProbabilisticTable) ((ProbabilisticNode)node).getProbabilityFunction());
			// convert CPT of children to uniform noisy-max distribution
			if (node.getParentNodes().size() > 1) {
				System.out.println("Filling " + node + " with noisy max ");
				noisyMax.forceCPTToIndependenceCausalInfluence(((ProbabilisticNode)node).getProbabilityFunction());
			}
		}
		
		
		System.out.println("Compiling...");
		// prepare the algorithms
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm();
		jt.setNet(netJT);
		ICIFactorizationJunctionTreeAlgorithm ici = new ICIFactorizationJunctionTreeAlgorithm();
		ici.setNet(netICI);
		
		// check the time we need to compile JT
		long prevTimestamp = System.currentTimeMillis();
		jt.run();
		System.out.print((System.currentTimeMillis() - prevTimestamp) + "(comp JT) , ");
		// make sure the junction tree was created
		assertNotNull(netJT.getJunctionTree());
		assertFalse(netJT.getJunctionTree().getCliques().isEmpty());
		// get the size of largest clique
		int sizeLargestCliqueJT = 0;
		for (Clique clique : netJT.getJunctionTree().getCliques()) {
			if (clique.getProbabilityFunction().tableSize() > sizeLargestCliqueJT) {
				sizeLargestCliqueJT = clique.getProbabilityFunction().tableSize();
			}
		}
		
		// check the time we need to compile JT with ICI
		prevTimestamp = System.currentTimeMillis();
		ici.run();
		System.out.print((System.currentTimeMillis() - prevTimestamp) + "(comp ICI) , ");
		// make sure the junction tree was created
		assertNotNull(netICI.getJunctionTree());
		assertFalse(netICI.getJunctionTree().getCliques().isEmpty());
		// get the size of largest clique
		int sizeLargestCliqueICI = 0;
		for (Clique clique : netICI.getJunctionTree().getCliques()) {
			if (clique.getProbabilityFunction().tableSize() > sizeLargestCliqueICI) {
				sizeLargestCliqueICI = clique.getProbabilityFunction().tableSize();
			}
		}
		// make sure the ICI did the optimization
		assertTrue(sizeLargestCliqueICI <= sizeLargestCliqueJT);

		// make sure the marginals match
		System.out.println("Checking marginals...");
		assertTrue("Orig = " + netJT.getNodeCount() + ", ICI = " + netICI.getNodeCount(),
				netJT.getNodeCount() <= netICI.getNodeCount());
		for (Node nodeJT : netJT.getNodes()) {
			Node nodeICI = netICI.getNode(nodeJT.getName());
			assertNotNull("Node = " + nodeJT, nodeICI);
			assertEquals("Node = " + nodeJT, nodeJT.getStatesSize(), nodeICI.getStatesSize());
			for (int state = 0; state < nodeJT.getStatesSize(); state++) {
				assertEquals("Node = " + nodeJT + ", state = " + state,
						((TreeVariable) nodeJT).getMarginalAt(state), ((TreeVariable) nodeICI).getMarginalAt(state),
						0.05f);
			}
		}
		

		System.out.println("Inserting evidence...");
		// set evidence to random parent, and get propagation time of jt
		int parentIndex = random.nextInt(parentsJT.size());
		ProbabilisticNode findingNode = parentsJT.get(parentIndex);
		prevTimestamp = System.currentTimeMillis();
		int findingState = random.nextInt(findingNode.getStatesSize());
		findingNode.addFinding(findingState);
		jt.propagate();
		long timeJT = (System.currentTimeMillis() - prevTimestamp);
		System.out.print(timeJT + "(propJT) , ");
		
		// do the same for ICI
		findingNode = parentsICI.get(parentIndex);
		prevTimestamp = System.currentTimeMillis();
		findingNode.addFinding(findingState);
		ici.propagate();
		long timeICI = (System.currentTimeMillis() - prevTimestamp);
		System.out.print(timeICI + "(propICI) , ");
		
		assertTrue("Time JT = " + timeJT + ", time ICI = " + timeICI, timeJT >= timeICI);

		// make sure the marginals match
		System.out.println("Checking marginals...");
		assertTrue("Orig = " + netJT.getNodeCount() + ", ICI = " + netICI.getNodeCount(),
				netJT.getNodeCount() <= netICI.getNodeCount());
		for (Node nodeJT : netJT.getNodes()) {
			Node nodeICI = netICI.getNode(nodeJT.getName());
			assertNotNull("Node = " + nodeJT, nodeICI);
			assertEquals("Node = " + nodeJT, nodeJT.getStatesSize(), nodeICI.getStatesSize());
			for (int state = 0; state < nodeJT.getStatesSize(); state++) {
				assertEquals("Node = " + nodeJT + ", state = " + state,
						((TreeVariable) nodeJT).getMarginalAt(state), ((TreeVariable) nodeICI).getMarginalAt(state),
						0.005f);
			}
		}
		
		
		jt.reset();		// reset evidences for sanity check
		ici.reset();	// reset evidences for sanity check
		ici.defactorize(); // delete all temporary nodes, for sanity check
		
		System.out.println();
	
		
	}
	
	/**
	 * Tests and compares the junction tree build time and evidence propagation time
	 * of {@link JunctionTreeAlgorithm} and {@link ICIFactorizationJunctionTreeAlgorithm}
	 * for a 2-level network like the following:
	 * <pre>
	 * P1   P2   P3   ...  Pk
	 * |\___|___/|__/_..._/|
	 * V    V    V         V
	 * N1   N2   N3   ...  Nk--->C1--->C2
	 * </pre>
	 * ...That is , all nodes P1,...,Pk are not connected each other, but they are fully connected
	 * with nodes N1,...,N3. In other words, P1,...,Pk are parents of N1,...,Nk.
	 * <br/>
	 * P1,...,Pk starts with uniform distribution, and N1,...,Nk are nodes with noisy-max distribution.
	 * <br/>
	 * The junction tree compilation time and evidence propagation time will be calculated for
	 * different values of k
	 */
	public final void testPropagateLoopy() {
		int maxK = 8;	// the max number of K
		int numParentStates = 3;	// how many states P1,...,Pk will have
		int numChildStates = 2;		// how many states N1,...,Nk will have
		long seed = System.currentTimeMillis();
		Random random = new Random(seed);
		
		System.out.println("***************************************");
		System.out.println("Seed = " + seed);
		System.out.println("***************************************");
		
		// just create the net. Use 2 nets, so that one won't interfere the other
		ProbabilisticNetwork netJT = new ProbabilisticNetwork("JT");
		ProbabilisticNetwork netICI = new ProbabilisticNetwork("ICI");
		
		
		// the printing format will be:
		// <time to compile JT> , <time to compile ICI> , <mean time to propagate evidence JT> , <mean time to propagate evidence ICI>
		
		
		// create parents P1,...,Pk for this iteration
		System.out.println("Creating parents");
		List<ProbabilisticNode> parentsJT = new ArrayList<ProbabilisticNode>(maxK);	// list of P1,...,Pk
		List<ProbabilisticNode> parentsICI = new ArrayList<ProbabilisticNode>(maxK);	// list of P1,...,Pk
		for (int i = 0; i < maxK; i++) {
			ProbabilisticNode nodeJT = new ProbabilisticNode();
			ProbabilisticNode nodeICI = new ProbabilisticNode();
			nodeJT.setName("P" + i);
			nodeICI.setName("P" + i);
			nodeJT.setDescription(nodeJT.getName());
			nodeICI.setDescription(nodeICI.getName());
			for (int j = 0; j < numParentStates; j++) {
				nodeJT.appendState(""+j);
				nodeICI.appendState(""+j);
			}
			nodeJT.getProbabilityFunction().addVariable(nodeJT);
			nodeICI.getProbabilityFunction().addVariable(nodeICI);
			netJT.addNode(nodeJT);
			netICI.addNode(nodeICI);
			
			// connect to all existing children
			for (Node node : netJT.getNodes()) {
				if (!node.getParentNodes().isEmpty()) {
					try {
						netJT.addEdge(new Edge(nodeJT, node));
					} catch (InvalidParentException e) {
						throw new RuntimeException(e);
					}
				}
			}
			for (Node node : netICI.getNodes()) {
				if (!node.getParentNodes().isEmpty()) {
					try {
						netICI.addEdge(new Edge(nodeICI, node));
					} catch (InvalidParentException e) {
						throw new RuntimeException(e);
					}
				}
			}
			
			parentsJT.add(nodeJT);
			parentsICI.add(nodeICI);
		}
		
		// create children N1,...,Nk
		System.out.println("Creating children");
		List<ProbabilisticNode> childrenJT = new ArrayList<ProbabilisticNode>(maxK);	// list of N1,...,Nk
		List<ProbabilisticNode> childrenICI = new ArrayList<ProbabilisticNode>(maxK);	// list of N1,...,Nk
		for (int i = 0; i < maxK; i++) {
			ProbabilisticNode nodeJT = new ProbabilisticNode();
			ProbabilisticNode nodeICI = new ProbabilisticNode();
			nodeJT.setName("N" + i);
			nodeICI.setName("N" + i);
			nodeJT.setDescription(nodeJT.getName());
			nodeICI.setDescription(nodeICI.getName());
			for (int j = 0; j < numChildStates; j++) {
				nodeJT.appendState(""+j);
				nodeICI.appendState(""+j);
			}
			nodeJT.getProbabilityFunction().addVariable(nodeJT);
			nodeICI.getProbabilityFunction().addVariable(nodeICI);
			netJT.addNode(nodeJT);
			netICI.addNode(nodeICI);
			
			// connect to all parents
			for (ProbabilisticNode parent : parentsJT) {
				try {
					netJT.addEdge(new Edge(parent, nodeJT));
				} catch (InvalidParentException e) {
					throw new RuntimeException(e);
				}
			}
			for (ProbabilisticNode parent : parentsICI) {
				try {
					netICI.addEdge(new Edge(parent, nodeICI));
				} catch (InvalidParentException e) {
					throw new RuntimeException(e);
				}
			}
			
			childrenJT.add(nodeJT);
			childrenICI.add(nodeICI);
		}
		

		// create descendants C1 and C2
		System.out.println("Creating descendants C1 and C2");
		ProbabilisticNode nodeC1JT = new ProbabilisticNode();
		ProbabilisticNode nodeC1ICI = new ProbabilisticNode();
		nodeC1JT.setName("C1");
		nodeC1ICI.setName("C1");
		nodeC1JT.setDescription(nodeC1JT.getName());
		nodeC1ICI.setDescription(nodeC1ICI.getName());
		for (int j = 0; j < numParentStates; j++) {
			nodeC1JT.appendState(""+j);
			nodeC1ICI.appendState(""+j);
		}
		nodeC1JT.getProbabilityFunction().addVariable(nodeC1JT);
		nodeC1ICI.getProbabilityFunction().addVariable(nodeC1ICI);
		netJT.addNode(nodeC1JT);
		netICI.addNode(nodeC1ICI);
		
		// connect 
		try {
			for (ProbabilisticNode childJT : childrenJT) {
				netJT.addEdge(new Edge(childJT, nodeC1JT));
			}
			for (ProbabilisticNode childICI : childrenICI) {
				netICI.addEdge(new Edge(childICI, nodeC1ICI));
			}
		} catch (InvalidParentException e) {
			throw new RuntimeException(e);
		}
		
		ProbabilisticNode nodeC2JT = new ProbabilisticNode();
		ProbabilisticNode nodeC2ICI = new ProbabilisticNode();
		nodeC2JT.setName("C2");
		nodeC2ICI.setName("C2");
		nodeC2JT.setDescription(nodeC2JT.getName());
		nodeC2ICI.setDescription(nodeC2ICI.getName());
		for (int j = 0; j < numParentStates; j++) {
			nodeC2JT.appendState(""+j);
			nodeC2ICI.appendState(""+j);
		}
		nodeC2JT.getProbabilityFunction().addVariable(nodeC2JT);
		nodeC2ICI.getProbabilityFunction().addVariable(nodeC2ICI);
		netJT.addNode(nodeC2JT);
		netICI.addNode(nodeC2ICI);
		
		// connect 
		try {
			netJT.addEdge(new Edge(nodeC1JT, nodeC2JT));
			netICI.addEdge(new Edge(nodeC1ICI, nodeC2ICI));
		} catch (InvalidParentException e) {
			throw new RuntimeException(e);
		}
		
		// fill CPT of all nodes with uniform distribution
		System.out.println("Filling CPT of JT nodes with uniform distribution");
		UniformTableFunction uniformFunction = new UniformTableFunction();
		NoisyMaxCPTConverter noisyMax = new NoisyMaxCPTConverter();
		for (Node node : netJT.getNodes()) {
			uniformFunction.applyFunction((ProbabilisticTable) ((ProbabilisticNode)node).getProbabilityFunction());
			// convert CPT of children to uniform noisy-max distribution
			if (node.getParentNodes().size() > 1) {
				System.out.println("Filling CPT " + node + " with noisy max");
				noisyMax.forceCPTToIndependenceCausalInfluence(((ProbabilisticNode)node).getProbabilityFunction());
			}
		}
		System.out.println("Filling CPT of ICI nodes with uniform distribution");
		for (Node node : netICI.getNodes()) {
			uniformFunction.applyFunction((ProbabilisticTable) ((ProbabilisticNode)node).getProbabilityFunction());
			// convert CPT of children to uniform noisy-max distribution
			if (node.getParentNodes().size() > 1) {
				System.out.println("Filling CPT " + node + " with noisy max");
				noisyMax.forceCPTToIndependenceCausalInfluence(((ProbabilisticNode)node).getProbabilityFunction());
			}
		}
		
		
		// prepare the algorithms
		JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm();
		jt.setNet(netJT);
		ICIFactorizationJunctionTreeAlgorithm ici = new ICIFactorizationJunctionTreeAlgorithm();
		ici.setNet(netICI);
		
		System.out.println("Compiling...");
		
		// check the time we need to compile JT
		long prevTimestamp = System.currentTimeMillis();
		jt.run();
		System.out.print((System.currentTimeMillis() - prevTimestamp) + "(compJT) , ");
		// make sure the junction tree was created
		assertNotNull(netJT.getJunctionTree());
		assertFalse(netJT.getJunctionTree().getCliques().isEmpty());
		
		// check the time we need to compile JT with ICI
		prevTimestamp = System.currentTimeMillis();
		ici.run();
		System.out.print((System.currentTimeMillis() - prevTimestamp) + "(compICI) , ");
		// make sure the junction tree was created
		assertNotNull(netICI.getJunctionTree());
		assertFalse(netICI.getJunctionTree().getCliques().isEmpty());
		

		// make sure the marginals match
		System.out.println("Checking marginals...");
		assertTrue("Orig = " + netJT.getNodeCount() + ", ICI = " + netICI.getNodeCount(),
				netJT.getNodeCount() <= netICI.getNodeCount());
		for (Node nodeJT : netJT.getNodes()) {
			Node nodeICI = netICI.getNode(nodeJT.getName());
			assertNotNull("Node = " + nodeJT, nodeICI);
			assertEquals("Node = " + nodeJT, nodeJT.getStatesSize(), nodeICI.getStatesSize());
			for (int state = 0; state < nodeJT.getStatesSize(); state++) {
				assertEquals("Node = " + nodeJT + ", state = " + state,
						((TreeVariable) nodeJT).getMarginalAt(state), ((TreeVariable) nodeICI).getMarginalAt(state),
						0.005f);
			}
		}
		
		
		// set evidence to random parent, and get propagation time of jt
		System.out.println("Inserting evidence...");
		int parentIndex = random.nextInt(parentsJT.size());
		ProbabilisticNode findingNode = parentsJT.get(parentIndex);
		prevTimestamp = System.currentTimeMillis();
		int findingState = random.nextInt(findingNode.getStatesSize());
		findingNode.addFinding(findingState);
		jt.propagate();
		long timeJT = (System.currentTimeMillis() - prevTimestamp);
		System.out.print(timeJT + "(propJT) , ");
		
		// do the same for ICI
		findingNode = parentsICI.get(parentIndex);
		prevTimestamp = System.currentTimeMillis();
		findingNode.addFinding(findingState);
		ici.propagate();
		long timeICI = (System.currentTimeMillis() - prevTimestamp);
		System.out.print(timeICI + "(propICI) , ");
		

		assertTrue("Time JT = " + timeJT + ", time ICI = " + timeICI, timeJT >= timeICI);

		// make sure the marginals match
		System.out.println("Checking marginals...");
		assertTrue("Orig = " + netJT.getNodeCount() + ", ICI = " + netICI.getNodeCount(),
				netJT.getNodeCount() <= netICI.getNodeCount());
		for (Node nodeJT : netJT.getNodes()) {
			Node nodeICI = netICI.getNode(nodeJT.getName());
			assertNotNull("Node = " + nodeJT, nodeICI);
			assertEquals("Node = " + nodeJT, nodeJT.getStatesSize(), nodeICI.getStatesSize());
			for (int state = 0; state < nodeJT.getStatesSize(); state++) {
				assertEquals("Node = " + nodeJT + ", state = " + state,
						((TreeVariable) nodeJT).getMarginalAt(state), ((TreeVariable) nodeICI).getMarginalAt(state),
						0.005f);
			}
		}
		
		
		jt.reset();		// reset evidences 
		ici.reset();	// reset evidences
		ici.defactorize(); // delete all temporary nodes
		
		System.out.println();
	
		
	}

}
