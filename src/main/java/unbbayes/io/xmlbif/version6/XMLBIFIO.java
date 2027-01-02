package unbbayes.io.xmlbif.version6;

//by young 
import java.util.LinkedHashSet;
import java.awt.Color;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.xml.bind.JAXBContext;
import javax.xml.bind.JAXBException;
import javax.xml.bind.Marshaller;
import javax.xml.bind.Unmarshaller;
import javax.xml.transform.sax.SAXSource;

import org.apache.ws.jaxme.impl.JMControllerImpl;


import unbbayes.io.LearnedFromFileIO;
import unbbayes.io.NumericNodesXml;
import unbbayes.io.xmlbif.PictureConverter;
import unbbayes.io.xmlbif.SecureXMLSource;
import unbbayes.io.exception.LoadException;
import unbbayes.io.xmlbif.version5.VariableType;
import unbbayes.io.xmlbif.version6.xmlclasses.ObjectFactory;
import unbbayes.io.xmlbif.version6.xmlclasses.XMLBIF;
import unbbayes.io.xmlbif.version6.xmlclasses.XMLBIFType;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.bn.ExplanationPhrase;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.hybridbn.CNNormalDistribution;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.ArrayMap;
import unbbayes.util.Debug;

public class XMLBIFIO {
	
	/* 
	 * Recuperates a net from a XML file
	 * input: file where the net resides
	 * pn: net where the load should be done (note:the net should be already created)
	 * */ 
	
