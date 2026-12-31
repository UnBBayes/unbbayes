/**
 * 
 */
package unbbayes.prs.mebn;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLOntology;

import unbbayes.io.mebn.owlapi.IOWLAPIStorageImplementorDecorator;

/**
 * This is a MEBN containing a map from MEBN elements (e.g. resident nodes, input nodes,
 * object entities) to the IRI of its correspondent OWL objects.
 * This is useful if MEBN elements should retain what was its original OWL Objects.
 * {@link unbbayes.io.mebn.owlapi.OWLAPICompatiblePROWLIO} will fill the values
 * of {@link #getIriMap()}.
 * The "definesUncertaintyOf" property (the one that associates
 * a resident node to an OWL property) of the PR-OWL2 definition will be implemented
 * by {@link #getDefineUncertaintyOfMap()}
 * @author Shou Matsumoto
 *
 */
public class IRIAwareMultiEntityBayesianNetwork extends
		MultiEntityBayesianNetwork implements unbbayes.prs.mebn.OwlLinkedNetwork {

	/** The property with what a knowledge base wrote into the model's ontology: a set of {@link OWLAxiom}. */
	private static final String KNOWLEDGE_BASE_AXIOMS = IRIAwareMultiEntityBayesianNetwork.class.getName() + ".knowledgeBaseAxioms";
	
	private Map<Object, IRI> iriMap = new HashMap<Object, IRI>();
	
	/** By the node itself: nodes with the same name are equal, and a renamed node has another hash, so that a HashMap lost its link (#2217). */
	private Map<ResidentNode, IRI> defineProbabilityOfMap = new IdentityHashMap<ResidentNode, IRI>();

	private Map<Argument, Collection<IRI>> isSubjectOfMap = new HashMap<Argument, Collection<IRI>>();
	private Map<Argument, Collection<IRI>> isObjectInMap = new HashMap<Argument, Collection<IRI>>();
	
	/**
	 * The default constructor is not private in order to allow inheritance
	 * @param name
	 */
	protected IRIAwareMultiEntityBayesianNetwork(String name) {
		super(name);
	}
	
	/**
	 * Default constructor method initializing fields
	 * @param name
	 * @return
	 */
	public static MultiEntityBayesianNetwork getInstance(String name) {
		return new IRIAwareMultiEntityBayesianNetwork(name);
	}

	/**
	 * The OWL property of each node, how its arguments fit, what the ontology imports, and what it says, which Protégé's tab can
	 * change: without this, UnBBayes would close the window without a question after only one of these was changed (#2217, #3842).
	 * A MEBN before 1.25.0 doesn't ask for it.
	 * <p>
	 * What a knowledge base wrote isn't in it, because a query adds its findings to the ontology, and those are no change of the
	 * model: see {@link #noteKnowledgeBaseAxioms(MultiEntityBayesianNetwork, OWLOntology, Collection)}.
	 */
	protected Object getFormatContent() {
		return formatContent(this);
	}

	/** Lets a model of another kind, which has just been put in an ontology, tell its links and definitions as {@link #getFormatContent()} does. */
	public static void tellFormatContent(final MultiEntityBayesianNetwork mebn) {
		if (!(mebn instanceof IRIAwareMultiEntityBayesianNetwork)) {
			// the property's name as text: a MEBN before 1.25.0 doesn't have the constant
			mebn.addProperty("unbbayes.prs.mebn.MultiEntityBayesianNetwork.formatContent", (Supplier<Object>) () -> formatContent(mebn));
		}
	}

	private static Object formatContent(MultiEntityBayesianNetwork mebn) {
		Map<String, Object> content = new HashMap<String, Object>();
		for (MFrag mfrag : mebn.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				content.put("property/" + node.getName(), getDefineUncertaintyFromMEBN(mebn, node));
				for (Argument argument : node.getArgumentList()) {
					String key = "/" + node.getName() + "/" + argument.getArgNumber();
					content.put("subject" + key, copy(getIsSubjectFromMEBN(mebn, argument)));
					content.put("object" + key, copy(getIsObjectFromMEBN(mebn, argument)));
				}
			}
		}
		if (mebn.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator) {
			OWLOntology ontology = ((IOWLAPIStorageImplementorDecorator) mebn.getStorageImplementor()).getAdaptee();
			if (ontology != null) {
				content.put("imports", new HashSet<Object>(ontology.getImportsDeclarations()));
				Set<OWLAxiom> axioms = new HashSet<OWLAxiom>(ontology.getAxioms());
				Object written = mebn.getProperty(KNOWLEDGE_BASE_AXIOMS);
				if (written instanceof Set) {
					((Set<?>) written).forEach(axioms::remove);
				}
				content.put("axioms", axioms);
			}
		}
		return content;
	}

	/**
	 * A knowledge base calls it just before it writes to an ontology, so that its findings don't count as an unsaved change (#3842).
	 *
	 * @param mebn the knowledge base's model; may be null
	 * @param ontology where the axioms go; nothing is noted if it isn't the model's own, such as one with findings only
	 * @param axioms what will be written; those that the ontology has already aren't noted, because they are the user's
	 */
	@SuppressWarnings("unchecked")
	public static void noteKnowledgeBaseAxioms(MultiEntityBayesianNetwork mebn, OWLOntology ontology, Collection<? extends OWLAxiom> axioms) {
		if (mebn == null || !(mebn.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator)
				|| ((IOWLAPIStorageImplementorDecorator) mebn.getStorageImplementor()).getAdaptee() != ontology) {
			return;
		}
		Set<OWLAxiom> written = (Set<OWLAxiom>) mebn.getProperty(KNOWLEDGE_BASE_AXIOMS);
		if (written == null) {
			written = new HashSet<OWLAxiom>();
			mebn.addProperty(KNOWLEDGE_BASE_AXIOMS, written);
		}
		for (OWLAxiom axiom : axioms) {
			if (!ontology.containsAxiom(axiom)) {
				written.add(axiom);
			}
		}
	}

	/** @return a set of its own, because the maps' collections change; an argument that nothing is said about may have none or an empty one */
	private static Collection<IRI> copy(Collection<IRI> some) {
		return some == null ? new HashSet<IRI>() : new HashSet<IRI>(some);
	}

