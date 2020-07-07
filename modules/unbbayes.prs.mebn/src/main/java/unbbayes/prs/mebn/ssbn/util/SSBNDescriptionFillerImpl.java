package unbbayes.prs.mebn.ssbn.util;

import java.util.Collection;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNNode;
import unbbayes.util.Debug;

/**
 * Default implementation of {@link ISSBNDescriptionFiller} which will attempt
 * to fill {@link unbbayes.prs.Node#setAlternativeLabel(String)} and
 * {@link unbbayes.prs.Node#setDescription(String)} by combining those extracted
 * from a {@link MultiEntityBayesianNetwork}.
 * 
 * @author cardialfly
 *
 */
public class SSBNDescriptionFillerImpl implements ISSBNDescriptionFiller {

	private MultiEntityBayesianNetwork mebn;

	/**
	 * Default constructor is not public to disallow direct access. Use
	 * {@link #getInstance(MultiEntityBayesianNetwork)} instead.
	 */
	protected SSBNDescriptionFillerImpl() {
	}

	/**
	 * @param mebn : the {@link MultiEntityBayesianNetwork} from which information
	 *             will be extracted in order to populate
	 *             {@link unbbayes.prs.Node#setAlternativeLabel(String)} and
	 *             {@link unbbayes.prs.Node#setDescription(String)}
	 */
	protected SSBNDescriptionFillerImpl(MultiEntityBayesianNetwork mebn) {
		this();
		this.mebn = mebn;

	}

	/**
	 * Public instantiation initializing fields.
	 * 
	 * @param mebn : the {@link MultiEntityBayesianNetwork} from which information
	 *             will be extracted in order to populate
	 *             {@link unbbayes.prs.Node#setAlternativeLabel(String)} and
	 *             {@link unbbayes.prs.Node#setDescription(String)}
	 * @return a new instance of {@link SSBNDescriptionFillerImpl}.
	 */
	public static ISSBNDescriptionFiller getInstance(MultiEntityBayesianNetwork mebn) {
		return new SSBNDescriptionFillerImpl(mebn);
	}

