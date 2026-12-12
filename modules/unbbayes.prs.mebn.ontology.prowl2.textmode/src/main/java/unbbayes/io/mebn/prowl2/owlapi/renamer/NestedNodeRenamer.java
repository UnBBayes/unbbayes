package unbbayes.io.mebn.prowl2.owlapi.renamer;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import org.apache.commons.beanutils.PropertyUtils;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNNode;
import unbbayes.util.Debug;

/**
 * Default node renamer with fields expected from
 * {@link SSBNChainOfResponsibilityImpl#createNodeRenamerFromIndividual(OWLReasoner, OWLNamedIndividual)}
 * 
 * @author Shou Matsumoto
 */
public class NestedNodeRenamer extends AbstractSSBNNodeRenamer {

	private NestedNodeRenamer parent = null;
	private Collection<NestedNodeRenamer> children = new ArrayList<>();

	// basic conditions
	private String residentNodeName = null;
//	objectEntityNameToExpect

	// common to condition & action
	private int argNum = Integer.MIN_VALUE;
	private String argNameMatch = null;

	// parameters for action
	private String replaceNameFrom = null;
	private String replaceNameTo = null;
//	private String replaceArgFrom = null;
	private String replaceArgTo = null;
	private String replaceStateFrom = null;
	private String replaceStateTo = null;
	private String nodeIRI = null;
	private SSBNNode ssbnNode;

	private boolean isInnerTranslation = false;
	private NestedNodeRenamer next;

	/**
	 * Public constructor with no arguments
	 */
	public NestedNodeRenamer() {
	}

	/**
	 * Default constructor initializing fields
	 * 
	 * @param parent
	 * @param children
	 * @param next
	 * @param residentNodeName
	 * @param argNum
	 * @param argClassName
	 * @param argNameMatch
	 * @param replaceNameFrom
	 * @param replaceNameTo
	 * @param replaceArgFrom
	 * @param replaceArgTo
	 * @param replaceStateFrom
	 * @param replaceStateTo
	 * @param nodeIRI
	 */
	public NestedNodeRenamer(NestedNodeRenamer parent, Collection<NestedNodeRenamer> children, NestedNodeRenamer next,
			String residentNodeName, int argNum, String argClassName, String argNameMatch, String replaceNameFrom,
			String replaceNameTo,
//			String replaceArgFrom, 
			String replaceArgTo, String replaceStateFrom, String replaceStateTo, String nodeIRI) {
		super();
		this.parent = parent;
		this.children = children;
		this.next = next;
		this.residentNodeName = residentNodeName;
		this.argNum = argNum;
		this.setObjectEntityNameToExpect(argClassName);
		this.argNameMatch = argNameMatch;
		this.replaceNameFrom = replaceNameFrom;
		this.replaceNameTo = replaceNameTo;
//		this.replaceArgFrom = replaceArgFrom;
		this.replaceArgTo = replaceArgTo;
		this.replaceStateFrom = replaceStateFrom;
		this.replaceStateTo = replaceStateTo;
		this.nodeIRI = nodeIRI;
	}

