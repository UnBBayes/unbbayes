/**
 * 
 */
package unbbayes.prs.oobn.compiler.impl;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import unbbayes.gui.oobn.node.OOBNNodeGraphicalWrapper;
import unbbayes.prs.Edge;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.msbn.AbstractMSBN;
import unbbayes.prs.msbn.SingleAgentMSBN;
import unbbayes.prs.msbn.SubNetwork;
import unbbayes.prs.oobn.IOOBNClass;
import unbbayes.prs.oobn.IOOBNNode;
import unbbayes.prs.oobn.IObjectOrientedBayesianNetwork;
import unbbayes.prs.oobn.compiler.IDisconnectedNetworkToMultipleSubnetworkConverter;
import unbbayes.prs.oobn.compiler.IOOBNCompiler;
import unbbayes.prs.oobn.impl.DefaultOOBNNode;
import unbbayes.prs.oobn.resources.Resources;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

/**
 * @author Shou Matsumoto
 *
 */
public class OOBNToSingleAgentMSBNCompiler implements IOOBNCompiler {

	
	private IDisconnectedNetworkToMultipleSubnetworkConverter multipleSubNetworkConverter = null;
	/** The instance that each network was made from, as x.y for y inside x; the name of the class for the main one. */
	private final Map<Network, String> instanceOfNetwork = new IdentityHashMap<Network, String>();
	/** The names of the instances around the one that is visited now, from the outside, and its own. */
	private final List<String> path = new ArrayList<String>();
	/** Which node has its table under each name of the MSBN, for the message. */
	private final Map<String, String> owners = new HashMap<String, String>();
	
	/**
	 * Default constructor. It is made protected in order to make it easier to extend
	 * It does not initialize components (so, it must be done manually)
	 */
	protected OOBNToSingleAgentMSBNCompiler() {
//		this.setMultipleSubNetworkConverter(DisconnectedNetworkToMultipleSubnetworkConverterImpl.newInstance());
	}
	
//	/**
//	 * Default constructor. It is made protected in order to make it easier to extend
//	 * It sets multipleSubNetworkConverter as a default one.
//	 * @param converter : This multipleSubNetworkConverter is a component which does the final touch of the generated
//	 * MSBN. Eg. converts disconnected sub-networks into multiple MSBN sections.
//	 */
//	protected OOBNToSingleAgentMSBNCompiler(IDisconnectedNetworkToMultipleSubnetworkConverter converter) {
//		this.setMultipleSubNetworkConverter(converter);
//	}
	
	/**
	 * Default construction method
	 * It sets multipleSubNetworkConverter as a default one.
	 * @return a new instance
	 */
	public static OOBNToSingleAgentMSBNCompiler newInstance() {
		OOBNToSingleAgentMSBNCompiler newObj = new OOBNToSingleAgentMSBNCompiler();
		newObj.setMultipleSubNetworkConverter(DisconnectedNetworkToMultipleSubnetworkConverterImpl.newInstance());
		return newObj;
	}
	