	public static void loadXML(File input, SingleEntityNetwork pn) throws LoadException, IOException, JAXBException{
		
		// no DOCTYPE, no external entities (issue #752)
		SAXSource isource = SecureXMLSource.newSAXSource(new FileInputStream(input));
		
		JAXBContext context = JAXBContext.newInstance("unbbayes.io.xmlbif.version6.xmlclasses");    	
		Unmarshaller unmarshaller = context.createUnmarshaller();
		
		unmarshaller.setValidating(true);
		// pictures (base64) with Java's own decoder: JaxMe's needs a class that Java 9 removed (issue #3119)
		unmarshaller.setProperty(JMControllerImpl.JAXME_DATATYPE_CONVERTER, new PictureConverter());
		

			XMLBIF XMLBIF = (XMLBIF) unmarshaller.unmarshal(isource); 
			XMLBIFType.HeaderType header = XMLBIF.getHeader(); 
			pn.setName(header.getName()); 
			
			// --------------- Static Property -------------------------------------------------
			
			XMLBIFType.StaticPropertyType staticProperty = XMLBIF.getStaticProperty();  
			
			pn.setRadius(staticProperty.getNodeSize() / 2); 		    
			// TODO -----> setNODEFONTNAME();
			// TODO -----> setNODEFONTSIZE();
			//by young 
			//UtilityNode.setColor(staticProperty.getColorUtilityNode());
			//DecisionNode.setColor(staticProperty.getColorDecisionNode());
			//ProbabilisticNode.setDescriptionColor(staticProperty.getColorDiscreteProbabilisticNode());
			//ProbabilisticNode.setExplanationColor(staticProperty.getColorExplanationNode());
			//ContinuousNode.setColor(staticProperty.getColorContinuousProbilisticNode());
			//by young end
			// ------------------- Hierarchy -------------------------------------------------------
			
			XMLBIFType.HierarchyType hierarchy = XMLBIF.getHierarchy(); 
			
			if((hierarchy.getRoot()).size() > 0){ 
				try {
					// the hierarchy is a NodeHierarchy, not a Swing tree, since #66
					NodeHierarchy nodeHierarchy = new NodeHierarchy();
					nodeHierarchy.setRoot(loadHierarchicTree( hierarchy ));
					pn.setNodeHierarchy(nodeHierarchy);
				} catch (Exception e) {
					Debug.println(XMLBIFIO.class, "Failed to set hierarchic tree. Ignoring...", e);
				}
			}
			
			// ------------------- Variables -------------------------------------------------------
			
			XMLBIFType.NetworkType network = XMLBIF.getNetwork();
			
			XMLBIFType.NetworkType.VariablesType variables = network.getVariables(); 
			
			List variableList = variables.getVariable(); 
			
			for(int i = 0; i < variableList.size(); i++){
				pn.addNode(makeNode((XMLBIFType.NetworkType.VariablesType.VariableType)variableList.get(i)));
			}
			
			// ------------------- Structure (Edges) -------------------------------------------------------
			
			XMLBIFType.NetworkType.StructureType structure = (XMLBIFType.NetworkType.StructureType)network.getStructure();
			
			List edgeList = structure.getEdge();
			
			for(int i = 0; i < edgeList.size(); i++){
				XMLBIFType.NetworkType.StructureType.EdgeType edge = (XMLBIFType.NetworkType.StructureType.EdgeType)edgeList.get(i); 
				try {
					pn.addEdge(new Edge(pn.getNode(edge.getParent()), pn.getNode(edge.getChild())));
				} catch (InvalidParentException e) {
					throw new LoadException(e.getMessage());
				} 
			}
			
			// ------------------- Distribution -------------------------------------------------------
			
			XMLBIFType.NetworkType.ConditionalDistributionSetType conditionalDistributionSet = (XMLBIFType.NetworkType.ConditionalDistributionSetType)network.getConditionalDistributionSet();
			
			List distributionList = conditionalDistributionSet.getConditionalDistribution();
			
			for(int i = 0; i < distributionList.size(); i++){
				XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType distribution = (XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType)distributionList.get(i);
				
				Node childNode = pn.getNode(distribution.getOwner().getName());
				
				XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.ParentsType parents = distribution.getParents();

				// getParents() was filled in <edge> order above; make it follow <parents>,
				// which is the order of the CPT variables (#21). Done for every node type,
				// as the XMLBIF 0.5 loader does.
				if (parents != null) {
					reorderParents(childNode, parents.getParent(), pn);
				}

				XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.CPTType cpt = distribution.getCPT();
				XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.NormalType normal = distribution.getNormal();
				
				if (cpt != null) {
					
					List dpiList = cpt.getDependentParentIndex();
					
					PotentialTable table = (PotentialTable)((IRandomVariable)childNode).getProbabilityFunction();
					
					if (parents != null) {
						List parentList = parents.getParent();
						
						for (int j = 0; j < parentList.size(); j++) {
							XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.ParentsType.ParentType parent = (XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.ParentsType.ParentType)parentList.get(j);
							// Force the change in the parent list order on the CPT to make sure the values in the distribution will be correct.
							table.setVariableAt(parent.getIndex() + 1, pn.getNode(parent.getName()));
						}
					}
					
					for (int dpiIndex = 0; dpiIndex < dpiList.size(); dpiIndex++) {
						
						XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.CPTType.DependentParentIndexType dpi = (XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.CPTType.DependentParentIndexType)dpiList.get(dpiIndex);			
						table.setValue(dpi.getIndex(), (float)dpi.getValue());
						
					}
					
				} else if (normal != null) {
					CNNormalDistribution normalDistribution = ((ContinuousNode)childNode).getCnNormalDistribution();
					
					// Make sure all the structure is created and that the parents are in the right order.
					normalDistribution.refreshParents();
					
					List functionList = normal.getFunction();
					
					for (int functionIndex = 0; functionIndex < functionList.size(); functionIndex++) {
						XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.NormalType.FunctionType function = (XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.NormalType.FunctionType)functionList.get(functionIndex);
						
						normalDistribution.setMean(function.getMean(), function.getIndex());
						normalDistribution.setVariance(function.getVariance(), function.getIndex());
						
						XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.NormalType.FunctionType.ConstantsType constants = function.getConstants();
						
						if (constants != null) {
							List constantList = constants.getConstant();
							
							for (int constantIndex = 0; constantIndex < constantList.size(); constantIndex++) {
								XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.NormalType.FunctionType.ConstantsType.ConstantType constant = (XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.NormalType.FunctionType.ConstantsType.ConstantType)constantList.get(constantIndex);
								normalDistribution.setConstantAt(constant.getIndex(), constant.getValue(), function.getIndex());
							}
						}
					}
				}
			}
	}