	@Override
	public void init(MultiEntityBayesianNetwork mebn, SSBN ssbn) {
		setMebn(mebn);
		setSsbn(ssbn);
		setResidentNode(mebn.getDomainResidentNode(getResidentNodeName()));

		// if this is a nested command, then handle tags like ${<some attribute>}
		if (parent != null) {

			// obtain all attributes we can read from parent
			Map<String, Object> properties = null;
			try {
				properties = PropertyUtils.describe(parent);
			} catch (IllegalAccessException | InvocationTargetException | NoSuchMethodException e) {
				throw new RuntimeException("Failed to extract getter/setter from parent name mapper: " + parent, e);
			}
			if (properties == null) {
				throw new RuntimeException("No getter/setter found in parent name mapper: " + parent);
			}

			// iterate on properties in order to substitute all the variables with actual
			// values. A LinkedHashMap is sorted in insertion order.
			LinkedHashMap<String, Object> propertiesToIterate = new LinkedHashMap<String, Object>();
//			Collection<Entry<String, Object>> propertiesToIterate = new ArrayList<>(properties.entrySet());
			// include special parameters:
			propertiesToIterate.putAll(
					Collections.singletonMap("node", (Object) parent.getSSBNNode().getProbNode().getName()));
			int matchingIndex = parent.getMatchingArgumentIndex(parent.getSSBNNode());
			if (matchingIndex >= 0) {
				propertiesToIterate.putAll(Collections.singletonMap("arg", (Object) parent.getSSBNNode()
						.getArgumentsAsList().get(matchingIndex).getEntity().getInstanceName()));
			}
			for (Entry<String, Object> entry : propertiesToIterate.entrySet()) {

				String replacement = "";
				if (entry.getValue() != null) {
					replacement = entry.getValue().toString();
				}

				// regex should be in a format like \\$\\{\\s*<NAME OF THE PROPERTY>\\s*\\}
				String regex = "\\$\\{\\s*" + entry.getKey() + "\\s*\\}";

				// substitute the occurrence of the regex (tag) on all arguments of this mapper
				if (residentNodeName != null) {
					residentNodeName = residentNodeName.replaceAll(regex, replacement);
				}
				if (getObjectEntityNameToExpect() != null) {
					this.setObjectEntityNameToExpect(getObjectEntityNameToExpect().replaceAll(regex, replacement));
				}
				if (argNameMatch != null) {
					argNameMatch = argNameMatch.replaceAll(regex, replacement);
				}
				if (replaceNameFrom != null) {
					replaceNameFrom = replaceNameFrom.replaceAll(regex, replacement);
				}
				if (replaceNameTo != null) {
					replaceNameTo = replaceNameTo.replaceAll(regex, replacement);
				}
//				if (replaceArgFrom != null) {
//					replaceArgFrom = replaceArgFrom.replaceAll(regex, replacement);
//				}
				if (replaceArgTo != null) {
					replaceArgTo = replaceArgTo.replaceAll(regex, replacement);
				}
				if (replaceStateFrom != null) {
					replaceStateFrom = replaceStateFrom.replaceAll(regex, replacement);
				}
				if (replaceStateTo != null) {
					replaceStateTo = replaceStateTo.replaceAll(regex, replacement);
				}
				if (nodeIRI != null) {
					nodeIRI = nodeIRI.replaceAll(regex, replacement);
				}
			}
		}

	}

	@Override
	public boolean isCompatible(SSBNNode ssbnNode) {

		// basic assertions
		if (ssbnNode == null) {
			return false;
		}
		if (getMebn() == null) {
			try {
				Debug.println(getClass(),
						"Name mapper was not initialized with an instance of MEBN. Attempting to extract it from available SSBN node...");
				setMebn(ssbnNode.getResident().getMFrag().getMultiEntityBayesianNetwork());
			} catch (Exception e) {
				throw new RuntimeException("Could not extract MEBN object from available SSBN node...", e);
			}
			if (getMebn() == null) {
				throw new NullPointerException(
						getClass().getName() + " must be initialized with some instance of MEBN");
			}
		}

		// if restriction on resident node was set, must match with resident node
		// associated with ssbn node
		if (getResidentNode() != null && !ssbnNode.getResident().equals(getResidentNode())) {
			return false;
		}

		// check for conditions related to arguments
		List<OVInstance> arguments = ssbnNode.getArgumentsAsList();
		if (arguments != null && !arguments.isEmpty() && getMatchingArgumentIndex(ssbnNode) < 0) {
			// node has arguments, but none is matching with condition
			return false;
		}

		Debug.println(getClass(), "Node name mapper " + this + " will be used for node " + ssbnNode.getProbNode());

		// at this point of code, the conditions related to resident node and arguments
		// were OK
		return true;
	}