	/**
	 * 
	 * @param converter: This multipleSubNetworkConverter is a component which does the final touch of the generated
	 * MSBN in order to make it compatible with other modules within UnBBayes. 
	 * Eg. converts disconnected sub-networks into multiple MSBN sections.
	 * @return
	 */
	public static OOBNToSingleAgentMSBNCompiler newInstance(IDisconnectedNetworkToMultipleSubnetworkConverter converter ) {
		OOBNToSingleAgentMSBNCompiler newObj = new OOBNToSingleAgentMSBNCompiler();
		newObj.setMultipleSubNetworkConverter(converter);
		return newObj;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.oobn.compiler.IOOBNCompiler#compile(unbbayes.prs.oobn.IObjectOrientedBayesianNetwork, unbbayes.prs.oobn.IOOBNClass)
	 */
	public Network compile(IObjectOrientedBayesianNetwork oobn,
			IOOBNClass mainClass) {
				
		// what each section comes from, for messages: SubNetwork has no equals of its own, so these are the objects themselves
		final Map<SubNetwork, String> instanceOfSection = new IdentityHashMap<SubNetwork, String>();
		instanceOfNetwork.clear();
		path.clear();
		owners.clear();
		AbstractMSBN msbn = new SingleAgentMSBN(mainClass.getClassName()) {	// MSBN to be returned
			/** The user of an OOBN made instances, not sections (#4407). */
			@Override
			protected String getCircleMessage(Node node, SubNetwork one, SubNetwork other, List<SubNetwork> without) {
				Set<String> between = new LinkedHashSet<String>();
				for (SubNetwork each : without) {
					between.add(instanceOfSection.get(each));
				}
				return MessageFormat.format(ResourceController.newInstance().getBundle(Resources.class.getName())
						.getString("instancesInCircle"), node.getName(), instanceOfSection.get(one), instanceOfSection.get(other),
						String.join(", ", between));
			}

			/** A class can split into several sections, so a node says which part is meant. */
			@Override
			protected String getUnconnectedMessage(SubNetwork one, SubNetwork other) {
				return MessageFormat.format(ResourceController.newInstance().getBundle(Resources.class.getName())
						.getString("partsNotConnected"), one.getNodes().get(0).getName(), instanceOfSection.get(one),
						other.getNodes().get(0).getName(), instanceOfSection.get(other));
			}
		};
					
		// create an instance of mainClass
		IOOBNNode mainInstance = DefaultOOBNNode.newInstance();
		mainInstance.setParentClass(mainClass);
		mainInstance.setName(mainClass.getClassName());
		mainInstance.setType(IOOBNNode.TYPE_INSTANCE);
		
		// generate the networks using the main instance, no prefix and no mappings to upper input nodes (since there is no upper)
		Collection<Network> generatedNetworks = this.generateNetworksRecursively(mainInstance, "", new HashMap<String, ProbabilisticNode>());
		
		try {
			// add each class to MSBN (treating only those referenced by mainClass/mainInstance)
			// if a network is disconnected, it becomes several sections, each of them connected
			Map<Network, Collection<SubNetwork>> sectionsOf = new LinkedHashMap<Network, Collection<SubNetwork>>();
			Set<String> connected = new HashSet<String>();	// the nodes of all sections
			for (Network newNetwork : generatedNetworks) {
				Collection<SubNetwork> sections = this.getMultipleSubNetworkConverter().generateSubnetworks(newNetwork);
				sectionsOf.put(newNetwork, sections);
				for (SubNetwork section : sections) {
					connected.addAll(getNames(section));
				}
			}
			for (Network newNetwork : generatedNetworks) {
				Collection<SubNetwork> sections = new ArrayList<SubNetwork>(sectionsOf.get(newNetwork));
				sections.addAll(getSharedSingleNodes(newNetwork, sections, connected));
				for (SubNetwork section : sections) {
					msbn.addNetwork(section);
					instanceOfSection.put(section, instanceOfNetwork.get(newNetwork));
				}
			}
		} catch (Exception e) {
			String message  = "Could not convert " + oobn.getTitle() 
			 				+ " using " + mainClass.getNetwork().getName()
			 				+ " as main class";
//			Debug.println(this.getClass(), message, e);
			throw new RuntimeException(message , e);
		}
		
		
		
		return msbn;
	}
	
	/**
	 * An MSBN knows a node only by its name. The node m in the instance x is x_m there, and the class can have a node x_m of its own: they
	 * would count as one node (#4422). An input that is connected isn't an owner, because it is the same node as its parent on purpose.
	 * @param name	the name in the MSBN
	 * @param node	says which node it is
	 */
	private void refuseSameName(String name, String node) {
		String other = owners.put(name, node);
		if (other != null) {
			throw new IllegalArgumentException(MessageFormat.format(ResourceController.newInstance().getBundle(Resources.class.getName())
					.getString("sameFullName"), name, other, node));
		}
	}

	/** @return the node and where it is, such as "m" (x.y: Part) */
	private static String describe(String node, String instance, IOOBNClass type) {
		String className = type.getClassName();
		return "\"" + node + "\" (" + (instance.equals(className) ? "" : instance + ": ") + className + ")";
	}

	private static Set<String> getNames(Network network) {
		Set<String> ret = new HashSet<String>();
		for (Node node : network.getNodes()) {
			ret.add(node.getName());
		}
		return ret;
	}

	/**
	 * The converter leaves out a node without any arc. That changes nothing if no other section has it. Otherwise it gets a section of its
	 * own here, so that its table exists exactly once: without it, an output counted as uniform (#4408), and the table of a node that is
	 * the input of several instances was copied to each of them (#4409).
	 * @param network	an instance
	 * @param sections	the sections that the converter made of it
	 * @param connected	the names of all nodes in the sections of all instances
	 */
	private static Collection<SubNetwork> getSharedSingleNodes(Network network, Collection<SubNetwork> sections, Set<String> connected) {
		Collection<SubNetwork> ret = new ArrayList<SubNetwork>();
		Set<String> own = new HashSet<String>();
		for (SubNetwork section : sections) {
			own.addAll(getNames(section));
		}
		for (Node node : network.getNodes()) {
			// a uniform table says nothing. A node has one if another instance has its table
			if (!own.contains(node.getName()) && connected.contains(node.getName())
					&& !isUniform(((ProbabilisticNode) node).getProbabilityFunction())) {
				int count = sections.size() + ret.size();
				SubNetwork single = new SubNetwork(count == 0 ? network.getName() : network.getName() + "_" + count);
				single.addNode(node);
				ret.add(single);
			}
		}
		return ret;
	}

	private static boolean isUniform(PotentialTable table) {
		for (int i = 1; i < table.tableSize(); i++) {
			if (table.getValue(i) != table.getValue(0)) {
				return false;
			}
		}
		return true;
	}

	private static void setUniform(ProbabilisticNode node) {
		PotentialTable cpt = node.getProbabilityFunction();
		for (int i = 0; i < cpt.tableSize(); i++) {
			cpt.setValue(i, 1f / node.getStatesSize());
		}
	}

	/**
	 * This method visits in-depth the instances called by thisInstance and generates subnetworks from them, recursively.
	 * The initial call must set at least thisInstances' name and original class; also set prefix as "" and 
	 * inputInstanceToParentCloneMap as empty (not null).
	 * 
	 * @param thisInstance: instance node to be converted to a network
	 * @param prefix: name prefix. Should be used as classpath and should contain separator ("_")
	 * @param inputInstanceToParentCloneMap: maps a inputInstance.getOriginalNode().getName() to unique inputInstance.getParents(0)
	 * @return collection of generated networks
	 */
	protected Collection<Network> generateNetworksRecursively(IOOBNNode thisInstance, String prefix, Map<String,ProbabilisticNode> inputInstanceToParentCloneMap) {
		
		Collection<Network> ret = new ArrayList<Network>();
		
		Collection<IOOBNNode> usedInstances = new ArrayList<IOOBNNode>();	// traces what instances/classes are being called by this class
		
//		Collection<IOOBNNode> usedInputInstances = new ArrayList<IOOBNNode>(); // traces what instance input nodes are used within this class
		
		// traces what instance input nodes are used by this class (by name) and maps it to its parent's clone (which is added to new Network)
		Map<String, ProbabilisticNode>  newInputInstanceToParentCloneMap = new HashMap<String, ProbabilisticNode>();	
		
		
		// traces the generated clone node and its original (original[key] -> clone[object])
		Map<String, ProbabilisticNode> originalNameToCloneMap = new HashMap<String, ProbabilisticNode>();
		
		SubNetwork newNetwork = null;	// new network to add
		if (thisInstance.getName() != null && !thisInstance.getName().equalsIgnoreCase("")) {
			// if instance name was defined, use it as the new network's name
			newNetwork = new SubNetwork(thisInstance.getName());
		} else {
			// if no instance name was defined, use the class name (concat with prefix).
			try {
				newNetwork = new SubNetwork(prefix + thisInstance.getParentClass().getClassName());
			} catch (Exception e) {
				// if we cannot obtain even the classname, use "Main" as default name
				newNetwork = new SubNetwork("Main");
			}
		}
		
		String instanceName = path.isEmpty() ? thisInstance.getName() : String.join(".", path);
		instanceOfNetwork.put(newNetwork, instanceName);
		
		// the node that each connected input of this instance was bound to, by its name, with the input that it is (#4458)
		Map<String, String> inputOfBoundNode = new HashMap<String, String>();
		
		// start filling nodes using the class' nodes
		for (IOOBNNode node : thisInstance.getParentClass().getAllNodes()) {
			if ( node.getType() == node.TYPE_INSTANCE_INPUT ) {
				// instance and instance input are not added to compiled network
				// but I'd like to trace it in order to know what instance inputs are being instanciated
//				usedInputInstances.add(node);
				// we do not map it to the instance input map now because we do not have the clone nodes yet
				continue;
			}
			if ( node.getType() == node.TYPE_INSTANCE ) {
				// instance and instance input are not added to compiled network
				// but i'd like to trace it in order to know what classes are called by this
				usedInstances.add(node);
				continue;
			}
			
			// if this code is reached, the node must be output (normal and instance), normal input or private
			
			// obtain the graphical node representation and clone it
			ProbabilisticNode probabilisticNode = (ProbabilisticNode)((ProbabilisticNode)thisInstance.getParentClass().getNetwork().getNode(node.getName())).clone();
			
			// map the original node to its clone node
			if (originalNameToCloneMap.put(node.getName(), probabilisticNode) != null) {
				Debug.println(this.getClass(), "There were more than one mapping from " + node.getName() + " to " + probabilisticNode.getName());
			}
			
			// if node is a input, convert its name to its caller's node (parent of the input node)
			// this is the process of merging (unifying) the input node with its parent (we may call this as instantiation of input node)
			if (node.getType() == node.TYPE_INPUT) {
				
				// the map contains key which is the instance input node's name, which must be prefix + node.getName()
				ProbabilisticNode parentClone = inputInstanceToParentCloneMap.get(prefix + node.getName());
				
				if (parentClone != null) {
					
					// two inputs that are the same node can't both be in the network of the instance
					String otherInput = inputOfBoundNode.put(parentClone.getName(), node.getName());
					if (otherInput != null) {
						throw new IllegalArgumentException(MessageFormat.format(ResourceController.newInstance()
								.getBundle(Resources.class.getName()).getString("sameNodeInTwoInputs"), instanceName, otherInput,
								node.getName(), parentClone.getName()));
					}
					
					// since MSBN verifies node equality using names, setting the input name as the parent'name
					// should  be equivalent to set them as equal nodes (only at MSBN)
					probabilisticNode.setName(parentClone.getName());
					
					// The table is in the instance above. By setting it as uniform here, the MSBN behaves as if this node had none.
					setUniform(probabilisticNode);
					
				} else {
					// no parent was found for the upper instance of this input node. 
					// This means that the input node must behave as it is an private node
					// simply add prefix to its name.
					probabilisticNode.setName(prefix + probabilisticNode.getName());
					refuseSameName(probabilisticNode.getName(), describe(node.getName(), instanceName, thisInstance.getParentClass()));
				}				
				
				// since it may be a parent of an instance input node, let's register it
				// by doing this, we make it possible to delegate input nodes far deeper inside.
				for (IOOBNNode child : node.getOOBNChildren()) {
					if (child.getType() == child.TYPE_INSTANCE_INPUT) {
						// we use the prefix + name in order to support multiple nested namespace levels
						newInputInstanceToParentCloneMap.put(prefix + child.getName(), probabilisticNode);
						// despite we assume a node is parent of only one instance input, it may be changed later,
						// so, I'm not braking the operation
					}
				}
				
			} else {
				// this is either output or private node
				// simply add prefix to its name
				probabilisticNode.setName(prefix + probabilisticNode.getName());
				if (node.getType() == IOOBNNode.TYPE_INSTANCE_OUTPUT) {
					setUniform(probabilisticNode);	// its table is in the instance
				} else {
					refuseSameName(probabilisticNode.getName(), describe(node.getName(), instanceName, thisInstance.getParentClass()));
				}
				
				// since it may be a parent of an instance input node, let's register it
				for (IOOBNNode child : node.getOOBNChildren()) {
					if (child.getType() == child.TYPE_INSTANCE_INPUT) {
						// we use the prefix + name in order to support multiple nested namespace levels
						newInputInstanceToParentCloneMap.put(prefix + child.getName(), probabilisticNode);
						// despite we assume a node is parent of only one instance input, it may be changed later,
						// so, I'm not braking the operation
					}
				}
			}
			
			// add it to new network
			newNetwork.addNode(probabilisticNode);
		}
		
		// by now, we finished adding nodes and registering the input instantiation (using newinputInstanceToParentCloneMap)
		
		// since we've got the nodes, start filling edges
		// by running original network's edges and getting the clones using a map, we can do it
		for (Edge edge : thisInstance.getParentClass().getNetwork().getEdges()) {
			
			IOOBNNode originalParent = ((OOBNNodeGraphicalWrapper)edge.getOriginNode()).getWrappedNode();
			IOOBNNode originalChild = ((OOBNNodeGraphicalWrapper)edge.getDestinationNode()).getWrappedNode();
			
			ProbabilisticNode cloneParent = originalNameToCloneMap.get(originalParent.getName());
			ProbabilisticNode cloneChild = originalNameToCloneMap.get(originalChild.getName());
			
			// if both nodes are present in the new network as well, then a new edge must be created for new network
			if ( ( cloneParent != null ) && ( cloneChild != null ) ) {
				Edge newEdge = new Edge(cloneParent, cloneChild);
				// I do not want to use newNetwork.addEdge since that method adds the node as well.
				// so, I'm just forcing plane add.
				// This is dangerous, since getEdges might return a copy instead of a reference.
				newNetwork.getEdges().add(newEdge);
			}
			
		}
		
		// by now, we've got nodes and edges converted correctly,.
		
		
		// Unfortunately, the parents and CPT are still mapped to the original one. 
		// Let's use originalToCloneMap to re-map them.		
		for (Node cloneNode : newNetwork.getNodes()) {
			
			// stores the original parents and children (as new lists, since we want to clear them after this)
			List<Node> originalParents = new ArrayList<Node>(cloneNode.getParents());
			List<Node> originalChildren = new ArrayList<Node>(cloneNode.getChildren());
			
			// clear the adjacent nodes
			cloneNode.clearAdjacents();
			
			// clear the parents and children from the clone node
			cloneNode.getParents().clear();
			cloneNode.getChildren().clear();
			
			// Obtain CPT in order to re-map CPT variables
			PotentialTable cpt = null;
			if (cloneNode instanceof ProbabilisticNode) {
				cpt = ((ProbabilisticNode)cloneNode).getProbabilityFunction();
				// Each variable is still a node of the class. They are found by their names in the class, which are unique there. Don't
				// look for them with indexOfVariable(Node): an instance's output is equal to a node with its short name (#4410).
				for (int i = 0; i < cpt.variableCount(); i++) {
					ProbabilisticNode clone = originalNameToCloneMap.get(cpt.getVariableAt(i).getName());
					if (clone != null) {
						cpt.setVariableAt(i, clone);
					}
				}
			}
			
			// fill parents and children using the clones previously mapped by originalToCloneMap
			for (Node parent : originalParents) {
				Node nodeToAdd = originalNameToCloneMap.get(parent.getName());
				if (nodeToAdd != null) {
					cloneNode.getParents().add(nodeToAdd);
				}
			}
			
			for (Node child : originalChildren) {
				Node nodeToAdd = originalNameToCloneMap.get(child.getName());
				if (nodeToAdd != null) {
					cloneNode.getChildren().add(originalNameToCloneMap.get(child.getName()));	
					
					// I assume no CPT remapping is needed for children
				}
			}
			
			// regenerate adjacent nodes
			cloneNode.makeAdjacents();
			
		}
		
		// By now, we've got correct nodes, edges and parent/children mapping
		
		
		
		
		
				
		// register the added network to the return (list of generated network)
		ret.add(newNetwork);
		
		// do recursively (and add them to the list of generated network)
		for (IOOBNNode instance : usedInstances) {
			path.add(instance.getName());
			ret.addAll(this.generateNetworksRecursively( instance
						  							   , prefix + instance.getName() + "_"
						  							   , newInputInstanceToParentCloneMap ) );
			path.remove(path.size() - 1);
		}
		
		
		return ret;
	}

	/**
	 * This multipleSubNetworkConverter is a component which does the final touch of the generated
	 * MSBN in order to make it compatible with other modules within UnBBayes. 
	 * Eg. converts disconnected sub-networks into multiple MSBN sections.
	 * @return the multipleSubNetworkConverter
	 */
	public IDisconnectedNetworkToMultipleSubnetworkConverter getMultipleSubNetworkConverter() {
		return multipleSubNetworkConverter;
	}

	/**
	 * This multipleSubNetworkConverter is a component which does the final touch of the generated
	 * MSBN in order to make it compatible with other modules within UnBBayes. 
	 * Eg. converts disconnected sub-networks into multiple MSBN sections.
	 * @param multipleSubNetworkConverter the multipleSubNetworkConverter to set
	 */
	public void setMultipleSubNetworkConverter(
			IDisconnectedNetworkToMultipleSubnetworkConverter multipleSubNetworkConverter) {
		this.multipleSubNetworkConverter = multipleSubNetworkConverter;
	}
	
	
	
}