	/**
	 * Reorders {@code childNode.getParents()} in place to follow the {@code <parents>} element
	 * of its {@code <conditionalDistribution>}, so that {@code getParents().get(i)} is the parent
	 * with {@code <parent index="i">}. That is also the order of the CPT variables after
	 * loading ({@code table.getVariableAt(i + 1)}), so the parent list and the CPT agree.
	 * <p>
	 * Without this, the parent list keeps the order of the {@code <edge>} elements, which can
	 * differ from {@code <parents>}: for example, an XMLBIF 0.5 file whose edges are listed in
	 * another order, saved again as 0.6 (UnBBayes/unbbayes#21).
	 * <p>
	 * The list is changed only if {@code <parents>} names exactly the node's current parents,
	 * each once, with indexes {@code 0..n-1}. Otherwise (a malformed or inconsistent file) the
	 * edge order is kept and a debug message is logged; the load is not aborted, so files that
	 * loaded before this change still load.
	 *
	 * @param childNode the node that owns the distribution; its parents must already be set
	 * from the {@code <edge>} elements
	 * @param parentList the {@code <parent>} elements of the distribution, in any order
	 * @param pn the network, used to look up parents by name
	 * @return {@code true} if the parent list now follows {@code parentList}, {@code false} if
	 * {@code parentList} did not match the current parents and the list was left unchanged
	 */
	static boolean reorderParents(Node childNode,
			List<XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.ParentsType.ParentType> parentList,
			SingleEntityNetwork pn) {
		List<Node> currentParents = childNode.getParents();
		if (currentParents == null || parentList.size() != currentParents.size()) {
			return logParentMismatch(childNode, parentList);
		}
		// Place each parent at its declared index; reject out-of-range or repeated indexes.
		Node[] ordered = new Node[parentList.size()];
		for (XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.ParentsType.ParentType parent : parentList) {
			int index = parent.getIndex();
			if (index < 0 || index >= ordered.length || ordered[index] != null) {
				return logParentMismatch(childNode, parentList);
			}
			ordered[index] = pn.getNode(parent.getName());
		}
		// Every declared parent must be a current parent, and none may repeat. Sizes are equal,
		// so this also means every current parent is declared.
		Set<Node> seen = new LinkedHashSet<Node>();
		for (Node parent : ordered) {
			if (parent == null || !currentParents.contains(parent) || !seen.add(parent)) {
				return logParentMismatch(childNode, parentList);
			}
		}
		// Change the list in place (not setParents) to keep its concrete type, such as SetList.
		for (int i = 0; i < ordered.length; i++) {
			currentParents.set(i, ordered[i]);
		}
		return true;
	}

	/**
	 * Logs that a {@code <parents>} element does not match the parents built from the
	 * {@code <edge>} elements. Helper of {@link #reorderParents(Node, List, SingleEntityNetwork)}.
	 *
	 * @param childNode the node that owns the distribution
	 * @param parentList the {@code <parent>} elements that did not match
	 * @return always {@code false}, so callers can {@code return logParentMismatch(...)}
	 */
	private static boolean logParentMismatch(Node childNode,
			List<XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.ParentsType.ParentType> parentList) {
		StringBuilder declared = new StringBuilder();
		for (XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.ParentsType.ParentType parent : parentList) {
			declared.append(' ').append(parent.getIndex()).append('=').append(parent.getName());
		}
		Debug.println(XMLBIFIO.class, "<parents> of node " + childNode.getName() + " (" + declared.toString().trim()
				+ ") does not match its <edge> parents " + childNode.getParents() + "; keeping the <edge> order.");
		return false;
	}