	/**
	 * @param ssbnNode : the node where arguments will be extracted from
	 * @return index of argument in ssbnNode which matches with conditions specified
	 *         in {@link #getArgNum()}, {@link #getArgNameMatch()}, and
	 *         {@link #getObjectEntityNameToExpect()}. It will return the 1st
	 *         available argument matching condition. It will return the 1st
	 *         argument of the node if no condition was specified. Will return
	 *         negative if node is null, or no argument is available under the
	 *         condition.
	 * @see SSBNNode#getArguments()
	 */
	public int getMatchingArgumentIndex(SSBNNode ssbnNode) {

		// initial assertions
		if (ssbnNode == null) {
			return -1;
		}

		List<OVInstance> arguments = ssbnNode.getArgumentsAsList();
		if (arguments == null || arguments.isEmpty()) {
			return -1;
		}

		int indexToReturn = -1;

		// there are 3 conditions to check in argument:
		// (0) number/index,
		// (1) name, and
		// (2) type/class
		// Keep track of which condition was used to find argToReturn
		int searchCondition = -1;

		// if argument number is set, extract the argument
		if (argNum >= 0) {
			if (argNum >= arguments.size()) {
				// condition "argNum" was set, but does not match with current node's arguments.
				return -1;
			}
			indexToReturn = argNum;

			// Keep track of which condition was used to find argToReturn
			searchCondition = 0;
		}

		if (indexToReturn < 0) {
			// search for argument based on name condition
			if (argNameMatch != null) {
				// find 1st match
				for (int i = 0; i < arguments.size(); i++) {
					OVInstance arg = arguments.get(i);
					if (arg.getEntity().getInstanceName().matches(argNameMatch)) {

						indexToReturn = i;

						// Keep track of which condition was used to find argToReturn
						searchCondition = 1;

						break;
					}
				}
			}
		}

		if (indexToReturn < 0) {
			// search for argument based on type/class condition
			if (getObjectEntityNameToExpect() != null) {
				// find 1st match
				for (int i = 0; i < arguments.size(); i++) {
					OVInstance arg = arguments.get(i);
					try {
						// following is better than simple type comparison, because it also works with
						// multiple inheritance too
						ObjectEntityInstance instance = getMebn().getObjectEntityContainer()
								.getObjectEntityByName(getObjectEntityNameToExpect())
								.getInstanceByName(arg.getEntity().getInstanceName());
						if (instance != null) {

							// type of argument is compatible with expected
							indexToReturn = i;

							// Keep track of which condition was used to find argToReturn
							searchCondition = 2;

							break;
						}
					} catch (Exception e) {
						Debug.println(getClass(), "Failed to extract class/type of argument " + arg
								+ ". Type/class checking will be ignored for this argument. " + e.getMessage());
					}
				}
			}
		}

		// at this point, if argument was not find, then there was no condition in
		// arguments
		if (indexToReturn < 0) {

			// just return the 1st argument of node
			return 0;

		} else {
			// at this point, searchCondition is 0 or above...

			// Check compatibility with conditions not yet tested.
			// No need to check for argNum now,
			// because if argNum >= 0, and searchCondition >= 0,
			// then it was already used for getting argToReturn.

			// check if name matches with regex
			if (argNameMatch != null && searchCondition < 1) {
				// argNum was used to find argToReturn.
				// try if it will also match with argNameMatch
				if (!arguments.get(indexToReturn).getEntity().getInstanceName().matches(argNameMatch)) {
					return -1;
				}
			}

			// check if class matches with expected
			if (getObjectEntityNameToExpect() != null && searchCondition < 2) {
				// argNum or argNameMatch was used to find argToReturn.
				// try if it will also match with class name
				try {
					// following is better than simple type comparison, because it also works with
					// multiple inheritance too
					ObjectEntityInstance instance = getMebn().getObjectEntityContainer()
							.getObjectEntityByName(getObjectEntityNameToExpect())
							.getInstanceByName(arguments.get(indexToReturn).getEntity().getInstanceName());
					if (instance == null) {
						// type of argument is not compatible with expected
						return -1;
					}
				} catch (Exception e) {
					Debug.println(getClass(), "Could not access associated entities.", e);
				}
			}

			return indexToReturn;
		}
	}