	/**
	 * @see #getMEBN()
	 */
	@Override
	public void visitNode(INode node, SSBNNode ssbnNode, SSBN ssbn) {

		if (node == null) {
			// no need to update description of null
			return;
		}

		// extract the MEBN object to use
		MultiEntityBayesianNetwork mebn = getMEBN();
		// also will retrieve the resident node
		ResidentNode resident = null;

		// try to retrieve some links from ssbn node
		if (ssbnNode != null) {
			resident = ssbnNode.getResident();
			if (mebn == null) {
				// retrieve the MEBN object if needed
				if (resident != null) {
					// retrieve the MTheory from MFrag object
					MFrag mFrag = resident.getMFrag();
					if (mFrag != null) {
						// Update reference
						mebn = mFrag.getMultiEntityBayesianNetwork();
						setMEBN(mebn);
					}
				}
			} else if (resident != null) {
				// use the resident instance from mebn
				resident = mebn.getDomainResidentNode(resident.getName());
			}
		}

		// retrieve the resident node by name, if not retrieved yet
		// also keep a parsed representation of node's name
		String[] parsed = null;
		if (ssbnNode != null) {
			parsed = extractPredicate(ssbnNode);
		} else {
			parsed = extractPredicate(node);
		}
		if (resident == null) {
			if (parsed != null && parsed.length > 0) {
				// 1st element in array is the name of the predicate
				resident = mebn.getDomainResidentNode(parsed[0]);
			}
		}

		if (resident == null) {
			Debug.println(getClass(),
					"Could not retrieve resident node of " + node + ". Description will not be filled.");
			return;
		}
		if (parsed == null || parsed.length <= 0) {
			throw new IllegalArgumentException(
					"Could not parse node name " + node + ". Description will not be filled.");
		}

		// append alternative labels
		StringBuilder builder = new StringBuilder();

		// append the resident's label
		String stringToAppend = resident.getAlternativeLabel();
		if (stringToAppend == null || stringToAppend.trim().isEmpty()) {
			stringToAppend = resident.getName();
		}
		builder.append(stringToAppend);

		if (parsed.length > 1) {
			// append the arguments labels
			builder.append(" (");

			for (int indexInParsedName = 1; indexInParsedName < parsed.length; indexInParsedName++) {
				// check if we can retrieve the entity instance
				ObjectEntityInstance inst = mebn.getObjectEntityContainer()
						.getEntityInstanceByName(parsed[indexInParsedName]);
				if (inst != null) {
					// use the label of the instance
					stringToAppend = inst.getLabel();
					if (stringToAppend == null || stringToAppend.trim().isEmpty()) {
						// try to append the label of the entity
						stringToAppend = inst.getInstanceOf().getLabel();
						if (stringToAppend == null || stringToAppend.trim().isEmpty()) {
							// no short label found. Just append the name...
							stringToAppend = inst.getName();
						}
					}
					builder.append(stringToAppend);
				} else {
					// try the label of the OV
					// this will return null if index is invalid
					OrdinaryVariable ov = resident.getOrdinaryVariableByIndex(indexInParsedName - 1);
					if (ov != null) {
						stringToAppend = ov.getAlternativeLabel();
						if (stringToAppend == null || stringToAppend.trim().isEmpty()) {
							// try to append the short label of the entity
							ObjectEntity entity = mebn.getObjectEntityContainer()
									.getObjectEntityByType(ov.getValueType());
							if (entity != null) {
								stringToAppend = entity.getLabel();
							}
							if (stringToAppend == null || stringToAppend.trim().isEmpty()) {
								stringToAppend = ov.getName();
							}
						}
						builder.append(stringToAppend);
					} else {
						// ov not found. Just use argument as-is
						Debug.println(getClass(),
								"Instance or OV " + parsed[indexInParsedName] + " was not found. Using it as literal.");
						builder.append(parsed[indexInParsedName]);
					}
				}
				// split arguments
				if (indexInParsedName + 1 < parsed.length) {
					// there are other arguments
					builder.append(", ");
				}
			}

			builder.append(")");

		} // end of if (parsed.length > 1) to append labels

		if (node instanceof Node) {
			((Node) node).setAlternativeLabel(builder.toString());
		}

		// append description
		builder = new StringBuilder();

		// append the resident's description
		stringToAppend = resident.getDescription();
		if (stringToAppend == null || stringToAppend.trim().isEmpty()) {
			stringToAppend = resident.getName();
		}
		builder.append(stringToAppend);

		if (parsed.length > 1) {
			// append the arguments descriptions
			builder.append(". Arguments are: ");

			for (int indexInParsedName = 1; indexInParsedName < parsed.length; indexInParsedName++) {
				// check if we can retrieve the entity instance
				ObjectEntityInstance inst = mebn.getObjectEntityContainer()
						.getEntityInstanceByName(parsed[indexInParsedName]);
				if (inst != null) {
					// use the descripton of the instance
					stringToAppend = inst.getDescription();
					if (stringToAppend == null || stringToAppend.trim().isEmpty()) {
						// try description of the entity
						stringToAppend = inst.getInstanceOf().getDescription();
						if (stringToAppend == null || stringToAppend.trim().isEmpty()) {
							// just use name...
							stringToAppend = inst.getName();
						}
					}
					builder.append(stringToAppend);
				} else {
					// try the descripton of the OV
					// this will return null if index is invalid
					OrdinaryVariable ov = resident.getOrdinaryVariableByIndex(indexInParsedName - 1);
					if (ov != null) {
						stringToAppend = ov.getDescription();
						if (stringToAppend == null || stringToAppend.trim().isEmpty()) {
							// try description of the entity
							ObjectEntity entity = mebn.getObjectEntityContainer()
									.getObjectEntityByType(ov.getValueType());
							if (entity != null) {
								stringToAppend = entity.getDescription();
							}
							if (stringToAppend == null || stringToAppend.trim().isEmpty()) {
								stringToAppend = ov.getName();
							}
						}
						builder.append(stringToAppend);
					} else {
						// ov not found. Just use argument as-is
						Debug.println(getClass(),
								"Instance or OV " + parsed[indexInParsedName] + " was not found. Using it as literal.");
						builder.append(parsed[indexInParsedName]);
					}
				}
				// split arguments
				if (indexInParsedName + 1 < parsed.length) {
					// there are other arguments
					builder.append("; ");
				}
			}

			builder.append(".");

		} // end of if (parsed.length > 1) to append description

		if (node instanceof Node) {
			// don't allow two (or more) consecutive periods.
			((Node) node).setDescription(builder.toString().replaceAll("\\.{2,}", ".").trim());
		}

	}