	/* Saves the net in XML file
	 * net: net to be saved
	 */
	public static void saveXML(FileWriter arqoutput, SingleEntityNetwork net) throws JAXBException {
		
		PrintWriter arq = new PrintWriter(arqoutput);
		
		ObjectFactory of = new ObjectFactory();
		
		XMLBIF xmlBif = of.createXMLBIF(); 
		
		xmlBif.setVersion(.6);
		
		/*---------------- HEADER ---------------------*/
		
		XMLBIFType.HeaderType header = of.createXMLBIFTypeHeaderType(); 
		
		header.setName(net.getName());
		// TODO Create possibility of versions in UnBBayes
		header.setVersion(1); 
		header.setCreator("UnBBayes");
		
		xmlBif.setHeader(header);
		
		/*---------------- STATICPROPERTY ---------------------*/
		
		XMLBIFType.StaticPropertyType staticProperty = of.createXMLBIFTypeStaticPropertyType(); 
		
		staticProperty.setNodeSize((int) net.getRadius() * 2);
		// TODO -----> setNODEFONTNAME();
		// TODO -----> setNODEFONTSIZE();
		
		//by young
		//staticProperty.setColorUtilityNode(UtilityNode.getColor().getRGB());
		//staticProperty.setColorDecisionNode(DecisionNode.getColor().getRGB());
		//staticProperty.setColorDiscreteProbabilisticNode(ProbabilisticNode.getDescriptionColor().getRGB()); 
		//staticProperty.setColorExplanationNode(ProbabilisticNode.getExplanationColor().getRGB());
		//staticProperty.setColorContinuousProbilisticNode(ContinuousNode.getColor().getRGB());
		//by young end
		
		xmlBif.setStaticProperty(staticProperty);
		
		/*------------------HIERARCHY---------------------------------------*/
		NodeHierarchy nodeHierarchy = net.getNodeHierarchy();
		
		XMLBIFType.HierarchyType hierarchy = of.createXMLBIFTypeHierarchyType();  	
		
		processTreeNode(nodeHierarchy.getRoot(), hierarchy); 
		
		xmlBif.setHierarchy(hierarchy);
		
		/*------------------NETWORK---------------------------------------*/
		
		XMLBIFType.NetworkType network = of.createXMLBIFTypeNetworkType(); 
		
		writeXMLBIFNetwork(network, net); 
		
		xmlBif.setNetwork(network); 
		
		
		JAXBContext context = JAXBContext.newInstance("unbbayes.io.xmlbif.version6.xmlclasses");    	
		Marshaller marshaller = context.createMarshaller();
		marshaller.setProperty(Marshaller.JAXB_ENCODING, "US-ASCII");
		java.io.StringWriter buffer = new java.io.StringWriter();
		marshaller.marshal(xmlBif , buffer);
		arq.print(NumericNodesXml.withComment(LearnedFromFileIO.withComment(escapeAttributeWhitespace(buffer.toString()), net), net));
		arq.flush();
	}    