	@Override
	public void run(SSBNNode ssbnNode) {
		this.ssbnNode = ssbnNode;

		if (ssbnNode == null || ssbnNode.getProbNode() == null) {
			// there is pretty much nothing we can translate
			return;
		}

		// note: init has supposedly handled references to variables in parent,
		// so no need to refer to parent here in this method.
		// We can now perform each of the translations

		// translations related to names: replaceNameFrom, replaceNameTo
		if (replaceNameTo != null) {
			// if "from" was not provided, replace entire name.
			String newName = replaceNameTo;
			if (replaceNameFrom != null) {
				// if "from" was provided, then replace only the occurrences.
				newName = ssbnNode.getProbNode().getName().replaceAll(replaceNameFrom, replaceNameTo);
			}
			ssbnNode.getProbNode().setName(newName);
		}

		int matchingArgumentIndex = getMatchingArgumentIndex(ssbnNode);
		// translations related to names: replaceArgFrom, replaceArgTo
		if (matchingArgumentIndex >= 0 && replaceArgTo != null) {

			// separate the name of the node into 2 sections: name of resident node and list
			// of arguments
			String origName = ssbnNode.getProbNode().getName();
			// "__" (two underscores) separate node section and argument section
			String nodeSection = origName.substring(0, origName.indexOf("__"));
//			String argSection = origName.substring(origName.indexOf("__") + 2);	// does not include __
//			String[] args = argSection.split("_");
			List<OVInstance> originalArgs = ssbnNode.getArgumentsAsList();
			String[] args = new String[originalArgs.size()];
			for (int i = 0; i < args.length; i++) {
				args[i] = originalArgs.get(i).getEntity().getInstanceName();
			}

			// replace only the occurrences in arguments
			args[matchingArgumentIndex] = replaceArgTo;

			// re-build new name from the sections
			String newName = nodeSection;
			if (args.length > 0) {
				newName += "_";
				for (String arg : args) {
					newName += "_" + arg;
				}
			}

			ssbnNode.getProbNode().setName(newName);
		}

		// replace states
		if (replaceStateTo != null) {
			// iterate on the states of the node
			ProbabilisticNode probNode = ssbnNode.getProbNode();
			for (int i = 0; i < probNode.getStatesSize(); i++) {
				// check if current state matches with expected
				if (replaceStateFrom != null && !probNode.getStateAt(i).matches(replaceStateFrom)) {
					// do not change label if didn't match
					continue;
				}
				// if expected == null or it matched with current state,
				// set current state to replaceStateTo
				probNode.setStateAt(replaceStateTo, i);
			}
		}

		// handle IRI if it was set
		if (nodeIRI != null) {
			wrapSSBNNode(nodeIRI, ssbnNode, getSsbn(), getMebn());
		}

		// init all children
		if (children != null) {
			for (ISSBNNodeCommand child : children) {
				// just to make sure the child can refer to the parent
//				if (child instanceof NestedNodeRenamer) {
//					((NestedNodeRenamer) child).setParent(this);
//				}
				child.init(getMebn(), getSsbn());
			}
		}
		// also init next command
		if (next != null) {
			// just to make sure the next command can refer to the parent
//			if (next instanceof NestedNodeRenamer) {
//				((NestedNodeRenamer) next).setParent(this);
//			}
			next.init(getMebn(), getSsbn());
		}

		// also run all children
		if (children != null) {
			for (ISSBNNodeCommand child : children) {
				// next command can run on any ssbn node
				for (SSBNNode ssbnNodeForChild : getSsbn().getSsbnNodeList()) {
					if (child.isCompatible(ssbnNodeForChild)) {
						child.run(ssbnNodeForChild);
					}
				}
			}
		}
		// run next command
		if (next != null) {
			// next command should run on same ssbn node
			if (next.isCompatible(ssbnNode)) {
				next.run(ssbnNode);
			}
		}
	}

	/**
	 * @return parent in nested node renaming operation. Child node renaming
	 *         operations should be able to access parent's attributes by using
	 *         escapes like ${ssbnNode}
	 */
	public NestedNodeRenamer getParent() {
		return parent;
	}

	/**
	 * @param parent : parent in nested node renaming operation
	 */
	public void setParent(NestedNodeRenamer parent) {
		this.parent = parent;
	}

	/**
	 * @return children in nested renaming operation.
	 */
	public Collection<NestedNodeRenamer> getChildren() {
		return children;
	}

	public void setChildren(Collection<NestedNodeRenamer> children) {
		this.children = children;
	}

	public String getResidentNodeName() {
		return residentNodeName;
	}

	public void setResidentNodeName(String residentNodeName) {
		this.residentNodeName = residentNodeName;
	}

	public int getArgNum() {
		return argNum;
	}

	public void setArgNum(int argNum) {
		this.argNum = argNum;
	}

	public String getArgNameMatch() {
		return argNameMatch;
	}

	public void setArgNameMatch(String argNameMatch) {
		this.argNameMatch = argNameMatch;
	}

	public String getReplaceNameFrom() {
		return replaceNameFrom;
	}

	public void setReplaceNameFrom(String replaceNameFrom) {
		this.replaceNameFrom = replaceNameFrom;
	}

	public String getReplaceNameTo() {
		return replaceNameTo;
	}

	public void setReplaceNameTo(String replaceNameTo) {
		this.replaceNameTo = replaceNameTo;
	}

//	public String getReplaceArgFrom() {
//		return replaceArgFrom;
//	}
//
//	public void setReplaceArgFrom(String replaceArgFrom) {
//		this.replaceArgFrom = replaceArgFrom;
//	}

	public String getReplaceArgTo() {
		return replaceArgTo;
	}

	public void setReplaceArgTo(String replaceArgTo) {
		this.replaceArgTo = replaceArgTo;
	}

