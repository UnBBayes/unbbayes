package unbbayes.prs.mebn.prowl2;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import javax.annotation.Nonnull;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLOntology;

import unbbayes.io.mebn.prowl2.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

/**
 * This is a MEBN containing a map from MEBN elements (e.g. resident nodes, input nodes,
 * object entities) to the IRI of its correspondent OWL objects.
 * This is useful if MEBN elements should retain what was its original OWL Objects.
 * {@link unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWLIO} will fill the values
 * of {@link #getIriMap()}.
 * The "definesUncertaintyOf" property (the one that associates
 * a resident node to an OWL property) of the PR-OWL2 definition will be implemented
 * by {@link #getDefineUncertaintyOfMap()}
 * @author Shou Matsumoto
 *
 */
public class IRIAwareMultiEntityBayesianNetwork extends
		MultiEntityBayesianNetwork implements unbbayes.prs.mebn.OwlLinkedNetwork {
	
	/**
	 * Name to be appended to property of {@link MultiEntityBayesianNetwork#getProperties()}
	 * if handling the property "definesUncertaintyOf"
	 * @see #getDefineUncertaintyFromMEBN(MultiEntityBayesianNetwork, Object)
	 */
	public static final String DEFINES_UNCERTAINTY_OF_MAPPING_PROPERTY = "definesUncertaintyOf";
	
	/**
	 * Name to be appended to property of {@link MultiEntityBayesianNetwork#getProperties()}
	 * if handling the property "isSubjectOf"
	 * @see #addSubjectToMEBN(MultiEntityBayesianNetwork, Argument, IRI)
	 */
	public static final String IS_SUBJECT_OF_MAPPING_PROPERTY = "isSubjectOf";
	/**
	 * Name to be appended to property of {@link MultiEntityBayesianNetwork#getProperties()}
	 * if handling the property "isObjectIn"
	 * @see #addObjectToMEBN(MultiEntityBayesianNetwork, Argument, IRI)
	 */
	public static final String IS_OBJECT_IN_MAPPING_PROPERTY = "isObjectIn";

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
	 * The OWL property of each node, how its arguments fit, and what the ontology imports: without this, UnBBayes would close
	 * the window without a question after only one of these was changed (#2217). A MEBN before 1.25.0 doesn't ask for it.
	 */
	protected Object getFormatContent() {
		return formatContent(this);
	}

	/** Lets a model of another kind, which has just been put in an ontology, tell its links and imports as {@link #getFormatContent()} does. */
	public static void tellFormatContent(MultiEntityBayesianNetwork mebn) {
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
				content.put("imports", ontology.importsDeclarations().collect(Collectors.toSet()));
			}
		}
		return content;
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
	 */
	public static void addIRIToMEBN(@Nonnull MultiEntityBayesianNetwork mebn, Object key, IRI value) {
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			if (((IRIAwareMultiEntityBayesianNetwork)mebn).getIriMap() == null) {
				((IRIAwareMultiEntityBayesianNetwork)mebn).setIriMap(new HashMap<Object, IRI>());
			}
			((IRIAwareMultiEntityBayesianNetwork)mebn).getIriMap().put(key, value);
		} else {
			// store as generic property if this is not a compatible IRIAwareMultiEntityBayesianNetwork
			mebn.addProperty(IRIAwareMultiEntityBayesianNetwork.class.getName() + "#" + key.toString(), value);
		}
	}
	
	/**
	 * This is an adaptor to obtain a value from {@link #getIriMap()} if mebn is a {@link IRIAwareMultiEntityBayesianNetwork}
	 * @param mebn
	 * @param key
	 * @return value
	 */
	public static IRI getIRIFromMEBN(@Nonnull MultiEntityBayesianNetwork mebn, Object key) {
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			if (((IRIAwareMultiEntityBayesianNetwork)mebn).getIriMap() != null) {
				return ((IRIAwareMultiEntityBayesianNetwork)mebn).getIriMap().get(key);
			}
		}
		// return from generic property if it's not a compatible type
		return (IRI) mebn.getProperty(IRIAwareMultiEntityBayesianNetwork.class.getName() + "#" + key.toString());
	}
	
	/**
	 * This is an adaptor to add a key-value to {@link #getDefineUncertaintyOfMap()} if mebn is a {@link IRIAwareMultiEntityBayesianNetwork}.
	 * The "definesUncertaintyOf" property (the one that associates  
	 * a resident node to an OWL property) of the PR-OWL2 definition will be implemented
	 * by this map.
	 * @param mebn
	 * @param key
	 * @param value
	 */
	public static void addDefineUncertaintyToMEBN(@Nonnull MultiEntityBayesianNetwork mebn, ResidentNode key, IRI value) {
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			if (((IRIAwareMultiEntityBayesianNetwork)mebn).getDefineUncertaintyOfMap() == null) {
				((IRIAwareMultiEntityBayesianNetwork)mebn).setDefineUncertaintyOfMap(new IdentityHashMap<ResidentNode, IRI>());
			}
			((IRIAwareMultiEntityBayesianNetwork)mebn).getDefineUncertaintyOfMap().put(key, value);
		} else {
			// add to generic properties if not a compatible type
			Map<ResidentNode, IRI> map = defineUncertaintyFromProperties(mebn);
			if (map == null) {
				map = new IdentityHashMap<ResidentNode, IRI>(); // by the node itself, as in this class
				mebn.addProperty(IRIAwareMultiEntityBayesianNetwork.class.getName() + "#" + DEFINES_UNCERTAINTY_OF_MAPPING_PROPERTY, map);
			}
			map.put(key, value);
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
	 */
	@SuppressWarnings("unchecked")
	public static void addSubjectToMEBN(@Nonnull MultiEntityBayesianNetwork mebn, Argument key, IRI value) {
		Map<Argument, Collection<IRI>> map = null;
		
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			map = ((IRIAwareMultiEntityBayesianNetwork)mebn).getIsSubjectOfMap();
		} else {
			// extract from general properties
			Object propertyValue = mebn.getProperty(IRIAwareMultiEntityBayesianNetwork.class.getName() + "#" + IS_SUBJECT_OF_MAPPING_PROPERTY);
			if (propertyValue instanceof Map<?, ?>) {
				map = (Map<Argument, Collection<IRI>>) propertyValue;
			}
		}
		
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
		
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			((IRIAwareMultiEntityBayesianNetwork)mebn).setIsSubjectOfMap(map);
		} else {
			// store to general properties
			mebn.addProperty(IRIAwareMultiEntityBayesianNetwork.class.getName() + "#" + IS_SUBJECT_OF_MAPPING_PROPERTY, map);
		}
		
	}
	
	/**
	 * This is an adaptor to add a key-value to {@link #getIsObjectInMap()} if mebn is a {@link IRIAwareMultiEntityBayesianNetwork}.
	 * The "isObjectIn" property (the one that maps an argument to the range of an OWL property) of the PR-OWL2 definition will be implemented
	 * by this map.
	 * @param mebn
	 * @param key
	 * @param value
	 */
	@SuppressWarnings("unchecked")
	public static void addObjectToMEBN(@Nonnull MultiEntityBayesianNetwork mebn, Argument key, IRI value) {
		
		Map<Argument, Collection<IRI>> map = null;
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			map = ((IRIAwareMultiEntityBayesianNetwork)mebn).getIsObjectInMap();
		} else {
			// extract from general properties
			Object propertyValue = mebn.getProperty(IRIAwareMultiEntityBayesianNetwork.class.getName() + "#" + IS_OBJECT_IN_MAPPING_PROPERTY);
			if (propertyValue instanceof Map<?, ?>) {
				map = (Map<Argument, Collection<IRI>>) propertyValue;
			}
		}
		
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
		
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			((IRIAwareMultiEntityBayesianNetwork)mebn).setIsObjectInMap(map);
		} else {
			// store to general properties
			mebn.addProperty(IRIAwareMultiEntityBayesianNetwork.class.getName() + "#" + IS_OBJECT_IN_MAPPING_PROPERTY, map);
		}
	}
	
	
	/**
	 * This method clears the content of {@link #getIsObjectInMap()} if mebn is an instance of
	 * {@link IRIAwareMultiEntityBayesianNetwork}. If {@link #getIsObjectInMap()} == null, it will
	 * be initialized.
	 * @param mebn
	 * @param key : key to clear mapping. If set to null, all keys will be cleared.
	 */
	@SuppressWarnings("unchecked")
	public static void clearObjectMappingOfMEBN(@Nonnull MultiEntityBayesianNetwork mebn, Argument key) {
		Map<Argument, Collection<IRI>> mapping = null;
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			mapping = ((IRIAwareMultiEntityBayesianNetwork)mebn).getIsObjectInMap();
		} else {
			// from general properties 
			mapping = (Map<Argument, Collection<IRI>>) mebn.getProperty(IRIAwareMultiEntityBayesianNetwork.class.getName() + "#" + IS_OBJECT_IN_MAPPING_PROPERTY);
		}
		if (mapping != null) {
			if (key == null) {
				mapping.clear();
			} else {
				mapping.remove(key);
			}
		} else {
			// initialize
			if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
				((IRIAwareMultiEntityBayesianNetwork)mebn).setIsObjectInMap(new HashMap<Argument, Collection<IRI>>());
			} else {
				// from general properties 
				mebn.addProperty(IRIAwareMultiEntityBayesianNetwork.class.getName() + "#" + IS_OBJECT_IN_MAPPING_PROPERTY, new HashMap<Argument, Collection<IRI>>() );
			}
		}
		
	}
	
	/**
	 * This method clears the content of {@link #getIsSubjectOfMap()} if mebn is an instance of
	 * {@link IRIAwareMultiEntityBayesianNetwork}. If {@link #getIsSubjectOfMap()} == null, it will
	 * be initialized.
	 * @param mebn
	 * @param key : key to clear mapping. If set to null, all keys will be cleared.
	 */
	@SuppressWarnings("unchecked")
	public static void clearSubjectMappingOfMEBN(@Nonnull MultiEntityBayesianNetwork mebn, Argument key) {
		Map<Argument, Collection<IRI>> mapping = null;
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			mapping = ((IRIAwareMultiEntityBayesianNetwork)mebn).getIsSubjectOfMap();
		} else {
			// from general properties 
			mapping = (Map<Argument, Collection<IRI>>) mebn.getProperty(IRIAwareMultiEntityBayesianNetwork.class.getName() + "#" + IS_SUBJECT_OF_MAPPING_PROPERTY);
		}
		if (mapping != null) {
			if (key == null) {
				mapping.clear();
			} else {
				mapping.remove(key);
			}
		} else {
			// initialize
			if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
				((IRIAwareMultiEntityBayesianNetwork)mebn).setIsSubjectOfMap(new HashMap<Argument, Collection<IRI>>());
			} else {
				// from general properties 
				mebn.addProperty(IRIAwareMultiEntityBayesianNetwork.class.getName() + "#" + IS_SUBJECT_OF_MAPPING_PROPERTY, new HashMap<Argument, Collection<IRI>>() );
			}
		}
		
	}
	
	/**
	 * This is an adaptor to obtain a value from {@link #getIriMap()} if mebn is a {@link IRIAwareMultiEntityBayesianNetwork}
	 * @param mebn
	 * @param resident
	 * @return value
	 */
	public static IRI getDefineUncertaintyFromMEBN(@Nonnull MultiEntityBayesianNetwork mebn, Object resident) {
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			if (((IRIAwareMultiEntityBayesianNetwork)mebn).getDefineUncertaintyOfMap() != null) {
				return ((IRIAwareMultiEntityBayesianNetwork)mebn).getDefineUncertaintyOfMap().get(resident);
			}
		} 

		// from the generic properties if not a compatible type
		Map<ResidentNode, IRI> map = defineUncertaintyFromProperties(mebn);
		return map == null ? null : map.get(resident);
	}

	/** @return the links of a model that isn't of this class, such as a new one that was saved as PR-OWL 2; null if it has none yet */
	@SuppressWarnings("unchecked")
	private static Map<ResidentNode, IRI> defineUncertaintyFromProperties(MultiEntityBayesianNetwork mebn) {
		return (Map<ResidentNode, IRI>) mebn.getProperty(IRIAwareMultiEntityBayesianNetwork.class.getName() + "#"
				+ DEFINES_UNCERTAINTY_OF_MAPPING_PROPERTY);
	}
	
	/**
	 * This is an adaptor to obtain a value from {@link #getIsSubjectOfMap()} if mebn is a {@link IRIAwareMultiEntityBayesianNetwork}
	 * @param mebn
	 * @param key 
	 * @return value
	 */
	@SuppressWarnings("unchecked")
	public static Collection<IRI> getIsSubjectFromMEBN(@Nonnull MultiEntityBayesianNetwork mebn, Argument key) {
		
		Map<Argument, Collection<IRI>> map = null;
		
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			map = ((IRIAwareMultiEntityBayesianNetwork)mebn).getIsSubjectOfMap();
		} else {
			// use general properties
			map = (Map<Argument, Collection<IRI>>) mebn.getProperty(IRIAwareMultiEntityBayesianNetwork.class.getName() + "#" + IS_SUBJECT_OF_MAPPING_PROPERTY);
		}
		
		if (map != null) {
			return map.get(key);
		}
		
		return null;
	}
	
	/**
	 * This is an adaptor to obtain a value from {@link #getIsObjectInMap()} if mebn is a {@link IRIAwareMultiEntityBayesianNetwork}
	 * @param mebn
	 * @param key 
	 * @return value
	 */
	@SuppressWarnings("unchecked")
	public static Collection<IRI> getIsObjectFromMEBN(@Nonnull MultiEntityBayesianNetwork mebn, Argument key) {

		Map<Argument, Collection<IRI>> map = null;
		
		if (mebn instanceof IRIAwareMultiEntityBayesianNetwork) {
			map = ((IRIAwareMultiEntityBayesianNetwork)mebn).getIsObjectInMap();
		} else {
			// use general properties
			map = (Map<Argument, Collection<IRI>>) mebn.getProperty(IRIAwareMultiEntityBayesianNetwork.class.getName() + "#" + IS_OBJECT_IN_MAPPING_PROPERTY);
		}
		
		if (map != null) {
			return map.get(key);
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
	 * @param defineProbabilityOfMap the defineProbabilityOfMap to set. It should find a node by the node itself, as an
	 *        {@link IdentityHashMap} does: the name of a node changes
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