	/**
	 * Writes tab, line feed and carriage return inside attribute values as character references,
	 * because an XML parser would otherwise normalise them to spaces (see #777).
	 */
	static String escapeAttributeWhitespace(String xml) {
		StringBuilder out = new StringBuilder(xml.length());
		boolean inTag = false;
		char quote = 0;
		for (int i = 0; i < xml.length(); i++) {
			char c = xml.charAt(i);
			if (quote != 0) {
				if (c == quote) { quote = 0; }
				if (c == '\t') { out.append("&#9;"); continue; }
				if (c == '\n') { out.append("&#10;"); continue; }
				if (c == '\r') { out.append("&#13;"); continue; }
			} else if (inTag) {
				if (c == '"' || c == '\'') { quote = c; } else if (c == '>') { inTag = false; }
			} else if (c == '<') {
				inTag = true;
			}
			out.append(c);
		}
		return out.toString();
	}
	
	
	private static void writeXMLBIFNetwork(XMLBIFType.NetworkType XMLBIFNetwork, SingleEntityNetwork net) throws JAXBException{
		
		ObjectFactory of = new ObjectFactory();
		
		// ------------------- Variables -------------------------------------------------------
		
		XMLBIFType.NetworkType.VariablesType networkVariables = of.createXMLBIFTypeNetworkTypeVariablesType();    	 
		
		List<Node> nodes = net.getOwnNodes(); // without the nodes that likelihood evidence added (#3972)
		for (Node node : nodes) {
			
			XMLBIFType.NetworkType.VariablesType.VariableType variable = of.createXMLBIFTypeNetworkTypeVariablesTypeVariableType();
			
			variable.setName(node.getName());
			if (node.getType() == Node.CONTINUOUS_NODE_TYPE) {
				variable.setType(VariableType.CONTINUOUSPROBABILISTIC.toString()); 
			} else if (node.getType() == Node.UTILITY_NODE_TYPE) {
				variable.setType(VariableType.UTILITY.toString());
			} else if (node.getType() == Node.DECISION_NODE_TYPE) {
				variable.setType(VariableType.DECISION.toString());
			} else {
				variable.setType(VariableType.DISCRETEPROBABILISTIC.toString());
			}
			variable.setXPos((int) node.getPosition().getX());
			variable.setYPos((int) node.getPosition().getY());
			variable.setWidth(node.getWidth());
			variable.setHeight(node.getHeight());
			variable.setRgbColor((int) node.getColor().getRGB());
			
			variable.setDescription(node.getDescription());
			// TODO set variable mmedia (UnBBayes does not support yet)
			
			for (int j = 0; j < node.getStatesSize(); j++) {
				XMLBIFType.NetworkType.VariablesType.VariableType.StateType state = of.createXMLBIFTypeNetworkTypeVariablesTypeVariableTypeStateType();
				state.setName(node.getStateAt(j));
				// TODO set state description and mmedia (UnBBayes does not support yet) 
				variable.getState().add(state);					
			}
			
			
			// Metaphore
			
			if (node.getInformationType() == Node.EXPLANATION_TYPE){
				XMLBIFType.NetworkType.VariablesType.VariableType.MetaphoreType metaphore = of.createXMLBIFTypeNetworkTypeVariablesTypeVariableTypeMetaphoreType(); 
				
				//Description
				String explanationDescription = node.getExplanationDescription();
				metaphore.setDescription(explanationDescription);
				
				// Explanation 
				ArrayMap<String,ExplanationPhrase> arrayMap = node.getPhrasesMap();
				int size = arrayMap.size();
				ArrayList keys = arrayMap.getKeys();
				for (int k = 0; k < size; k++)
				{
					Object key = keys.get(k);
					ExplanationPhrase explanationPhrase = arrayMap.get(key);
					
					XMLBIFType.NetworkType.VariablesType.VariableType.MetaphoreType.ExplanationType explanation = of.createXMLBIFTypeNetworkTypeVariablesTypeVariableTypeMetaphoreTypeExplanationType();
					explanation.setEvidence(explanationPhrase.getNode());
					explanation.setComments(explanationPhrase.getPhrase());
										
					switch(explanationPhrase.getEvidenceType()){
					case ExplanationPhrase.COMPLEMENTARY_EVIDENCE_TYPE:
						explanation.setEvidenceType(EvidenceType.COMPLEMENTARY.toString());
						break;
					case ExplanationPhrase.EXCLUSIVE_EVIDENCE_TYPE:
						explanation.setEvidenceType(EvidenceType.EXCLUSIVE.toString());
						break; 
					case ExplanationPhrase.NECESSARY_EVIDENCE_TYPE:
						explanation.setEvidenceType(EvidenceType.NECESSARY.toString());
						break; 
					case ExplanationPhrase.TRIGGER_EVIDENCE_TYPE:
						explanation.setEvidenceType(EvidenceType.TRIGGER.toString());
						break;
					case ExplanationPhrase.NA_EVIDENCE_TYPE:
						explanation.setEvidenceType(EvidenceType.NA.toString());
						break;         
					}  
					
					metaphore.getExplanation().add(explanation);
				}  
				
				variable.setMetaphore(metaphore); 
			}  
			
			networkVariables.getVariable().add(variable); 
		}
		
		XMLBIFNetwork.setVariables(networkVariables); 
		
		// ------------------- Structure (Edges) -------------------------------------------------------
		
		XMLBIFType.NetworkType.StructureType networkStructure = of.createXMLBIFTypeNetworkTypeStructureType();    	 
		
		for (Edge edge : net.getEdges()) {
			
			if (net.isEvidenceNode(edge.getDestinationNode())) {
				continue;
			}
			
			XMLBIFType.NetworkType.StructureType.EdgeType structureEdge = of.createXMLBIFTypeNetworkTypeStructureTypeEdgeType(); 
			
			structureEdge.setParent(edge.getOriginNode().getName());
			structureEdge.setChild(edge.getDestinationNode().getName());
			
			networkStructure.getEdge().add(structureEdge); 
		}
		
		XMLBIFNetwork.setStructure(networkStructure); 
		
		
		// ------------------- Distribution -------------------------------------------------------
		
		XMLBIFType.NetworkType.ConditionalDistributionSetType conditionalDistributionSet = of.createXMLBIFTypeNetworkTypeConditionalDistributionSetType();
		
		for (Node node : nodes) {
			
			// Decision node does not have a distribution!
			if (node instanceof DecisionNode) {
				continue;
			}
			
			XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType conditionalDistribution = of.createXMLBIFTypeNetworkTypeConditionalDistributionSetTypeConditionalDistributionType();
			
			// Add owner 
			XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.OwnerType owner = of.createXMLBIFTypeNetworkTypeConditionalDistributionSetTypeConditionalDistributionTypeOwnerType(); 
			owner.setName(node.getName());
			conditionalDistribution.setOwner(owner);
			
			// Add parents (for all kinds of nodes)
			XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.ParentsType parents = of.createXMLBIFTypeNetworkTypeConditionalDistributionSetTypeConditionalDistributionTypeParentsType();
			for (int i = 0; i < node.getParents().size(); i++) {
				XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.ParentsType.ParentType parent = of.createXMLBIFTypeNetworkTypeConditionalDistributionSetTypeConditionalDistributionTypeParentsTypeParentType();
				parent.setIndex(i);
				parent.setName(node.getParents().get(i).getName());
				parents.getParent().add(parent);
			}
			// Just add parents tag if there is a parent to be added.
			if (!parents.getParent().isEmpty()) {
				conditionalDistribution.setParents(parents);
			}
			
			// CPT
			if (node instanceof IRandomVariable) { 
				
				XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.CPTType cpt = of.createXMLBIFTypeNetworkTypeConditionalDistributionSetTypeConditionalDistributionTypeCPTType();
				PotentialTable potTable = (PotentialTable)((IRandomVariable) node).getProbabilityFunction();
				
				// Add parents in the right order, so the values in the CPT are correct (overwrites the previous parents added).
				parents = of.createXMLBIFTypeNetworkTypeConditionalDistributionSetTypeConditionalDistributionTypeParentsType();
				for (int i = 1; i < potTable.variableCount(); i++) {
					XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.ParentsType.ParentType parent = of.createXMLBIFTypeNetworkTypeConditionalDistributionSetTypeConditionalDistributionTypeParentsTypeParentType();
					Node parentNode = (Node)potTable.getVariableAt(i);
					parent.setIndex(i - 1);
					parent.setName(parentNode.getName());
					parents.getParent().add(parent);
				}
				// Just add parents tag if there is a parent to be added.
				if (!parents.getParent().isEmpty()) {
					conditionalDistribution.setParents(parents);
				}
				
				// CPT values - DPI
				for (int i = 0; i < potTable.tableSize(); i++) {
					XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.CPTType.DependentParentIndexType dpi = of.createXMLBIFTypeNetworkTypeConditionalDistributionSetTypeConditionalDistributionTypeCPTTypeDependentParentIndexType();
					dpi.setIndex(i);
					dpi.setValue(potTable.getValue(i));
					cpt.getDependentParentIndex().add(dpi);
				}
				
				conditionalDistribution.setCPT(cpt);
				conditionalDistribution.setType(DistributionType.DISCRETE.toString());
			// NormalDistribution
			} else if (node instanceof ContinuousNode) {
				XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.NormalType normal = of.createXMLBIFTypeNetworkTypeConditionalDistributionSetTypeConditionalDistributionTypeNormalType();
				CNNormalDistribution distribution = ((ContinuousNode)node).getCnNormalDistribution();
				
				for (int functionIndex = 0; functionIndex < distribution.functionSize(); functionIndex++) {
					XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.NormalType.FunctionType function = of.createXMLBIFTypeNetworkTypeConditionalDistributionSetTypeConditionalDistributionTypeNormalTypeFunctionType();
					function.setIndex(functionIndex);
					function.setMean(distribution.getMean(functionIndex));
					function.setVariance(distribution.getVariance(functionIndex));
					
					XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.NormalType.FunctionType.ConstantsType constants = of.createXMLBIFTypeNetworkTypeConditionalDistributionSetTypeConditionalDistributionTypeNormalTypeFunctionTypeConstantsType();
					for (int constantIndex = 0; constantIndex < distribution.getConstantListSize(); constantIndex++) {
						XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.NormalType.FunctionType.ConstantsType.ConstantType constant = of.createXMLBIFTypeNetworkTypeConditionalDistributionSetTypeConditionalDistributionTypeNormalTypeFunctionTypeConstantsTypeConstantType();
						constant.setIndex(constantIndex);
						constant.setValue(distribution.getConstantAt(constantIndex, functionIndex));
						constants.getConstant().add(constant);
					}
					// Just add the constants tag if it has some constant to be added.
					if (!constants.getConstant().isEmpty()) {
						function.setConstants(constants);
					}
					
					normal.getFunction().add(function);
				}
				
				conditionalDistribution.setNormal(normal);
				conditionalDistribution.setType(DistributionType.CONTINUOUS.toString());
			}
			
			conditionalDistributionSet.getConditionalDistribution().add(conditionalDistribution);
			
		} //for

		XMLBIFNetwork.setConditionalDistributionSet(conditionalDistributionSet);
		
	} 
	