	public String getReplaceStateFrom() {
		return replaceStateFrom;
	}

	public void setReplaceStateFrom(String replaceStateFrom) {
		this.replaceStateFrom = replaceStateFrom;
	}

	public String getReplaceStateTo() {
		return replaceStateTo;
	}

	public void setReplaceStateTo(String replaceStateTo) {
		this.replaceStateTo = replaceStateTo;
	}

	public String getNodeIRI() {
		return nodeIRI;
	}

	public void setNodeIRI(String nodeIRI) {
		this.nodeIRI = nodeIRI;
	}

	/**
	 * @return the ssbnNode
	 */
	public SSBNNode getSSBNNode() {
		return ssbnNode;
	}

	/**
	 * @param ssbnNode the ssbnNode to set
	 */
	public void setSSBNNode(SSBNNode ssbnNode) {
		this.ssbnNode = ssbnNode;
	}

	@Override
	public String toString() {

		StringBuilder builder = new StringBuilder();

		// print the conditions
		builder.append("\nConditions={");
		boolean hasEntry = false;
		if (residentNodeName != null) {
			builder.append("residentNodeName=" + residentNodeName);
			hasEntry = true;
		}
		if (getObjectEntityNameToExpect() != null) {
			if (hasEntry) {
				builder.append(",");
			}
			builder.append("objectEntityNameToExpect=" + getObjectEntityNameToExpect());
			hasEntry = true;
		}
		if (argNum >= 0) {
			if (hasEntry) {
				builder.append(",");
			}
			builder.append("argNum=" + argNum);
			hasEntry = true;
		}
		if (argNameMatch != null) {
			if (hasEntry) {
				builder.append(",");
			}
			builder.append("argNameMatch=" + argNameMatch);
			hasEntry = true;
		}

		// print the mapping information
		builder.append("}, Mapping={");
		hasEntry = false;
		if (replaceNameFrom != null) {
			builder.append("replaceNameFrom=" + replaceNameFrom);
			hasEntry = true;
		}
		if (replaceNameTo != null) {
			if (hasEntry) {
				builder.append(",");
			}
			builder.append("replaceNameTo=" + replaceNameTo);
			hasEntry = true;
		}
//		if (replaceArgFrom != null) {
//			if (hasEntry) {
//				builder.append(",");
//			}
//			builder.append("replaceArgFrom=" + replaceArgFrom);
//			hasEntry = true;
//		}
		if (replaceArgTo != null) {
			if (hasEntry) {
				builder.append(",");
			}
			builder.append("replaceArgTo=" + replaceArgTo);
			hasEntry = true;
		}
		if (replaceStateFrom != null) {
			if (hasEntry) {
				builder.append(",");
			}
			builder.append("replaceStateFrom=" + replaceStateFrom);
			hasEntry = true;
		}
		if (replaceStateTo != null) {
			if (hasEntry) {
				builder.append(",");
			}
			builder.append("replaceStateTo=" + replaceStateTo);
			hasEntry = true;
		}
		if (nodeIRI != null) {
			if (hasEntry) {
				builder.append(",");
			}
			builder.append("nodeIRI=" + nodeIRI);
			hasEntry = true;
		}
		if (ssbnNode != null) {
			if (hasEntry) {
				builder.append(",");
			}
			builder.append("ssbnNode=" + ssbnNode.getProbNode());
			hasEntry = true;
		}

		builder.append("}");

		// if nested, print parent/children
		if (parent != null) {
			builder.append("\nParent:\n" + parent);
		}
//		if (children != null
//				&& !children.isEmpty()) {
//			builder.append("\nChildren:");
//			for (ISSBNNodeCommand child : children) {
//				builder.append("\n" + child);
//			}
//		}
//		if (next != null) {
//			builder.append("\nNext:\n" + next);
//		}

		return builder.toString();
	}

	/**
	 * @return the isInnerTranslation
	 */
	public boolean isInnerTranslation() {
		return isInnerTranslation;
	}

	/**
	 * @param isInnerTranslation the isInnerTranslation to set
	 */
	public void setInnerTranslation(boolean isInnerTranslation) {
		this.isInnerTranslation = isInnerTranslation;
	}

	/**
	 * @return the next
	 */
	public NestedNodeRenamer getNext() {
		return next;
	}

	/**
	 * @param next the next to set
	 */
	public void setNext(NestedNodeRenamer next) {
		this.next = next;
	}

}
