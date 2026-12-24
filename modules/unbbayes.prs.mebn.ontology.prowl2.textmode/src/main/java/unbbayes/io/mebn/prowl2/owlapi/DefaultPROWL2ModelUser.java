package unbbayes.io.mebn.prowl2.owlapi;

import java.util.Collection;
import java.util.HashSet;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLEntity;
import org.semanticweb.owlapi.model.OWLLiteral;
import org.semanticweb.owlapi.model.OWLObject;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.PrefixManager;
import org.semanticweb.owlapi.util.DefaultPrefixManager;
import org.semanticweb.owlapi.vocab.Namespaces;

import unbbayes.util.Debug;


/**
 * This is a default implementation of {@link IPROWL2ModelUser}
 * @author Shou Matsumoto
 *
 */
public class DefaultPROWL2ModelUser implements IPROWL2ModelUser {

	private String prowlOntologyNamespaceURI = PROWL2_NAMESPACEURI;
	

	private Collection<OWLClassExpression> nonPROWLClassesCache = new HashSet<OWLClassExpression>();
	
	/**
	 * The default constructor is visible to subclasses so that inheritance is allowed
	 * @deprecated use {@link #getInstance()} instead
	 */
	protected DefaultPROWL2ModelUser() {
		// TODO Auto-generated constructor stub
	}
	
	/**
	 * This is the default method for construction
	 * @return
	 */
	public static IPROWL2ModelUser getInstance() {
		return new DefaultPROWL2ModelUser();
	}

	/* (non-Javadoc)
	 * @see unbbayes.io.mebn.prowl2.IPROWL2ModelUser#getOntologyPrefixManager(org.semanticweb.owlapi.model.OWLOntology)
	 */
	public PrefixManager getOntologyPrefixManager(OWLOntology ontology) {
		// use PR-OWL prefix if no ontology was specified
		if (ontology == null) {
			try {
				// extract the PR-OWL ontology namespaces with '#'
				String defaultPrefix = this.getProwlOntologyNamespaceURI();
				if (defaultPrefix != null) {
					if (!defaultPrefix.endsWith("#")) {
						defaultPrefix += "#";
					}
					PrefixManager prefixManager = new DefaultPrefixManager(defaultPrefix);
					return prefixManager;
				}
			} catch (Exception e) {
				e.printStackTrace();
			}
			// use the PROWL2 default prefix manager if we could not extract manager and ontology == null
			return PROWL2_DEFAULTPREFIXMANAGER;
		} else {
			// read prefix from ontology
			try {
				String defaultPrefix = ontology.getOntologyID().getDefaultDocumentIRI().get().toString();
				if (!defaultPrefix.endsWith("#")) {
					defaultPrefix += "#";
				}
				PrefixManager prefixManager = new DefaultPrefixManager(defaultPrefix);
				return prefixManager;
			} catch (Throwable e) {
				Debug.println(getClass(), "Failed to extract IRI from ontology " + ontology + ". Returning null. Reason: " + e.getMessage());
			}
		}
		
		
		// could not extract prefixes at all...
		return null;
	}

	/**
	 * This is the String representing a URI of the PR-OWL definition ontology.
	 * The default value is {@link IPROWL2ModelUser#PROWL2_NAMESPACEURI}.
	 * @return the prowlOntologyNamespaceURI
	 */
	public String getProwlOntologyNamespaceURI() {
		return prowlOntologyNamespaceURI;
	}

	/**
	 * This is the String representing a URI of the PR-OWL definition ontology.
	 * The default value is {@link IPROWL2ModelUser#PROWL2_NAMESPACEURI}.
	 * @param prowlOntologyNamespaceURI the prowlOntologyNamespaceURI to set
	 */
	public void setProwlOntologyNamespaceURI(String prowlOntologyNamespaceURI) {
		this.prowlOntologyNamespaceURI = prowlOntologyNamespaceURI;
	}