	private static Node makeNode(XMLBIFType.NetworkType.VariablesType.VariableType variable){
		
		Node node = null;
		VariableType nodeType = VariableType.valueOf(variable.getType().toUpperCase(Locale.ROOT));
		
		if (nodeType == VariableType.DISCRETEPROBABILISTIC) {
			node = new ProbabilisticNode();
		} else if (nodeType == VariableType.CONTINUOUSPROBABILISTIC) { 
			node = new ContinuousNode();
		} else if (nodeType == VariableType.DECISION) {
			node = new DecisionNode();
		} else if (nodeType == VariableType.UTILITY) {
			node = new UtilityNode();
		} else {
			throw new IllegalArgumentException("Unknown variable type '"
					+ nodeType + "' of variable " + variable);
		}
		
		node.setName(variable.getName());
		node.setDescription(variable.getDescription());
		node.setPosition(variable.getXPos(), variable.getYPos());
		node.setSize(variable.getWidth(), variable.getHeight());
		node.setColor(new Color(variable.getRgbColor()));
				
		// Only add states for non continuous node.
		if (nodeType != VariableType.CONTINUOUSPROBABILISTIC) {
			List stateList = variable.getState(); 
			
			for (int j = 0; j < stateList.size(); j++){
				XMLBIFType.NetworkType.VariablesType.VariableType.StateType state = (XMLBIFType.NetworkType.VariablesType.VariableType.StateType)stateList.get(j);
				node.appendState(state.getName());
				// TODO set description
				// TODO set mmedia
			}
		}
		
		// Fill Metaphore values if present
		XMLBIFType.NetworkType.VariablesType.VariableType.MetaphoreType metaphore = (XMLBIFType.NetworkType.VariablesType.VariableType.MetaphoreType)variable.getMetaphore(); 
		if (metaphore != null){
			
			node.setInformationType(Node.EXPLANATION_TYPE);
			
			node.setExplanationDescription(metaphore.getDescription());
			
			/* Explanation */
			List explanationList = metaphore.getExplanation(); 
			
			if(!(explanationList.isEmpty())){
				for (int i = 0; i < explanationList.size(); i++){
					XMLBIFType.NetworkType.VariablesType.VariableType.MetaphoreType.ExplanationType explanation = (XMLBIFType.NetworkType.VariablesType.VariableType.MetaphoreType.ExplanationType)explanationList.get(i); 
					ExplanationPhrase explanationPhrase = new ExplanationPhrase();
					explanationPhrase.setNode(explanation.getEvidence());
					explanationPhrase.setPhrase(explanation.getComments());
					
					EvidenceType evidenceType = EvidenceType.valueOf(explanation.getEvidenceType().toUpperCase(Locale.ROOT));
					if (evidenceType == EvidenceType.TRIGGER) {
						explanationPhrase.setEvidenceType(ExplanationPhrase.TRIGGER_EVIDENCE_TYPE);
					} else if (evidenceType == EvidenceType.EXCLUSIVE) {
						explanationPhrase.setEvidenceType(ExplanationPhrase.EXCLUSIVE_EVIDENCE_TYPE);
					} else if (evidenceType == EvidenceType.NECESSARY) {
						explanationPhrase.setEvidenceType(ExplanationPhrase.NECESSARY_EVIDENCE_TYPE);
					} else if (evidenceType == EvidenceType.COMPLEMENTARY) {
						explanationPhrase.setEvidenceType(ExplanationPhrase.COMPLEMENTARY_EVIDENCE_TYPE);
					} else if (evidenceType == EvidenceType.NA) {
						
					}
					
					node.addExplanationPhrase(explanationPhrase);
				}	
			}
		}
		
		if (node instanceof IRandomVariable) {
			IProbabilityFunction potTable = ((IRandomVariable)node).getProbabilityFunction();
			potTable.addVariable(node);
		}
		
		return node; 
	}
	
