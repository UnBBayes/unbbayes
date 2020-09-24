package unbbayes.io.structure;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.io.BaseIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Default test for {@link unbbayes.io.structure.JSONStructureIO}
 * @author cardialfly
 */
public class JSONStructureIOTest {

	/**
	 * Runs {@link #testInFileExtensionIODelegator(File)}
	 * for different files.
	 * @throws URISyntaxException 
	 * @throws IOException 
	 */
	@Test
	public void test() throws URISyntaxException, IOException {
		
		this.testInFileExtensionIODelegator(new File(getClass().getResource("/testCases/DEF_flat.net").toURI()));
		this.testInFileExtensionIODelegator(new File(getClass().getResource("/testCases/asia.net").toURI()));
		this.testInFileExtensionIODelegator(new File(getClass().getResource("/testCases/testmodel_defg.net").toURI()));
		this.testInFileExtensionIODelegator(new File(getClass().getResource("/toyNetwork.net").toURI()));
		this.testInFileExtensionIODelegator(new File(getClass().getResource("/UniformTables.net").toURI()));
		this.testInFileExtensionIODelegator(new File(getClass().getResource("/UnchangedAtGUI.net").toURI()));
		
	}
	
	/**
	 * Test method for {@link unbbayes.io.structure.JSONStructureIO#save(java.io.File, unbbayes.prs.Graph)}
	 * in the context of {@link FileExtensionIODelegator}.
	 * @throws IOException 
	 * @throws URISyntaxException 
	 */
	public void testInFileExtensionIODelegator (File netFile) throws IOException {
		
		assertTrue(netFile.getPath(), netFile.exists());
		
		// temporary file to store json file
		File jsonFile = File.createTempFile("cliques", ".json");
		jsonFile.deleteOnExit();
		
		// an IO class that loads .net file and saves .net or .json files
		FileExtensionIODelegator io = FileExtensionIODelegator.newInstance();
		io.getDelegators().add(new NetIO());
		JSONStructureIO jsonIO = new JSONStructureIO();
		io.getDelegators().add(jsonIO);
		
		// only NetIO can load net files
		List<BaseIO> compatibleIOs = io.getCompatibleIOs(netFile, true);
		assertNotNull(netFile.getPath(), compatibleIOs);
		assertEquals(netFile.getPath(), 1, compatibleIOs.size());
		assertTrue(netFile.getPath(), compatibleIOs.get(0) instanceof NetIO);
		
		// only NetIO can save net files
		compatibleIOs = io.getCompatibleIOs(netFile, false);
		assertNotNull(netFile.getPath(), compatibleIOs);
		assertEquals(netFile.getPath(), 1, compatibleIOs.size());
		assertTrue(netFile.getPath(), compatibleIOs.get(0) instanceof NetIO);
		
		// only the json i/o can load json files
		compatibleIOs = io.getCompatibleIOs(jsonFile, true);
		assertNotNull(netFile.getPath(), compatibleIOs);
		assertEquals(netFile.getPath(), 1, compatibleIOs.size());
		assertTrue(netFile.getPath(), compatibleIOs.get(0) instanceof JSONStructureIO);
		
		// only JSONStructureIO can save json files
		compatibleIOs = io.getCompatibleIOs(jsonFile, false);
		assertNotNull(netFile.getPath(), compatibleIOs);
		assertEquals(netFile.getPath(), 1, compatibleIOs.size());
		assertEquals(netFile.getPath(), jsonIO, compatibleIOs.get(0));
		
		
		// load network
		ProbabilisticNetwork net = (ProbabilisticNetwork) io.load(netFile);
		assertNotNull(netFile.getPath(), net);
		
		// compile network so that junction tree is ready
		JunctionTreeAlgorithm alg = new JunctionTreeAlgorithm(net);
		alg.run();
		IJunctionTree tree = alg.getJunctionTree();
		assertNotNull(netFile.getPath(), tree);
		assertNotNull(netFile.getPath(), tree.getCliques());
		assertTrue(netFile.getPath(), tree.getCliques().size() > 0);
		
		// the junction tree from alg and net should be the same, or else the json io won't save the correct cliques
		assertEquals(netFile.getPath(), tree, net.getJunctionTree());
		
		// save cliques as json
		io.save(jsonFile, net);
		assertTrue(jsonFile.getAbsolutePath() , jsonFile.exists());
		
		// load json file to check content
		JSONObject jsonRoot = new JSONObject(new String(Files.readAllBytes(jsonFile.toPath())));
		assertNotNull(jsonFile.getPath(), jsonRoot);
		System.out.println(jsonRoot.toString());
		assertFalse(jsonRoot.toString(), jsonRoot.toString().trim().isEmpty());
		
		// must contain an array of all nodes and their states
		JSONArray jsonAllNodes = jsonRoot.getJSONArray(jsonIO.getNodesTag());
		assertNotNull(jsonFile.getPath(), jsonAllNodes);
		assertEquals(jsonFile.getPath(), net.getNodeCount(), jsonAllNodes.length());
		JSONArray jsonNodeStates = jsonRoot.getJSONArray(jsonIO.getStatesTag());
		assertNotNull(jsonFile.getPath(), jsonNodeStates);
		assertEquals(jsonFile.getPath(), net.getNodeCount(), jsonNodeStates.length());
		
		// check that all nodes/states are there, in same ordering
		for (int i = 0; i < jsonAllNodes.length(); i++) {
			Node node = net.getNodeAt(i);
			// check that node name matches
			assertEquals(jsonFile.getPath() + ", node = " + node, node.getName(), jsonAllNodes.getString(i));
			// check that number of states match
			assertEquals(jsonFile.getPath() + ", node = " + node, node.getStatesSize(), jsonNodeStates.getInt(i));
		}
		
		// check arcs are there
		assertTrue(jsonRoot.has(jsonIO.getArcsTag()));
		JSONArray jsonArcs = jsonRoot.getJSONArray(jsonIO.getArcsTag());
		assertNotNull(jsonArcs);
		assertEquals(jsonFile.getPath(), net.getEdges().size(), jsonArcs.length());
		List<Edge> edges = net.getEdges();
		for (int i = 0; i < edges.size(); i++) {
			Edge arc = edges.get(i);
			String[] nodeNamesInJSON = jsonArcs.get(i).toString().split(jsonIO.getArcNodeSeparator());
			assertEquals(jsonFile.getPath() + ", " + arc, arc.getOriginNode().getName(), nodeNamesInJSON[0]);
			assertEquals(jsonFile.getPath() + ", " + arc, arc.getDestinationNode().getName(), nodeNamesInJSON[1]);
		}
		
		// extract the array of cliques/separators
		JSONArray jsonCliquesArray = jsonRoot.getJSONArray(jsonIO.getCliquesTag());
		assertNotNull(jsonFile.getPath(), jsonCliquesArray);
		
		// must be an array with size equal to number of cliques and separators
		assertEquals(tree.getCliques().size() + tree.getSeparators().size(), jsonCliquesArray.length());
		
		// at least 1 element must be a clique
		boolean foundClique = false;
		for (int i = 0; i < jsonCliquesArray.length(); i++) {
			
			// extract the clique/separator
			JSONObject cliqueOrSep = jsonCliquesArray.getJSONObject(i);
			assertNotNull(jsonFile.getPath(), cliqueOrSep);
			
			// must contain name
			assertTrue(cliqueOrSep.toString(), cliqueOrSep.has(jsonIO.getNameTag()));
			
			// must contain type
			assertTrue(cliqueOrSep.toString(), cliqueOrSep.has(jsonIO.getTypeTag()));
			
			// type must be either clique or separator
			Object type = cliqueOrSep.get(jsonIO.getTypeTag());
			assertNotNull(type);
			assertTrue(cliqueOrSep.toString(), type.toString().equals(jsonIO.getCliqueTag()) 
					|| type.toString().equals(jsonIO.getSeparatorTag()));
			
			// must contain nodes
			assertTrue(cliqueOrSep.toString(), cliqueOrSep.has(jsonIO.getNodesTag()));
			
			// number of nodes must be above zero (but separators may be empty if net is disconnected)
			if (!type.toString().equals(jsonIO.getSeparatorTag())) {
				assertTrue(cliqueOrSep.toString(), cliqueOrSep.getJSONArray(jsonIO.getNodesTag()).length() > 0);
				foundClique = true;
			}
		}
		
		assertTrue(jsonFile.getPath() + " : " + jsonCliquesArray , foundClique);
		
		// load json file with io;
		ProbabilisticNetwork jsonNet = (ProbabilisticNetwork) io.load(jsonFile);
		assertNotNull(jsonNet);
		// assert that network structure is the same of the original net
		assertEquals(net.getNodeCount(), jsonNet.getNodeCount());
		assertEquals(net.getEdges().size(), jsonNet.getEdges().size());
		for (Node node : net.getNodes()) {
			assertNotNull(node.toString(), jsonNet.getNode(node.getName()));
		}
		for (Edge edge : net.getEdges()) {
			Node origin = jsonNet.getNode(edge.getOriginNode().getName());
			assertNotNull(edge.toString(), origin);
			Node destination = jsonNet.getNode(edge.getDestinationNode().getName());
			assertNotNull(edge.toString(), destination);
			assertNotNull(edge.toString(), jsonNet.getEdge(origin, destination));
		}
		
		// re-save uncompiled nework
		io.save(jsonFile, jsonNet);
		
		// re-load json file (supposedly with no cliques) to check content
		jsonRoot = new JSONObject(new String(Files.readAllBytes(jsonFile.toPath())));
		assertNotNull(jsonFile.getPath(), jsonRoot);
		System.out.println(jsonRoot.toString());
		assertFalse(jsonRoot.toString(), jsonRoot.toString().trim().isEmpty());
		
		// must contain an array of all nodes and their states
		jsonAllNodes = jsonRoot.getJSONArray(jsonIO.getNodesTag());
		assertNotNull(jsonFile.getPath(), jsonAllNodes);
		assertEquals(jsonFile.getPath(), net.getNodeCount(), jsonAllNodes.length());
		jsonNodeStates = jsonRoot.getJSONArray(jsonIO.getStatesTag());
		assertNotNull(jsonFile.getPath(), jsonNodeStates);
		assertEquals(jsonFile.getPath(), net.getNodeCount(), jsonNodeStates.length());
		
		// check that all nodes/states are there, in same ordering
		for (int i = 0; i < jsonAllNodes.length(); i++) {
			Node node = net.getNodeAt(i);
			// check that node name matches
			assertEquals(jsonFile.getPath() + ", node = " + node, node.getName(), jsonAllNodes.getString(i));
			// check that number of states match
			assertEquals(jsonFile.getPath() + ", node = " + node, node.getStatesSize(), jsonNodeStates.getInt(i));
		}
		
		// check arcs are there
		assertTrue(jsonRoot.has(jsonIO.getArcsTag()));
		jsonArcs = jsonRoot.getJSONArray(jsonIO.getArcsTag());
		assertNotNull(jsonArcs);
		assertEquals(jsonFile.getPath(), net.getEdges().size(), jsonArcs.length());
		edges = net.getEdges();
		for (int i = 0; i < edges.size(); i++) {
			Edge arc = edges.get(i);
			String[] nodeNamesInJSON = jsonArcs.get(i).toString().split(jsonIO.getArcNodeSeparator());
			assertEquals(jsonFile.getPath() + ", " + arc, arc.getOriginNode().getName(), nodeNamesInJSON[0]);
			assertEquals(jsonFile.getPath() + ", " + arc, arc.getDestinationNode().getName(), nodeNamesInJSON[1]);
		}
		
		// array of cliques/separators should not be there
		jsonCliquesArray = jsonRoot.getJSONArray(jsonIO.getCliquesTag());
		assertTrue(jsonFile.getPath(), jsonCliquesArray == null || jsonCliquesArray.isEmpty());
		
		
		
		// delete temporary json file
		assertTrue(jsonFile.getAbsolutePath() , jsonFile.delete());
		assertFalse(jsonFile.getAbsolutePath() , jsonFile.exists());
	}

}