//	/* (non-Javadoc)
//	 * @see unbbayes.prs.mebn.MultiEntityBayesianNetwork#getStorageImplementor()
//	 */
//	public IOWLAPIStorageImplementorDecorator getStorageImplementor() {
//		return (IOWLAPIStorageImplementorDecorator)super.getStorageImplementor();
//	}

	/**
	 * @return the iriMap
	 */
	public Map<Object, IRI> getIriMap() {
		return iriMap;
	}

	/**
	 * @param iriMap the iriMap to set
	 */
	public void setIriMap(Map<Object, IRI> iriMap) {
		this.iriMap = iriMap;
	}
	
	/**
	 * This is an adaptor to add a key-value to {@link #getIriMap()} if mebn is a {@link IRIAwareMultiEntityBayesianNetwork}
	 * @param mebn
	 * @param key
	 * @param value
	 * @deprecated static method calls should be avoided
	 */
	public static void addIRIToMEBN(MultiEntityBayesianNetwork mebn, Object key, IRI value) {
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			if (((IRIAwareMultiEntityBayesianNetwork)mebn).getIriMap() == null) {
				((IRIAwareMultiEntityBayesianNetwork)mebn).setIriMap(new HashMap<Object, IRI>());
			}
			((IRIAwareMultiEntityBayesianNetwork)mebn).getIriMap().put(key, value);
		}
	}
	
	/**
	 * This is an adaptor to obtain a value from {@link #getIriMap()} if mebn is a {@link IRIAwareMultiEntityBayesianNetwork}
	 * @param mebn
	 * @param key
	 * @return value
	 * @deprecated static method calls should be avoided
	 */
	public static IRI getIRIFromMEBN(MultiEntityBayesianNetwork mebn, Object key) {
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			if (((IRIAwareMultiEntityBayesianNetwork)mebn).getIriMap() != null) {
				return ((IRIAwareMultiEntityBayesianNetwork)mebn).getIriMap().get(key);
			}
		}
		return null;
	}
	
	/**
	 * A model of another kind, such as a new one that was saved as PR-OWL 2, can't keep links to OWL properties. It has a model of this
	 * class as a property, only to keep them.
	 * @return the model that keeps the links of mebn: itself if it can; null if it has none yet, unless create is true
	 */
	private static MultiEntityBayesianNetwork linksOf(MultiEntityBayesianNetwork mebn, boolean create) {
		if (mebn == null || mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			return mebn;
		}
		String name = IRIAwareMultiEntityBayesianNetwork.class.getName() + "#links";
		if (create && mebn.getProperty(name) == null) {
			mebn.addProperty(name, new IRIAwareMultiEntityBayesianNetwork(mebn.getName()));
		}
		return (MultiEntityBayesianNetwork) mebn.getProperty(name);
	}

	/**
	 * This is an adaptor to add a key-value to {@link #getDefineUncertaintyOfMap()} if mebn is a {@link IRIAwareMultiEntityBayesianNetwork}.
	 * The "definesUncertaintyOf" property (the one that associates  
	 * a resident node to an OWL property) of the PR-OWL2 definition will be implemented
	 * by this map.
	 * @param mebn
	 * @param key
	 * @param value
	 * @deprecated static methods are deprecated
	 */
	public static void addDefineUncertaintyToMEBN(MultiEntityBayesianNetwork mebn, ResidentNode key, IRI value) {
		mebn = linksOf(mebn, true);
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			if (((IRIAwareMultiEntityBayesianNetwork)mebn).getDefineUncertaintyOfMap() == null) {
				((IRIAwareMultiEntityBayesianNetwork)mebn).setDefineUncertaintyOfMap(new IdentityHashMap<ResidentNode, IRI>());
			}
			((IRIAwareMultiEntityBayesianNetwork)mebn).getDefineUncertaintyOfMap().put(key, value);
		}
	}
	
	/**
	 * This is an adaptor to add a key-value to {@link #getIsSubjectOfMap()} if mebn is a {@link IRIAwareMultiEntityBayesianNetwork}.
	 * The "isSubjectOf" property (the one that maps an argument to the domain of an OWL property) of the PR-OWL2 definition will be implemented
	 * by this map.
	 * @param mebn : the {@link MultiEntityBayesianNetwork} we are working with. If it is a {@link IRIAwareMultiEntityBayesianNetwork},
	 * then {@link IRIAwareMultiEntityBayesianNetwork#getIsSubjectOfMap()} will be referenced.
	 * @param key  : argument in {@link ResidentNode#getArgumentList()}
	 * @param value : IRI of an OWL property referenced by isSubjectOf (with a symbolic link)
	 * @deprecated static methods are deprecated
	 */
	public static void addSubjectToMEBN(MultiEntityBayesianNetwork mebn, Argument key, IRI value) {
		mebn = linksOf(mebn, true);
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			Map<Argument, Collection<IRI>> map =((IRIAwareMultiEntityBayesianNetwork)mebn).getIsSubjectOfMap();
			if (map == null) {
				map = new HashMap<Argument, Collection<IRI>>();
			}
			Collection<IRI> iris = map.get(key);
			if (iris == null) {
				iris = new HashSet<IRI>();
			}
			iris.add(value);
			// we are explicitly putting values to map again because we want to make sure that map is up to date (there could be maps returning copies in get(key) instead of references)
			map.put(key, iris);
			((IRIAwareMultiEntityBayesianNetwork)mebn).setIsSubjectOfMap(map);
		}
	}
	
	/**
	 * This is an adaptor to add a key-value to {@link #getIsObjectInMap()} if mebn is a {@link IRIAwareMultiEntityBayesianNetwork}.
	 * The "isObjectIn" property (the one that maps an argument to the range of an OWL property) of the PR-OWL2 definition will be implemented
	 * by this map.
	 * @param mebn
	 * @param key
	 * @param value
	 * @deprecated static methods are deprecated
	 */
	public static void addObjectToMEBN(MultiEntityBayesianNetwork mebn, Argument key, IRI value) {
		mebn = linksOf(mebn, true);
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			Map<Argument, Collection<IRI>> map =((IRIAwareMultiEntityBayesianNetwork)mebn).getIsObjectInMap();
			if (map == null) {
				map = new HashMap<Argument, Collection<IRI>>();
			}
			Collection<IRI> iris = map.get(key);
			if (iris == null) {
				iris = new HashSet<IRI>();
			}
			iris.add(value);
			// we are explicitly putting values to map again because we want to make sure that map is up to date (there could be maps returning copies in get(key) instead of references)
			map.put(key, iris);
			((IRIAwareMultiEntityBayesianNetwork)mebn).setIsObjectInMap(map);
		}
	}
	
	
	/**
	 * This method clears the content of {@link #getIsObjectInMap()} if mebn is an instance of
	 * {@link IRIAwareMultiEntityBayesianNetwork}. If {@link #getIsObjectInMap()} == null, it will
	 * be initialized.
	 * @param mebn
	 * @param key : key to clear mapping. If set to null, all keys will be cleared.
	 * @deprecated static methods are deprecated
	 */
	public static void clearObjectMappingOfMEBN(MultiEntityBayesianNetwork mebn, Argument key) {
		mebn = linksOf(mebn, true);
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			if (((IRIAwareMultiEntityBayesianNetwork)mebn).getIsObjectInMap() != null) {
				if (key == null) {
					((IRIAwareMultiEntityBayesianNetwork)mebn).getIsObjectInMap().clear();
				} else {
					((IRIAwareMultiEntityBayesianNetwork)mebn).getIsObjectInMap().remove(key);
				}
			} else {
				// initialize
				((IRIAwareMultiEntityBayesianNetwork)mebn).setIsObjectInMap(new HashMap<Argument, Collection<IRI>>());
			}
		}
	}
	
	/**
	 * This method clears the content of {@link #getIsSubjectOfMap()} if mebn is an instance of
	 * {@link IRIAwareMultiEntityBayesianNetwork}. If {@link #getIsSubjectOfMap()} == null, it will
	 * be initialized.
	 * @param mebn
	 * @param key : key to clear mapping. If set to null, all keys will be cleared.
	 * @deprecated static methods are deprecated
	 */
	public static void clearSubjectMappingOfMEBN(MultiEntityBayesianNetwork mebn, Argument key) {
		mebn = linksOf(mebn, true);
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			if (((IRIAwareMultiEntityBayesianNetwork)mebn).getIsSubjectOfMap() != null) {
				if (key == null) {
					((IRIAwareMultiEntityBayesianNetwork)mebn).getIsSubjectOfMap().clear();
				} else {
					((IRIAwareMultiEntityBayesianNetwork)mebn).getIsSubjectOfMap().remove(key);
				}
			} else {
				// initialize
				((IRIAwareMultiEntityBayesianNetwork)mebn).setIsSubjectOfMap(new HashMap<Argument, Collection<IRI>>());
			}
		}
	}
	
	/**
	 * This is an adaptor to obtain a value from {@link #getIriMap()} if mebn is a {@link IRIAwareMultiEntityBayesianNetwork}
	 * @param mebn
	 * @param key
	 * @return value
	 * @deprecated static methods are deprecated
	 */
	public static IRI getDefineUncertaintyFromMEBN(MultiEntityBayesianNetwork mebn, Object key) {
		mebn = linksOf(mebn, false);
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			if (((IRIAwareMultiEntityBayesianNetwork)mebn).getDefineUncertaintyOfMap() != null) {
				return ((IRIAwareMultiEntityBayesianNetwork)mebn).getDefineUncertaintyOfMap().get(key);
			}
		}
		return null;
	}
	
	/**
	 * This is an adaptor to obtain a value from {@link #getIsSubjectOfMap()} if mebn is a {@link IRIAwareMultiEntityBayesianNetwork}
	 * @param mebn
	 * @param key 
	 * @return value
	 * @deprecated static methods are deprecated
	 */
	public static Collection<IRI> getIsSubjectFromMEBN(MultiEntityBayesianNetwork mebn, Argument key) {
		mebn = linksOf(mebn, false);
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			if (((IRIAwareMultiEntityBayesianNetwork)mebn).getIsSubjectOfMap() != null) {
				return ((IRIAwareMultiEntityBayesianNetwork)mebn).getIsSubjectOfMap().get(key);
			}
		}
		return null;
	}
	
	/**
	 * This is an adaptor to obtain a value from {@link #getIsObjectInMap()} if mebn is a {@link IRIAwareMultiEntityBayesianNetwork}
	 * @param mebn
	 * @param key 
	 * @return value
	 * @deprecated static methods are deprecated
	 */
	public static Collection<IRI> getIsObjectFromMEBN(MultiEntityBayesianNetwork mebn, Argument key) {
		mebn = linksOf(mebn, false);
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			if (((IRIAwareMultiEntityBayesianNetwork)mebn).getIsObjectInMap() != null) {
				return ((IRIAwareMultiEntityBayesianNetwork)mebn).getIsObjectInMap().get(key);
			}
		}
		return null;
	}

	/**
	 * The "definesUncertaintyOf" property (the one that associates  
	 * a resident node to an OWL property) of the PR-OWL2 definition will be implemented
	 * by this map.
	 * @return the defineProbabilityOfMap
	 */
	public Map<ResidentNode, IRI> getDefineUncertaintyOfMap() {
		return defineProbabilityOfMap;
	}

	/**
	 * The "definesUncertaintyOf" property (the one that associates  
	 * a resident node to an OWL property) of the PR-OWL2 definition will be implemented
	 * by this map.
	 * @param defineProbabilityOfMap the defineProbabilityOfMap to set
	 */
	public void setDefineUncertaintyOfMap(
			Map<ResidentNode, IRI> defineProbabilityOfMap) {
		this.defineProbabilityOfMap = defineProbabilityOfMap;
	}

	/**
	 * @return the isObjectInMap
	 */
	public Map<Argument, Collection<IRI>> getIsObjectInMap() {
		return isObjectInMap;
	}

	/**
	 * @param isObjectInMap the isObjectInMap to set
	 */
	public void setIsObjectInMap(Map<Argument, Collection<IRI>> isObjectInMap) {
		this.isObjectInMap = isObjectInMap;
	}

	/**
	 * @return the isSubjectOfMap
	 */
	public Map<Argument, Collection<IRI>> getIsSubjectOfMap() {
		return isSubjectOfMap;
	}

	/**
	 * @param isSubjectOfMap the isSubjectOfMap to set
	 */
	public void setIsSubjectOfMap(Map<Argument, Collection<IRI>> isSubjectOfMap) {
		this.isSubjectOfMap = isSubjectOfMap;
	}
	
	

}