	/**
	 * 
	 * @param node : node where the name will be extracted.
	 * @return parses the node name in the format NAME__ARG1_ARG2_ARG3_..._ARGN and
	 *         returns {NAME, ARG1, ARG2, ARG3, ..., ARGN}.
	 */
	protected String[] extractPredicate(INode node) {
		if (node == null) {
			return null;
		}

		if (node instanceof SSBNNode) {
			// SSBNNode is pre-parsed
			String predicateName = ((SSBNNode) node).getResident().getName();
			Collection<OVInstance> arguments = ((SSBNNode) node).getArguments();
			// fill the return array
			String[] ret = new String[1 + arguments.size()];
			// first element is the predicate name
			ret[0] = predicateName;
			int retIndex = 1;
			for (OVInstance ovinst : arguments) {
				// other elements are the argument
				ret[retIndex] = ovinst.getEntity().getInstanceName();
				retIndex++;
			}
			return ret;
		}

		String name = node.getName();
		// check name format
		if (name == null || !name.matches("^[_a-zA-Z]\\w*__[_a-zA-Z]\\w*$")) {
			throw new IllegalArgumentException(node + " has an invalid name.");
		}

		// name can be SSBN format (NAME__ARG1_ARG2_ARG3_..._ARGN)
		// or BN format (just name).
		if (name.matches("^[_a-zA-Z]\\w*__[_a-zA-Z]\\w*$")) {
			// parse SSBN format NAME__ARG1_ARG2_ARG3_..._ARGN
			// the name of the predicate
			String predicateName = name.substring(0, name.indexOf("__"));
			// the arguments without "_"
			String[] args = name.substring(name.indexOf("__") + 2).split("_+");
			// fill the return array
			String[] ret = new String[1 + args.length];
			// first element is the predicate name
			ret[0] = predicateName;
			for (int i = 0; i < args.length; i++) {
				// other elements are the argument
				ret[i + 1] = args[i];
			}
			return ret;
		}

		// just return the name
		String[] ret = new String[1];
		ret[0] = name;
		return ret;

	}

	/**
	 * @return the {@link MultiEntityBayesianNetwork} from which information will be
	 *         extracted in order to populate
	 *         {@link unbbayes.prs.Node#setAlternativeLabel(String)} and
	 *         {@link unbbayes.prs.Node#setDescription(String)}
	 * @see #visitNode(INode, SSBNNode, SSBN, KnowledgeBase)
	 */
	public MultiEntityBayesianNetwork getMEBN() {
		return mebn;
	}

	/**
	 * @param mebn : the {@link MultiEntityBayesianNetwork} from which information
	 *             will be extracted in order to populate
	 *             {@link unbbayes.prs.Node#setAlternativeLabel(String)} and
	 *             {@link unbbayes.prs.Node#setDescription(String)}
	 * @see #visitNode(INode, SSBNNode, SSBN, KnowledgeBase)
	 */
	public void setMEBN(MultiEntityBayesianNetwork mebn) {
		this.mebn = mebn;
	}

}