	/**
	 * @return the short form of the IRI, with the digits at its start: OWL API gives abc for #1abc, because XML allows no digit
	 * at the start of a name (#3502). {@link ManchesterOWLExpressionParserFacade} finds an entity by the same name.
	 */
	static String shortName(IRI iri) {
		String text = iri.toString();
		int start = text.lastIndexOf('#') + 1;
		if (start > 0 && start < text.length() && Character.isDigit(text.charAt(start))) {
			return text.substring(start);
		}
		return iri.getShortForm();
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.io.mebn.prowl2.IPROWL2ModelUser#extractName(org.semanticweb.owlapi.model.OWLObject)
	 */
	public String extractName(OWLObject owlObject) {
		// assertions
		if (owlObject == null) {
			return null;	// if none was specified, use the ontology ID
		}
		// if this entity has an ID, extract what is after '#'
		if (owlObject instanceof OWLEntity) {
//			if (owlObject.isTopEntity()) {
//				// It seems like "Thing" (without namespace) is not supported anymore by manchester owl.
//				return "owl:Thing";
//			}
			// consider that the name is the fragment portion of IRI
			String name = shortName(((OWLEntity)owlObject).getIRI());
			if (name == null) {
				Debug.println(getClass(), "No short form found for entity " + owlObject);
				// consider that the name is the portion of IRI without the "start" portion
				name = ((OWLEntity)owlObject).getIRI().toString().substring(((OWLEntity)owlObject).getIRI().getNamespace().length());
				Debug.println(getClass(), "Using the \"remaining\" (suffix after namespace): " + name);
				if (name.trim().isEmpty() || name.contains("#") || name.contains("/")) {
					// the IRI without the "start" portion has unexpected format, so try the next approach
					Debug.println(getClass(), "Failed to remove namespace from " + owlObject + ". Remaining was: " + name + ", namespace was " + ((OWLEntity)owlObject).getIRI().getNamespace());
					name = null;
				}
			}
			if (name == null) {
				Debug.println(getClass(), "No delimiter found for entity " + owlObject + ". Using full IRI instead.");
				// default: simply call toString
				name = ((OWLEntity)owlObject).toStringID();
			}

			if (((OWLEntity) owlObject).getIRI().getNamespace().equals(Namespaces.RDF.getPrefixIRI())) {
				// if this is under the RDF namespace, explicitly use the "rdf" prefix.
				return Namespaces.RDF.getPrefixName() + ":" + name;
			}

			return name;
		}
		
		// check if it is literal
		if (owlObject instanceof OWLLiteral) {
			
			// parse the value if its type is known
			if ( ((OWLLiteral)owlObject).isBoolean() ) {
				return String.valueOf(((OWLLiteral)owlObject).parseBoolean());
			} else if ( ((OWLLiteral)owlObject).isInteger() ) {
				return String.valueOf(((OWLLiteral)owlObject).parseInteger());
			} else if ( ((OWLLiteral)owlObject).isFloat() ) {
				return String.valueOf(((OWLLiteral)owlObject).parseFloat());
			} else if ( ((OWLLiteral)owlObject).isDouble() ) {
				return String.valueOf(((OWLLiteral)owlObject).parseDouble());
			} 
			
			// this is an unknown literal, then return the literal
			return String.valueOf(((OWLLiteral)owlObject).getLiteral());
		}
		
		if (owlObject instanceof OWLOntology) {
			// extract the file name of the ontology (without the .owl extension)
			String name = null;
			try {
				name = ((OWLOntology)owlObject).getOntologyID().getDefaultDocumentIRI().get().toString();
				name = name.substring(name.lastIndexOf("/")+1, ((name.lastIndexOf(".") < 0)?name.length():name.lastIndexOf(".")));
			} catch (Exception e) {
				Debug.println(getClass(), "Failed to extract name of ontology " + owlObject + ". Using Ontology ID instead. Reason: " + e.getMessage());
			}
			if (name == null) {
				return ((OWLEntity)owlObject).toStringID();
			}
			return name;
		}
		return owlObject.toString();
	}
	
//	/**
//	 * @see unbbayes.io.mebn.prowl2.IPROWL2ModelUser#getNonPROWLClasses(org.semanticweb.owlapi.model.OWLOntology)
//	 * @see #getNonPROWLClassesCache() : this is a cache of this method (it contains the last returned value). If
//	 * this value is set to non-null, this method will just return {@link #getNonPROWLClassesCache()}
//	 */
//	public Collection<OWLClassExpression> getNonPROWLClasses(OWLOntology ontology) {
//		// TODO this method is only removing PR-OWL1 classes. Start removing PR-OWL2 classes as well
//		
//		// use cache.
//		if (this.getNonPROWLClassesCache() != null && !this.getNonPROWLClassesCache().isEmpty()) {
//			return this.getNonPROWLClassesCache();
//		}
//		
//		// the cache is clear. Reload classes 
//		Collection<OWLClassExpression> ret = new HashSet<OWLClassExpression>();
//		
//		try {
//			// TODO find out a class expression that queries owl:Thing - <PR-OWL classes> (Note: Thing and not(<PR-OWL classes>) returns nothing, because the "not" operation seems to have special meaning)
//			
//			// add all subclasses of thing
//			ret.addAll(this.getOWLSubclasses(ontology.getOWLOntologyManager().getOWLDataFactory().getOWLThing(), ontology));
//			
//			// use PR-OWL namespace (prefix)
//			PrefixManager prefixManager = this.getOntologyPrefixManager(null);
//			
//			// remove PR-OWL 1 elements (we are removing here because we do not know how to query Thing and not(<PR-OWL classes>) in open-world assumption)
//			// TODO find out a way to query Thing and not(<PR-OWL classes>) in open-world assumption
//			
//			// remove ArgRelationship
//			OWLClass classToRemove = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(PROWLModelUser.ARGUMENT_RELATIONSHIP, prefixManager);
//			ret.remove(classToRemove);
//			ret.removeAll(this.getOWLSubclasses(classToRemove, ontology));
//			
//			// remove BuiltInRV
//			classToRemove = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(PROWLModelUser.BUILTIN_RV, prefixManager);
//			ret.remove(classToRemove);
//			ret.removeAll(this.getOWLSubclasses(classToRemove, ontology));
//			
//			// remove CondRelationship
//			classToRemove = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(CONDRELATIONSHIP, prefixManager);
//			ret.remove(classToRemove);
//			ret.removeAll(this.getOWLSubclasses(classToRemove, ontology));
//			
//			// remove Entity
//			classToRemove = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass("Entity", prefixManager);
//			ret.remove(classToRemove);
//			ret.removeAll(this.getOWLSubclasses(classToRemove, ontology));
//			
//			// remove Exemplar
//			classToRemove = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(EXEMPLAR, prefixManager);
//			ret.remove(classToRemove);
//			ret.removeAll(this.getOWLSubclasses(classToRemove, ontology));
//			
//			// remove MFrag
//			classToRemove = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(MFRAG, prefixManager);
//			ret.remove(classToRemove);
//			ret.removeAll(this.getOWLSubclasses(classToRemove, ontology));
//			
//			// remove MTheory
//			classToRemove = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(IPROWL2ModelUser.MTHEORY, prefixManager);
//			ret.remove(classToRemove);
//			ret.removeAll(this.getOWLSubclasses(classToRemove, ontology));
//			
//			// remove Node
//			classToRemove = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(NODE, prefixManager);
//			ret.remove(classToRemove);
//			ret.removeAll(this.getOWLSubclasses(classToRemove, ontology));
//			
//			// remove OVariable
//			classToRemove = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(PROWLModelUser.ORDINARY_VARIABLE, prefixManager);
//			ret.remove(classToRemove);
//			ret.removeAll(this.getOWLSubclasses(classToRemove, ontology));
////			classToRemove = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(IPROWL2ModelUser.ORDINARYVARIABLE, prefixManager);
////			ret.remove(classToRemove);
////			ret.removeAll(this.getOWLSubclasses(classToRemove, ontology));
//			
//			// remove ProbAssign
//			classToRemove = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(PROBABILITYASSIGNMENT, prefixManager);
//			ret.remove(classToRemove);
//			ret.removeAll(this.getOWLSubclasses(classToRemove, ontology));
//			
//			// remove ProbDist
//			classToRemove = ontology.getOWLOntologyManager().getOWLDataFactory().getOWLClass(PROBABILITYDISTRIBUTION, prefixManager);
//			ret.remove(classToRemove);
//			ret.removeAll(this.getOWLSubclasses(classToRemove, ontology));
//			
//		} catch (Throwable t) {
//			t.printStackTrace();
//		}
//		
//		// update cache
//		this.setNonPROWLClassesCache(ret);
//		
//		return ret;
//	}
//	
//	/**
//	 * Obtains the asserted subclasses of a particular class expression
//	 * @param owlClassExpression
//	 * @param ontology
//	 * @return
//	 */
//	protected Set<OWLClassExpression> getOWLSubclasses(OWLClassExpression owlClassExpression, OWLOntology ontology) {
//		Set<OWLClassExpression> ret = new HashSet<OWLClassExpression>();
//		
//		
//		if (owlClassExpression instanceof OWLClass) {
//			// if expression is exactly an OWL class, use this method
//			try{
//				ret.addAll(owlClassExpression.asOWLClass().getSubClasses(ontology));
//			} catch (Exception e) {
//				e.printStackTrace();
//			}
//		} else {
//			// expression is a complex expression. use another method
//			try{
//				ret.addAll( (Set)owlClassExpression.getClassesInSignature());
//			} catch (Exception e) {
//				e.printStackTrace();
//			}
//		}
//		
//		try {
//			// remove the nothing from returned subclasses
//			ret.remove(ontology.getOWLOntologyManager().getOWLDataFactory().getOWLNothing());
////			ret.remove(ontology.getOWLOntologyManager().getOWLDataFactory().getOWLThing());
//		} catch (Exception e) {
//			// TODO: handle exception
//		}
//		
//		return ret;
//	}

	/**
	 * @return the nonPROWLClassesCache
	 */
	public Collection<OWLClassExpression> getNonPROWLClassesCache() {
		return nonPROWLClassesCache;
	}

	/**
	 * @param nonPROWLClassesCache the nonPROWLClassesCache to set
	 */
	public void setNonPROWLClassesCache(
			Collection<OWLClassExpression> nonPROWLClassesCache) {
		this.nonPROWLClassesCache = nonPROWLClassesCache;
	}
}