	/* 
	 * fills the XML model a root element followed by all its children, and aps logos, recursevely
	 * it does the same for all its children. 
	 */
	private static void processTreeNode (
			NodeHierarchy.Entry node,
			XMLBIFType.HierarchyType hierarchy) throws JAXBException{
		
		ObjectFactory of = new ObjectFactory(); 
		
		XMLBIFType.HierarchyType.RootType root = of.createXMLBIFTypeHierarchyTypeRootType(); 
		
		root.setName(node.getLabel());
		
		//insert children as level and save'em to be searched after
		int childCount = node.getChildCount();
		if (!node.isLeaf()) {
			for (int i = 0; i < childCount; i++) {
				//Insercao
				XMLBIFType.HierarchyType.RootType.LevelType level = of.createXMLBIFTypeHierarchyTypeRootTypeLevelType(); 
				level.setName(node.getChildAt(i).getLabel()); 					
				
				root.getLevel().add(level); 
				
			}
			
			hierarchy.getRoot().add(root); 
			
			//percorrer filhos
			for (int i = 0; i < childCount; i++){
				//Verificar as hierarchias dos filhos
				processTreeNode(node.getChildAt(i), hierarchy);	
			}
		}
		
	}
	
	
	private static NodeHierarchy.Entry loadHierarchicTree(XMLBIFType.HierarchyType hierarchy){
		
		boolean out = false; 
		
		ArrayList rootList = (ArrayList)hierarchy.getRoot(); 
		XMLBIFType.HierarchyType.RootType rootXML = (XMLBIFType.HierarchyType.RootType) rootList.get(0); 
		
		NodeHierarchy.Entry root = new NodeHierarchy.Entry(rootXML.getName());
		
		NodeHierarchy.Entry actualNode = root;
		
		ArrayList<NodeHierarchy.Entry> rootsTree = new ArrayList<NodeHierarchy.Entry>(); 
		
		rootsTree.add(actualNode); 
		
		for(int i = 0; i < rootList.size(); i++){
			
			XMLBIFType.HierarchyType.RootType actualRoot = (XMLBIFType.HierarchyType.RootType) rootList.get(i); 
			
			actualNode = getActualNode(rootsTree, actualRoot.getName());  
			
			ArrayList childList = (ArrayList) actualRoot.getLevel();
			
			// add children
			for(int j = 0; j < childList.size(); j++){
				XMLBIFType.HierarchyType.RootType.LevelType child = (XMLBIFType.HierarchyType.RootType.LevelType)childList.get(j); 
				NodeHierarchy.Entry childNode = new NodeHierarchy.Entry(child.getName()); 

				actualNode.add(childNode); 
				rootsTree.add(childNode); 
			}		
		}
		return root; 
	}
	
	/* returns a node with specified name and removes it from the list*/
	private static NodeHierarchy.Entry getActualNode(ArrayList<NodeHierarchy.Entry> rootsTree, String name){
	    boolean found = false;  
		int index = 0; 
	    
		NodeHierarchy.Entry node = null; 
		while (found == false){
			if (name.compareTo(rootsTree.get(index).toString()) != 0){
				index++; 
			}
			else{
				found = true;
				node = rootsTree.get(index); 
			}
		}
		rootsTree.remove(index); 
		
		return node; 	
	}

}
