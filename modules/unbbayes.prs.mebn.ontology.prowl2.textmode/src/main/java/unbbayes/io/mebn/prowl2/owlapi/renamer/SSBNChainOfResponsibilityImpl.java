package unbbayes.io.mebn.prowl2.owlapi.renamer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLLiteral;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObjectPropertyExpression;
import org.semanticweb.owlapi.model.parameters.Imports;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.io.mebn.SaverPrOwlIO;
import unbbayes.io.mebn.prowl2.owlapi.DefaultPROWL2ModelUser;
import unbbayes.io.mebn.prowl2.owlapi.IPROWL2ModelUser;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPIStorageImplementorDecorator;
import unbbayes.prs.INode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.compiler.ICompiler;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.ssbn.ContextFatherSSBNNode;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNNode;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;
import unbbayes.util.Debug;

/**
 * Default implementation of {@link ISSBNNodeChainOfResponsibility}
 * 
 * @author cardialfly
 */
public class SSBNChainOfResponsibilityImpl
		implements ISSBNNodeChainOfResponsibilityFactory, ISSBNNodeChainOfResponsibility {

	private List<ISSBNNodeCommand> chain = new ArrayList<ISSBNNodeCommand>();

	private IPROWL2ModelUser nameExtractor = DefaultPROWL2ModelUser.getInstance();

	private boolean isMultipleCommandSupported = false;

	private String nameMappingIRI = "http://www.pr-owl.org/misc/name_map.owl#NameMapping";

	private String hasAliasResidentNodeIRI = "http://www.pr-owl.org/misc/name_map.owl#hasAliasResidentNode";

	private String hasAliasArgumentClassIRI = "http://www.pr-owl.org/misc/name_map.owl#hasAliasArgumentClass";

	private String hasAliasArgumentNameMatchIRI = "http://www.pr-owl.org/misc/name_map.owl#hasAliasArgumentNameMatch";

	private String hasAliasArgumentNumberIRI = "http://www.pr-owl.org/misc/name_map.owl#hasAliasArgumentNumber";

	private String replaceNameFromIRI = "http://www.pr-owl.org/misc/name_map.owl#replaceNameFrom";

	private String replaceNameToIRI = "http://www.pr-owl.org/misc/name_map.owl#replaceNameTo";

	private String replaceArgumentToIRI = "http://www.pr-owl.org/misc/name_map.owl#replaceArgumentTo";

	private String replaceStateFromIRI = "http://www.pr-owl.org/misc/name_map.owl#replaceStateFrom";

	private String replaceStateToIRI = "http://www.pr-owl.org/misc/name_map.owl#replaceStateTo";

	private String ssbnNodeIRI = "http://www.pr-owl.org/misc/name_map.owl#ssbnNodeIRI";

	private String hasAliasNestedTranslationIRI = "http://www.pr-owl.org/misc/name_map.owl#hasAliasNestedTranslation";

	private String hasNextTranslationIRI = "http://www.pr-owl.org/misc/name_map.owl#hasNextTranslation";

	/**
	 * Default constructor is kept protected to allow inheritance, but not public to
	 * avoid direct access.
	 * 
	 * @deprecated use {@link #getInstance()} instead.
	 */
	protected SSBNChainOfResponsibilityImpl() {
	}

	/**
	 * Default constructor method
	 * 
	 * @return new instance of {@link SSBNChainOfResponsibilityImpl}
	 */
	public static ISSBNNodeChainOfResponsibilityFactory getInstance() {
		return new SSBNChainOfResponsibilityImpl();
	}

	/**
	 * Default constructor method initializing fields
	 * 
	 * @param chain to be executed in {@link #runChainOfResponsibility(SSBN)}
	 * @return new instance of {@link SSBNChainOfResponsibilityImpl}
	 * @see #getChain()
	 * @see #setChain(List)
	 */
	public static ISSBNNodeChainOfResponsibility getInstance(List<ISSBNNodeCommand> chain) {
		SSBNChainOfResponsibilityImpl ret = new SSBNChainOfResponsibilityImpl();
		if (chain == null) {
			chain = new ArrayList<>();
		}
		ret.setChain(chain);
		return ret;
	}

	@Override
	public ISSBNNodeChainOfResponsibility getInstance(MultiEntityBayesianNetwork mebn) {
		return getInstance(loadChainFromMEBN(mebn));
	}

	/**
	 * Loads the chain of responsibility from MEBN object (technically, from the
	 * ontology associated with the MEBN object.
	 * 
	 * @param mebn : object to be used to access the ontology
	 * @return : chain of commands in a format that can be executed in
	 *         {@link #runChainOfResponsibility(SSBN)} after setting the chain at
	 *         {@link #setChain(List)}.
	 */
	public List<ISSBNNodeCommand> loadChainFromMEBN(MultiEntityBayesianNetwork mebn) {

		// extract ontology
		if (mebn.getStorageImplementor() != null
				&& mebn.getStorageImplementor() instanceof OWLAPIStorageImplementorDecorator) {
			OWLAPIStorageImplementorDecorator decorator = (OWLAPIStorageImplementorDecorator) mebn
					.getStorageImplementor();
			OWLReasoner reasoner = decorator.getOWLReasoner();

			// extract the class to look for mappings
			OWLClass mappingClass = decorator.getAdaptee().getOWLOntologyManager().getOWLDataFactory()
					.getOWLClass(getNameMappingIRI());
			// only search for individuals if class exists
			if (decorator.getAdaptee().containsClassInSignature(mappingClass.getIRI(), Imports.INCLUDED)) {

				List<ISSBNNodeCommand> chain = new ArrayList<>();
				reasoner.getInstances(mappingClass, false).entities().forEach(
						// create command with parent = null (individuals of NameMapping are the root)
						nameMappingInd -> chain.add(createNodeRenamerFromIndividual(reasoner, nameMappingInd, null)));

				return chain;
			}
		}

		// if reached this line, then could not find mapping class.
		Debug.println(getClass(), "Could not load node name mapping rules from ontology.");

		// initialize chain of responsibility with non-null list
		List<ISSBNNodeCommand> chain = new ArrayList<>();
		return chain;
	}

	/**
	 * @param reasoner
	 * @param currentIndividual
	 * @param parent            : the parent in the hierarchy/sequence. Set this to
	 *                          null to indicate this is a root command.
	 * @return a {@link ISSBNNodeCommand} created from the information provided in
	 *         the owl individual
	 */
	public ISSBNNodeCommand createNodeRenamerFromIndividual(OWLReasoner reasoner, OWLNamedIndividual currentIndividual,
			ISSBNNodeCommand parent) {

		// extract these components, which describe conditions to fulfill
		String residentNodeName = null, argClassName = null, argNameMatch = null;
		int argNum = -1;

		// the resident node to consider
		residentNodeName = getAliasOWLObjectName(reasoner, currentIndividual, getHasAliasResidentNodeIRI());
		if (residentNodeName != null && residentNodeName.startsWith(SaverPrOwlIO.RESIDENT_NAME_PREFIX)) {
			// remove prefix if name has prefix
			try {
				residentNodeName = residentNodeName.substring(SaverPrOwlIO.RESIDENT_NAME_PREFIX.length());
			} catch (Exception e) {
				// ignore, because we can still try the original name
				Debug.println(getClass(),
						"Ignoring prefix of individuals of domain resident nodes in ontology. Resulting name is: "
								+ residentNodeName,
						e);
			}
		}

		// the argument class to consider
		argClassName = getAliasLiteralName(reasoner, currentIndividual, getHasAliasArgumentClassIRI());
		// use the name, instead of IRI
		if (argClassName != null && !argClassName.trim().isEmpty()) {
			try {
				IRI iri = IRI.create(argClassName);
				argClassName = iri.getFragment();
			} catch (Exception e) {
				Debug.println(getClass(), "Could not extract IRI of argument's class: " + argClassName
						+ ". Mapping individual was " + currentIndividual, e);
			}
		}

		// the argument name to consider
		argNameMatch = getAliasLiteralName(reasoner, currentIndividual, getHasAliasArgumentNameMatchIRI());

		// the argument number to consider
		try {
			argNum = Integer.parseInt(getAliasLiteralName(reasoner, currentIndividual, getHasAliasArgumentNumberIRI()));
		} catch (Exception e) {
			Debug.println(getClass(),
					"<" + getHasAliasArgumentNumberIRI() + "> was not extracted from individual " + currentIndividual);
		}

		// now, load the following elements, which are translation rules (defines what
		// the command should do)
		String replaceNameFrom = null, replaceNameTo = null, replaceArgTo = null, replaceStateFrom = null,
				replaceStateTo = null, nodeIRI = null;

		// substrings matching with this regex will be substituted
		replaceNameFrom = getAliasLiteralName(reasoner, currentIndividual, getReplaceNameFromIRI());

		// substrings matching with above regex will be substituted with this value
		replaceNameTo = getAliasLiteralName(reasoner, currentIndividual, getReplaceNameToIRI());

		// Argument matching with condition will be substituted with this
		replaceArgTo = getAliasLiteralName(reasoner, currentIndividual, getReplaceArgumentToIRI());

		// State with name matching with this regex will be substituted
		replaceStateFrom = getAliasLiteralName(reasoner, currentIndividual, getReplaceStateFromIRI());

		// Matching state will be substituted with this value
		replaceStateTo = getAliasLiteralName(reasoner, currentIndividual, getReplaceStateToIRI());

		// This IRI will be set for SSBN node matching with conditions
		nodeIRI = getAliasLiteralName(reasoner, currentIndividual, getSsbnNodeIRI());

		// generate the current command without specifying next/children
		NestedNodeRenamer currentRenamer = new NestedNodeRenamer((NestedNodeRenamer) parent, null, null,
				residentNodeName, argNum, argClassName, argNameMatch, replaceNameFrom, replaceNameTo, replaceArgTo,
				replaceStateFrom, replaceStateTo, nodeIRI);

		// The children (nested commands)
		final Collection<NestedNodeRenamer> children = new ArrayList<NestedNodeRenamer>();
		// the property to use to obtain the children
		OWLObjectPropertyExpression property = reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory()
				.getOWLObjectProperty(getHasAliasNestedTranslationIRI());

		// recursively generate children
		reasoner.getObjectPropertyValues(currentIndividual, property).entities().forEach(childInd -> children
				.add((NestedNodeRenamer) createNodeRenamerFromIndividual(reasoner, childInd, currentRenamer)));

		// the next command in the sequence
		NestedNodeRenamer next = null;

		// Property for the next command
		property = reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory()
				.getOWLObjectProperty(getHasNextTranslationIRI());

		// Get any match
		Optional<OWLNamedIndividual> nextInd = reasoner.getObjectPropertyValues(currentIndividual, property).entities()
				.findAny();
		if (nextInd.isPresent()) {
			next = (NestedNodeRenamer) createNodeRenamerFromIndividual(reasoner, nextInd.get(), currentRenamer);
		}

		// connect current command with the children/next
		currentRenamer.setChildren(children);
		currentRenamer.setNext(next);

		return currentRenamer;

	}

	/**
	 * Extracts name of class of argument from the provided individual
	 * 
	 * @param reasoner
	 * @param nodeAliasComponent : individual to check
	 * @param propertyName
	 * @return :
	 */
	protected String getAliasLiteralName(OWLReasoner reasoner, OWLNamedIndividual nodeAliasComponent,
			String propertyName) {

		// the property to consider
		OWLDataProperty property = reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory()
				.getOWLDataProperty(propertyName);

		// query ontology
		Set<OWLLiteral> literals = reasoner.getDataPropertyValues(nodeAliasComponent, property);
		if (literals != null && !literals.isEmpty()) {
			// return 1st match
			return literals.iterator().next().getLiteral();
		}

		return null;
	}

	/**
	 * Extracts name of class of argument from the provided individual
	 * 
	 * @param reasoner
	 * @param domainInd   : individual to check
	 * @param propertyIRI
	 * @return
	 */
	protected String getAliasOWLObjectName(OWLReasoner reasoner, OWLNamedIndividual domainInd, String propertyIRI) {

		// the property to consider
		OWLObjectPropertyExpression property = reasoner.getRootOntology().getOWLOntologyManager().getOWLDataFactory()
				.getOWLObjectProperty(propertyIRI);

		// the individual to consider
		Optional<OWLNamedIndividual> ind = reasoner.getObjectPropertyValues(domainInd, property).entities().findAny();

		if (ind.isPresent()) {
			// extract the name
			return getNameExtractor().extractName(ind.get());
		}

		return null;
	}

	@Override
	public void runChainOfResponsibility(SSBN ssbn) {
		// basic assertions
		if (ssbn == null) {
			Debug.println(getClass(), "Invoked " + getClass() + " with a null SSBN. Ignoring...");
			return;
		}
		if (ssbn.getSsbnNodeList() == null || ssbn.getSsbnNodeList().isEmpty()) {
			Debug.println(getClass(), "Invoked " + getClass() + " with an SSBN with no nodes. Ignoring...");
			return;
		}

		// extract the MEBN instance
		MultiEntityBayesianNetwork mebn = null;
		try {
			mebn = ssbn.getSsbnNodeList().get(0).getResident().getMFrag().getMultiEntityBayesianNetwork();
		} catch (RuntimeException e) {
			throw new RuntimeException("Failed to extract MEBN object from SSBN " + ssbn.getNetwork(), e);
		}
		if (mebn == null) {
			throw new RuntimeException("Failed to extract MEBN object from SSBN " + ssbn.getNetwork());
		}

		// iterate on copy of list, because ssbn may be modified during iteration.
		for (SSBNNode ssbnNode : new ArrayList<SSBNNode>(ssbn.getSsbnNodeList())) {
			// chain of responsibility
			for (ISSBNNodeCommand renamer : getChain()) {
				renamer.init(mebn, ssbn);
				if (renamer.isCompatible(ssbnNode)) {
					renamer.run(ssbnNode);
					if (!isMultipleCommandSupported()) {
						break;
					}
				}
			} // end of iteration on chain
		} // end of iteration on nodes

	}

	@Override
	public boolean add(ISSBNNodeCommand cmd) {
		if (getChain().contains(cmd)) {
			Debug.println(getClass(), "Attempted to re-insert " + cmd);
			return false;
		}
		return getChain().add(cmd);
	}

	@Override
	public boolean remove(ISSBNNodeCommand cmd) {
		return getChain().remove(cmd);
	}

	@Override
	public void clear() {
		getChain().clear();
	}

	/**
	 * @return the chain to be executed in {@link #runChainOfResponsibility(SSBN)}
	 */
	public List<ISSBNNodeCommand> getChain() {
		return chain;
	}

	/**
	 * @param chain : the chain to be executed in
	 *              {@link #runChainOfResponsibility(SSBN)}
	 */
	public void setChain(List<ISSBNNodeCommand> chain) {
		this.chain = chain;
	}

	@Override
	public String toString() {
		List<ISSBNNodeCommand> chain = getChain();
		if (chain == null) {
			return super.toString();
		}
		return chain.toString();
	}

	/**
	 * @return the object to be used to extract names of individuals.
	 */
	public IPROWL2ModelUser getNameExtractor() {
		return nameExtractor;
	}

	/**
	 * @param nameExtractor : the object to be used to extract names of individuals.
	 */
	public void setNameExtractor(IPROWL2ModelUser nameExtractor) {
		this.nameExtractor = nameExtractor;
	}

	/**
	 * @return the nameMappingIRI
	 */
	public String getNameMappingIRI() {
		return nameMappingIRI;
	}

	/**
	 * @param nameMappingIRI the nameMappingIRI to set
	 */
	public void setNameMappingIRI(String nameMappingIRI) {
		this.nameMappingIRI = nameMappingIRI;
	}

	/**
	 * @return the hasAliasResidentNode
	 */
	public String getHasAliasResidentNodeIRI() {
		return hasAliasResidentNodeIRI;
	}

	/**
	 * @param hasAliasResidentNode the hasAliasResidentNode to set
	 */
	public void setHasAliasResidentNodeIRI(String hasAliasResidentNode) {
		this.hasAliasResidentNodeIRI = hasAliasResidentNode;
	}

	/**
	 * @return the hasAliasArgumentClassIRI
	 */
	public String getHasAliasArgumentClassIRI() {
		return hasAliasArgumentClassIRI;
	}

	/**
	 * @param hasAliasArgumentClassIRI the hasAliasArgumentClassIRI to set
	 */
	public void setHasAliasArgumentClassIRI(String hasAliasArgumentClassIRI) {
		this.hasAliasArgumentClassIRI = hasAliasArgumentClassIRI;
	}

	/**
	 * @return the hasAliasArgumentNameMatchIRI
	 */
	public String getHasAliasArgumentNameMatchIRI() {
		return hasAliasArgumentNameMatchIRI;
	}

	/**
	 * @param hasAliasArgumentNameMatchIRI the hasAliasArgumentNameMatchIRI to set
	 */
	public void setHasAliasArgumentNameMatchIRI(String hasAliasArgumentNameMatchIRI) {
		this.hasAliasArgumentNameMatchIRI = hasAliasArgumentNameMatchIRI;
	}

	/**
	 * @return the hasAliasArgumentNumberIRI
	 */
	public String getHasAliasArgumentNumberIRI() {
		return hasAliasArgumentNumberIRI;
	}

	/**
	 * @param hasAliasArgumentNumberIRI the hasAliasArgumentNumberIRI to set
	 */
	public void setHasAliasArgumentNumberIRI(String hasAliasArgumentNumberIRI) {
		this.hasAliasArgumentNumberIRI = hasAliasArgumentNumberIRI;
	}

//	/**
//	 * @return the hasAliasTranslationIRI
//	 */
//	public String getHasAliasTranslationIRI() {
//		return hasAliasTranslationIRI;
//	}
//
//	/**
//	 * @param hasAliasTranslationIRI the hasAliasTranslationIRI to set
//	 */
//	public void setHasAliasTranslationIRI(String hasAliasTranslationIRI) {
//		this.hasAliasTranslationIRI = hasAliasTranslationIRI;
//	}

	/**
	 * @return if true, then {@link #runChainOfResponsibility(SSBN)} will still keep
	 *         executing after the 1st compatible command is found and executed.
	 */
	public boolean isMultipleCommandSupported() {
		return isMultipleCommandSupported;
	}

	/**
	 * @param isMultipleCommandSupported : if true, then
	 *                                   {@link #runChainOfResponsibility(SSBN)}
	 *                                   will still keep executing after the 1st
	 *                                   compatible command is found and executed.
	 */
	public void setMultipleCommandSupported(boolean isMultipleCommandSupported) {
		this.isMultipleCommandSupported = isMultipleCommandSupported;
	}

	/**
	 * @return the replaceNameFromIRI
	 */
	public String getReplaceNameFromIRI() {
		return replaceNameFromIRI;
	}

	/**
	 * @param replaceNameFromIRI the replaceNameFromIRI to set
	 */
	public void setReplaceNameFromIRI(String replaceNameFromIRI) {
		this.replaceNameFromIRI = replaceNameFromIRI;
	}

	/**
	 * @return the replaceNameToIRI
	 */
	public String getReplaceNameToIRI() {
		return replaceNameToIRI;
	}

	/**
	 * @param replaceNameToIRI the replaceNameToIRI to set
	 */
	public void setReplaceNameToIRI(String replaceNameToIRI) {
		this.replaceNameToIRI = replaceNameToIRI;
	}

	/**
	 * @return the replaceArgumentToIRI
	 */
	public String getReplaceArgumentToIRI() {
		return replaceArgumentToIRI;
	}

	/**
	 * @param replaceArgumentToIRI the replaceArgumentToIRI to set
	 */
	public void setReplaceArgumentToIRI(String replaceArgumentToIRI) {
		this.replaceArgumentToIRI = replaceArgumentToIRI;
	}

	/**
	 * @return the replaceStateFromIRI
	 */
	public String getReplaceStateFromIRI() {
		return replaceStateFromIRI;
	}

	/**
	 * @param replaceStateFromIRI the replaceStateFromIRI to set
	 */
	public void setReplaceStateFromIRI(String replaceStateFromIRI) {
		this.replaceStateFromIRI = replaceStateFromIRI;
	}

	/**
	 * @return the replaceStateToIRI
	 */
	public String getReplaceStateToIRI() {
		return replaceStateToIRI;
	}

	/**
	 * @param replaceStateToIRI the replaceStateToIRI to set
	 */
	public void setReplaceStateToIRI(String replaceStateToIRI) {
		this.replaceStateToIRI = replaceStateToIRI;
	}

	/**
	 * @return the ssbnNodeIRI
	 */
	public String getSsbnNodeIRI() {
		return ssbnNodeIRI;
	}

	/**
	 * @param ssbnNodeIRI the ssbnNodeIRI to set
	 */
	public void setSsbnNodeIRI(String ssbnNodeIRI) {
		this.ssbnNodeIRI = ssbnNodeIRI;
	}

	/**
	 * @return the hasAliasNestedTranslationIRI
	 */
	public String getHasAliasNestedTranslationIRI() {
		return hasAliasNestedTranslationIRI;
	}

	/**
	 * @param hasAliasNestedTranslationIRI the hasAliasNestedTranslationIRI to set
	 */
	public void setHasAliasNestedTranslationIRI(String hasAliasNestedTranslationIRI) {
		this.hasAliasNestedTranslationIRI = hasAliasNestedTranslationIRI;
	}

	/**
	 * @return the hasNextTranslationIRI
	 */
	public String getHasNextTranslationIRI() {
		return hasNextTranslationIRI;
	}

	/**
	 * @param hasNextTranslationIRI the hasNextTranslationIRI to set
	 */
	public void setHasNextTranslationIRI(String hasNextTranslationIRI) {
		this.hasNextTranslationIRI = hasNextTranslationIRI;
	}

	/**
	 * Wrapper of {@link SSBNNode} which will delegate everything to
	 * {@link #getWrappedNode()} except calls to {@link SSBNNode#getResident()}.
	 * 
	 * @author Shou Matsumoto
	 *
	 */
	class SSBNResidentNodeWrapper extends SSBNNode {

		private SSBNNode wrappedNode;

		/**
		 * @param wrappedNode : node to wrap
		 * @param resident    : resident to return at {@link #getResident()}
		 */
		public SSBNResidentNodeWrapper(SSBNNode wrappedNode, ResidentNode resident) {
			super(null, resident, null);
			this.wrappedNode = wrappedNode;
		}

		/**
		 * @return
		 * @see java.lang.Object#hashCode()
		 */
		public int hashCode() {
			if (this.wrappedNode == null) {
				return super.hashCode();
			}
			return this.wrappedNode.hashCode();
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getUniqueName()
		 */
		public String getUniqueName() {
			if (this.wrappedNode == null) {
				return super.getUniqueName();
			}
			return this.wrappedNode.getUniqueName();
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getOVs()
		 */
		public Collection<OrdinaryVariable> getOVs() {
			if (this.wrappedNode == null) {
				return super.getOVs();
			}
			return this.wrappedNode.getOVs();
		}

		/**
		 * @param ov
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#hasOV(unbbayes.prs.mebn.OrdinaryVariable)
		 */
		public boolean hasOV(OrdinaryVariable ov) {
			if (this.wrappedNode == null) {
				return super.hasOV(ov);
			}
			return this.wrappedNode.hasOV(ov);
		}

		/**
		 * @param name
		 * @param isOVName
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#hasOV(java.lang.String, boolean)
		 */
		public boolean hasOV(String name, boolean isOVName) {
			if (this.wrappedNode == null) {
				return super.hasOV(name, isOVName);
			}
			return this.wrappedNode.hasOV(name, isOVName);
		}

		/**
		 * @param ovs
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#hasAllOVs(java.util.Collection)
		 */
		public boolean hasAllOVs(Collection<OrdinaryVariable> ovs) {
			if (this.wrappedNode == null) {
				return super.hasAllOVs(ovs);
			}
			return this.wrappedNode.hasAllOVs(ovs);
		}

		/**
		 * @param ovs
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#hasAllOVs(unbbayes.prs.mebn.OrdinaryVariable[])
		 */
		public boolean hasAllOVs(OrdinaryVariable... ovs) {
			if (this.wrappedNode == null) {
				return super.hasAllOVs(ovs);
			}
			return this.wrappedNode.hasAllOVs(ovs);
		}

		/**
		 * @param isOVName
		 * @param ovs
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#hasAllOVs(boolean, java.lang.String[])
		 */
		public boolean hasAllOVs(boolean isOVName, String... ovs) {
			if (this.wrappedNode == null) {
				return super.hasAllOVs(isOVName, ovs);
			}
			return this.wrappedNode.hasAllOVs(isOVName, ovs);
		}

		/**
		 * @param ov
		 * @param entityInstanceName
		 * @throws SSBNNodeGeneralException
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#addArgument(unbbayes.prs.mebn.OrdinaryVariable,
		 *      java.lang.String)
		 */
		public void addArgument(OrdinaryVariable ov, String entityInstanceName) throws SSBNNodeGeneralException {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.addArgument(ov, entityInstanceName);
		}

		/**
		 * @param ovInstance
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#addArgument(unbbayes.prs.mebn.ssbn.OVInstance)
		 */
		public void addArgument(OVInstance ovInstance) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.addArgument(ovInstance);
		}

		/**
		 * @param ov
		 * @param entityInstanceName
		 * @param pos
		 * @throws SSBNNodeGeneralException
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#addArgument(unbbayes.prs.mebn.OrdinaryVariable,
		 *      java.lang.String, int)
		 */
		public void addArgument(OrdinaryVariable ov, String entityInstanceName, int pos)
				throws SSBNNodeGeneralException {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.addArgument(ov, entityInstanceName, pos);
		}

		/**
		 * 
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#removeAllArguments()
		 */
		public void removeAllArguments() {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.removeAllArguments();
		}

		/**
		 * @param uniqueValue
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setNodeAsFinding(unbbayes.prs.mebn.entity.Entity)
		 */
		public void setNodeAsFinding(Entity uniqueValue) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setNodeAsFinding(uniqueValue);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#isFinding()
		 */
		public boolean isFinding() {
			if (this.wrappedNode == null) {
				return super.isFinding();
			}
			return this.wrappedNode.isFinding();
		}

		/**
		 * @param parent
		 * @param isCheckingParentResident
		 * @throws SSBNNodeGeneralException
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#addParent(unbbayes.prs.mebn.ssbn.SSBNNode,
		 *      boolean)
		 */
		public void addParent(SSBNNode parent, boolean isCheckingParentResident) throws SSBNNodeGeneralException {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.addParent(parent, isCheckingParentResident);
		}

		/**
		 * 
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#removeAllParents()
		 */
		public void removeAllParents() {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.removeAllParents();
		}

		/**
		 * @param isExactMatch
		 * @param ovNames
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getParentSetByStrongOV(boolean,
		 *      java.lang.String[])
		 */
		public Collection<SSBNNode> getParentSetByStrongOV(boolean isExactMatch, String... ovNames) {
			if (this.wrappedNode == null) {
				return super.getParentSetByStrongOV(isExactMatch, ovNames);
			}
			return this.wrappedNode.getParentSetByStrongOV(isExactMatch, ovNames);
		}

		/**
		 * @param isExactMatch
		 * @param setOfOV
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getParentSetByStrongOV(boolean,
		 *      java.util.Collection)
		 */
		public Collection<SSBNNode> getParentSetByStrongOV(boolean isExactMatch, Collection<OrdinaryVariable> setOfOV) {
			if (this.wrappedNode == null) {
				return super.getParentSetByStrongOV(isExactMatch, setOfOV);
			}
			return this.wrappedNode.getParentSetByStrongOV(isExactMatch, setOfOV);
		}

		/**
		 * @param isExactMatch
		 * @param setOfOV
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getParentSetByStrongOV(boolean,
		 *      unbbayes.prs.mebn.OrdinaryVariable[])
		 */
		public Collection<SSBNNode> getParentSetByStrongOV(boolean isExactMatch, OrdinaryVariable... setOfOV) {
			if (this.wrappedNode == null) {
				return super.getParentSetByStrongOV(isExactMatch, setOfOV);
			}
			return this.wrappedNode.getParentSetByStrongOV(isExactMatch, setOfOV);
		}

		/**
		 * @param strongOVs
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getParentSetByStrongOVWithWeakOVCheck(java.lang.String[])
		 */
		public List<SSBNNode> getParentSetByStrongOVWithWeakOVCheck(String... strongOVs) {
			if (this.wrappedNode == null) {
				return super.getParentSetByStrongOVWithWeakOVCheck(strongOVs);
			}
			return this.wrappedNode.getParentSetByStrongOVWithWeakOVCheck(strongOVs);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getParentsWeakOVNames()
		 */
		public Set<String> getParentsWeakOVNames() {
			if (this.wrappedNode == null) {
				return super.getParentsWeakOVNames();
			}
			return this.wrappedNode.getParentsWeakOVNames();
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getParentsInputMap()
		 */
		public Map<SSBNNode, InputNode> getParentsInputMap() {
			if (this.wrappedNode == null) {
				return super.getParentsInputMap();
			}
			return this.wrappedNode.getParentsInputMap();
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getName()
		 */
		public String getName() {
			if (this.wrappedNode == null) {
				return super.getName();
			}
			return this.wrappedNode.getName();
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getDescription()
		 */
		public String getDescription() {
			if (this.wrappedNode == null) {
				return super.getDescription();
			}
			return this.wrappedNode.getDescription();
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getActualValues()
		 */
		public Collection<Entity> getActualValues() {
			if (this.wrappedNode == null) {
				return super.getActualValues();
			}
			return this.wrappedNode.getActualValues();
		}

		/**
		 * @param actualValues
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setActualValues(java.util.Collection)
		 */
		public void setActualValues(Collection<Entity> actualValues) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setActualValues(actualValues);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getArguments()
		 */
		public Collection<OVInstance> getArguments() {
			if (this.wrappedNode == null) {
				return super.getArguments();
			}
			return this.wrappedNode.getArguments();
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getArgumentsAsList()
		 */
		public List<OVInstance> getArgumentsAsList() {
			if (this.wrappedNode == null) {
				return super.getArgumentsAsList();
			}
			return this.wrappedNode.getArgumentsAsList();
		}

		/**
		 * @param ov
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getArgumentByOrdinaryVariable(unbbayes.prs.mebn.OrdinaryVariable)
		 */
		public OVInstance getArgumentByOrdinaryVariable(OrdinaryVariable ov) {
			if (this.wrappedNode == null) {
				return super.getArgumentByOrdinaryVariable(ov);
			}
			return this.wrappedNode.getArgumentByOrdinaryVariable(ov);
		}

		/**
		 * 
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#delete()
		 */
		public void delete() {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.delete();
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getContextFatherSSBNNode()
		 */
		public ContextFatherSSBNNode getContextFatherSSBNNode() {
			if (this.wrappedNode == null) {
				return super.getContextFatherSSBNNode();
			}
			return this.wrappedNode.getContextFatherSSBNNode();
		}

		/**
		 * @param contextFatherSSBNNode
		 * @throws InvalidParentException
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setContextFatherSSBNNode(unbbayes.prs.mebn.ssbn.ContextFatherSSBNNode)
		 */
		public void setContextFatherSSBNNode(ContextFatherSSBNNode contextFatherSSBNNode)
				throws InvalidParentException {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setContextFatherSSBNNode(contextFatherSSBNNode);
		}

		/**
		 * 
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#removeContextFatherSSBNNode()
		 */
		public void removeContextFatherSSBNNode() {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.removeContextFatherSSBNNode();
		}

		/**
		 * @param arguments
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setArguments(java.util.List)
		 */
		public void setArguments(List<OVInstance> arguments) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setArguments(arguments);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#isUsingDefaultCPT()
		 */
		public boolean isUsingDefaultCPT() {
			if (this.wrappedNode == null) {
				return super.isUsingDefaultCPT();
			}
			return this.wrappedNode.isUsingDefaultCPT();
		}

		/**
		 * @param isUsingDefaultCPT
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setUsingDefaultCPT(boolean)
		 */
		public void setUsingDefaultCPT(boolean isUsingDefaultCPT) {
			super.setUsingDefaultCPT(isUsingDefaultCPT);
			if (this.wrappedNode != null) {
				this.wrappedNode.setUsingDefaultCPT(isUsingDefaultCPT);
			}
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getParents()
		 */
		public List<SSBNNode> getParents() {
			if (this.wrappedNode == null) {
				return super.getParents();
			}
			return this.wrappedNode.getParents();
		}

		/**
		 * @param parents
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setParents(java.util.List)
		 */
		public void setParents(List<SSBNNode> parents) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setParents(parents);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getProbNode()
		 */
		public ProbabilisticNode getProbNode() {
			if (this.wrappedNode == null) {
				return super.getProbNode();
			}
			return this.wrappedNode.getProbNode();
		}

		/**
		 * @param probNode
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setProbNode(unbbayes.prs.bn.ProbabilisticNode)
		 */
		public void setProbNode(ProbabilisticNode probNode) {
			super.setProbNode(probNode);
			if (this.wrappedNode != null) {
				this.wrappedNode.setProbNode(probNode);
			}
		}

		/**
		 * @return resident node provided in constructor. This is the only method which
		 *         will not delegate to {@link #getWrappedNode()}
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getResident()
		 */
		public ResidentNode getResident() {
			return super.getResident();
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getStrongOVSeparator()
		 */
		public String getStrongOVSeparator() {
			if (this.wrappedNode == null) {
				return super.getStrongOVSeparator();
			}
			return this.wrappedNode.getStrongOVSeparator();
		}

		/**
		 * @param strongOVSeparator
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setStrongOVSeparator(java.lang.String)
		 */
		public void setStrongOVSeparator(String strongOVSeparator) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setStrongOVSeparator(strongOVSeparator);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getCompiler()
		 */
		public ICompiler getCompiler() {
			if (this.wrappedNode == null) {
				return super.getCompiler();
			}
			return this.wrappedNode.getCompiler();
		}

		/**
		 * @param compiler
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setCompiler(unbbayes.prs.mebn.compiler.ICompiler)
		 */
		public void setCompiler(ICompiler compiler) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setCompiler(compiler);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getProbabilisticNetwork()
		 */
		public ProbabilisticNetwork getProbabilisticNetwork() {
			if (this.wrappedNode == null) {
				return super.getProbabilisticNetwork();
			}
			return this.wrappedNode.getProbabilisticNetwork();
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#toString()
		 */
		public String toString() {
			if (this.wrappedNode == null) {
				return super.toString();
			}
			return this.wrappedNode.toString();
		}

		/**
		 * @param obj
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#equals(java.lang.Object)
		 */
		public boolean equals(Object obj) {
			if (this.wrappedNode == null) {
				return super.equals(obj);
			}
			return this.wrappedNode.equals(obj);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#isCptAlreadyGenerated()
		 */
		public boolean isCptAlreadyGenerated() {
			if (this.wrappedNode == null) {
				return super.isCptAlreadyGenerated();
			}
			return this.wrappedNode.isCptAlreadyGenerated();
		}

		/**
		 * @param cptAlreadyGenerated
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setCptAlreadyGenerated(boolean)
		 */
		public void setCptAlreadyGenerated(boolean cptAlreadyGenerated) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setCptAlreadyGenerated(cptAlreadyGenerated);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getChildren()
		 */
		public Collection<SSBNNode> getChildren() {
			if (this.wrappedNode == null) {
				return super.getChildren();
			}
			return this.wrappedNode.getChildren();
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#isPermanent()
		 */
		public boolean isPermanent() {
			if (this.wrappedNode == null) {
				return super.isPermanent();
			}
			return this.wrappedNode.isPermanent();
		}

		/**
		 * @param permanent
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setPermanent(boolean)
		 */
		public void setPermanent(boolean permanent) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setPermanent(permanent);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getEvaluationState()
		 */
		public EvaluationSSBNNodeState getEvaluationState() {
			if (this.wrappedNode == null) {
				return super.getEvaluationState();
			}
			return this.wrappedNode.getEvaluationState();
		}

		/**
		 * @param evaluationState
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setEvaluationState(unbbayes.prs.mebn.ssbn.SSBNNode.EvaluationSSBNNodeState)
		 */
		public void setEvaluationState(EvaluationSSBNNodeState evaluationState) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setEvaluationState(evaluationState);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getValue()
		 */
		public Entity getValue() {
			if (this.wrappedNode == null) {
				return super.getValue();
			}
			return this.wrappedNode.getValue();
		}

		/**
		 * @param value
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setValue(unbbayes.prs.mebn.entity.Entity)
		 */
		public void setValue(Entity value) {
			this.wrappedNode.setValue(value);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getId()
		 */
		public int getId() {
			if (this.wrappedNode == null) {
				return super.getId();
			}
			return this.wrappedNode.getId();
		}

		/**
		 * @param id
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setId(int)
		 */
		public void setId(int id) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setId(id);
		}

		/**
		 * @param children
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setChildren(java.util.Collection)
		 */
		public void setChildren(Collection<SSBNNode> children) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setChildren(children);
		}

		/**
		 * @param listOVInstanceInputNode
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setRecursiveOVInstanceList(java.util.List)
		 */
		public void setRecursiveOVInstanceList(List<OVInstance> listOVInstanceInputNode) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setRecursiveOVInstanceList(listOVInstanceInputNode);
		}

		/**
		 * @param mFrag
		 * @param listArgumentsOfMFrag
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#addArgumentsForMFrag(unbbayes.prs.mebn.MFrag,
		 *      java.util.List)
		 */
		public void addArgumentsForMFrag(MFrag mFrag, List<OVInstance> listArgumentsOfMFrag) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.addArgumentsForMFrag(mFrag, listArgumentsOfMFrag);
		}

		/**
		 * 
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#clearArgumentsForMFrag()
		 */
		public void clearArgumentsForMFrag() {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.clearArgumentsForMFrag();
		}

		/**
		 * @param mFrag
		 * @throws MEBNException
		 * @deprecated
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#turnArgumentsForMFrag(unbbayes.prs.mebn.MFrag)
		 */
		public void turnArgumentsForMFrag(MFrag mFrag) throws MEBNException {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.turnArgumentsForMFrag(mFrag);
		}

		/**
		 * @param mFrag
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getArgumentsForMFrag(unbbayes.prs.mebn.MFrag)
		 */
		public List<OVInstance> getArgumentsForMFrag(MFrag mFrag) {
			if (this.wrappedNode == null) {
				return super.getArgumentsForMFrag(mFrag);
			}
			return this.wrappedNode.getArgumentsForMFrag(mFrag);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getArgumentsForMFragMap()
		 */
		public Map<MFrag, List<OVInstance>> getArgumentsForMFragMap() {
			if (this.wrappedNode == null) {
				return super.getArgumentsForMFragMap();
			}
			return this.wrappedNode.getArgumentsForMFragMap();
		}

		/**
		 * 
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#changeArgumentsToResidentMFrag()
		 */
		public void changeArgumentsToResidentMFrag() {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.changeArgumentsToResidentMFrag();
		}

		/**
		 * @param child
		 * @throws InvalidParentException
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#addChildNode(unbbayes.prs.INode)
		 */
		public void addChildNode(INode child) throws InvalidParentException {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.addChildNode(child);
		}

		/**
		 * @param parent
		 * @throws InvalidParentException
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#addParentNode(unbbayes.prs.INode)
		 */
		public void addParentNode(INode parent) throws InvalidParentException {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.addParentNode(parent);
		}

		/**
		 * @param state
		 * @deprecated
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#appendState(java.lang.String)
		 */
		public void appendState(String state) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.appendState(state);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getAdjacentNodes()
		 */
		public List<INode> getAdjacentNodes() {
			if (this.wrappedNode == null) {
				return super.getAdjacentNodes();
			}
			return this.wrappedNode.getAdjacentNodes();
		}

		/**
		 * @return
		 * @deprecated
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getChildNodes()
		 */
		public List<INode> getChildNodes() {
			if (this.wrappedNode == null) {
				return super.getChildNodes();
			}
			return this.wrappedNode.getChildNodes();
		}

		/**
		 * @return
		 * @deprecated
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getParentNodes()
		 */
		public List<INode> getParentNodes() {
			if (this.wrappedNode == null) {
				return super.getParentNodes();
			}
			return this.wrappedNode.getParentNodes();
		}

		/**
		 * @param index
		 * @return
		 * @deprecated
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getStateAt(int)
		 */
		public String getStateAt(int index) {
			if (this.wrappedNode == null) {
				return super.getStateAt(index);
			}
			return this.wrappedNode.getStateAt(index);
		}

		/**
		 * @return
		 * @deprecated
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getStatesSize()
		 */
		public int getStatesSize() {
			if (this.wrappedNode == null) {
				return super.getStatesSize();
			}
			return this.wrappedNode.getStatesSize();
		}

		/**
		 * @return
		 * @deprecated
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getType()
		 */
		public int getType() {
			if (this.wrappedNode == null) {
				return super.getType();
			}
			return this.wrappedNode.getType();
		}

		/**
		 * @param child
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#removeChildNode(unbbayes.prs.INode)
		 */
		public void removeChildNode(INode child) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.removeChildNode(child);
		}

		/**
		 * @deprecated
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#removeLastState()
		 */
		public void removeLastState() {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.removeLastState();
		}

		/**
		 * @param parent
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#removeParentNode(unbbayes.prs.INode)
		 */
		public void removeParentNode(INode parent) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.removeParentNode(parent);
		}

		/**
		 * @param index
		 * @deprecated
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#removeStateAt(int)
		 */
		public void removeStateAt(int index) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.removeStateAt(index);
		}

		/**
		 * @param children
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setChildNodes(java.util.List)
		 */
		public void setChildNodes(List<INode> children) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setChildNodes(children);
		}

		/**
		 * @param text
		 * @deprecated
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setDescription(java.lang.String)
		 */
		public void setDescription(String text) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setDescription(text);
		}

		/**
		 * @param name
		 * @deprecated
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setName(java.lang.String)
		 */
		public void setName(String name) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setName(name);
		}

		/**
		 * @param parents
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setParentNodes(java.util.List)
		 */
		public void setParentNodes(List<INode> parents) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setParentNodes(parents);
		}

		/**
		 * @param state
		 * @param index
		 * @deprecated
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setStateAt(java.lang.String, int)
		 */
		public void setStateAt(String state, int index) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setStateAt(state, index);
		}

		/**
		 * @param states
		 * @deprecated
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#setStates(java.util.List)
		 */
		public void setStates(List<String> states) {
			if (this.wrappedNode == null) {
				return;
			}
			this.wrappedNode.setStates(states);
		}

		/**
		 * @return
		 * @see unbbayes.prs.mebn.ssbn.SSBNNode#getCurrentlySelectedMFragByTurnArguments()
		 */
		public MFrag getCurrentlySelectedMFragByTurnArguments() {
			if (this.wrappedNode == null) {
				return super.getCurrentlySelectedMFragByTurnArguments();
			}
			return this.wrappedNode.getCurrentlySelectedMFragByTurnArguments();
		}

		/**
		 * @return the wrappedNode
		 */
		public SSBNNode getWrappedNode() {
			return wrappedNode;
		}

		/**
		 * @param wrappedNode the wrappedNode to set
		 */
		public void setWrappedNode(SSBNNode wrappedNode) {
			this.wrappedNode = wrappedNode;
		}
	}

}
