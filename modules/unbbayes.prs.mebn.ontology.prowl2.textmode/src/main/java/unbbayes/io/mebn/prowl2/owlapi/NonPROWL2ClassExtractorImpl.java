package unbbayes.io.mebn.prowl2.owlapi;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.parameters.Imports;
import org.semanticweb.owlapi.search.EntitySearcher;

import unbbayes.util.Debug;

/**
 * This is the default implementation of {@link INonPROWLClassExtractor} for
 * PR-OWL2 ontologies
 * 
 * @author Shou Matsumoto
 *
 */
public class NonPROWL2ClassExtractorImpl implements INonPROWLClassExtractor {

	private Collection<IRI> prowlOntologyNamespaceIRIs = new HashSet<IRI>();
	{
		// by default, initialize it with pr-owl.owl and pr-owl2.owl
		prowlOntologyNamespaceIRIs.add(IRI.create(IPROWL2ModelUser.OLD_PROWL_NAMESPACEURI));
		prowlOntologyNamespaceIRIs.add(IRI.create(IPROWL2ModelUser.PROWL2_NAMESPACEURI));
		for (String uri : IPROWL2ModelUser.DECISION_NAMESPACEURIS) {
			prowlOntologyNamespaceIRIs.add(IRI.create(uri));
		}
	}

	/**
	 * The default constructor is only visible for subclasses to allow inheritance.
	 * 
	 * @deprecated use {@link #getInstance()} instead
	 */
	protected NonPROWL2ClassExtractorImpl() {
	}

	/**
	 * This is the default constructor method.
	 * 
	 * @return
	 */
	public static INonPROWLClassExtractor getInstance() {
		return new NonPROWL2ClassExtractorImpl();
	}

	/**
	 * Obtains all classes that does not contain {@link IPROWL2ModelUser#PROWL2_NAMESPACEURI} in its namespace.
	 * OWL:Thing is not included.
	 */
	@Override
	public Stream<? extends OWLClassExpression> getNonPROWLClasses(OWLOntology ontology) {
		

		// extract namespaces to be ignored (prowl classes shall be ignored)
		Set<String> prowlNamespaces = getPROWLOntologyNamespaceIRIs().stream()
				.map(iri -> iri.toString())	// pr-owl shall be compared against namespace of entities
				.map(iri -> ( (iri.endsWith("#"))?iri:(iri + "#") ) ) // force namespace to end with "#"
				.distinct().collect(Collectors.toSet());

		
		// get classes in signature that are not owl:Thing and do not contain prowl in namespace
		return ontology.classesInSignature(Imports.INCLUDED)
				// do not consider owl:Thing
				.filter(cls -> !cls.isOWLThing())
				// make sure namespace is not same of pr-owl
				.filter(cls -> !prowlNamespaces
						// force namespace to end with "#"
						.contains((cls.getIRI().getNamespace().endsWith("#")) ? (cls.getIRI().getNamespace())
								: (cls.getIRI().getNamespace() + "#")))
				//  make sure namespaces of ancestors are not pr-owl
				.filter(cls -> getAssertedAncestors(cls, ontology).stream().filter(ancestor -> ancestor.isOWLClass())
						.allMatch(ancestor -> !prowlNamespaces
								// force namespace to end with "#"
								.contains((ancestor.asOWLClass().getIRI().getNamespace().endsWith("#"))
										? (ancestor.asOWLClass().getIRI().getNamespace())
										: (ancestor.asOWLClass().getIRI().getNamespace() + "#"))));

	}

	@Override
	public Stream<? extends OWLClassExpression> getPROWLClasses(OWLOntology ontology) {

		// extract namespaces to be considered (prowl classes shall be included)
		// pr-owl shall be compared against namespace of entities
		Set<String> prowlNamespaces = getPROWLOntologyNamespaceIRIs().stream().map(iri -> iri.toString()) 
				.map(iri -> ((iri.endsWith("#")) ? iri : (iri + "#"))) // force namespace to end with "#"
				.distinct().collect(Collectors.toSet());

		// get classes in signature that contain prowl in namespace
		return ontology.classesInSignature(Imports.INCLUDED)
				// make sure namespace is not same of pr-owl
				.filter(cls -> prowlNamespaces
						// force namespace to end with "#"
						.contains((cls.getIRI().getNamespace().endsWith("#")) ? (cls.getIRI().getNamespace())
								: (cls.getIRI().getNamespace() + "#")));

	}

	/**
	 * Obtains the descendants of a given class by visiting subclasses recursively.
	 * Note that this method only returns asserted descendants (so, if subclass is
	 * not set explicitly, it will not catch it)
	 * 
	 * @param owlClass : class to extract descendants. This class itself is not
	 *                 included
	 * @param ontology : ontology where owlClass resides.
	 * @return : a non null set of extracted descendants
	 */
	protected Collection<? extends OWLClassExpression> getAssertedDescendants(OWLClass owlClass, OWLOntology ontology) {

		// initial assertion
		if (ontology == null || owlClass == null) {
			return Collections.emptySet();
		}

		Collection<OWLClassExpression> ret = new HashSet<>();
		this.addAssertedDescendants(owlClass, ontology, ret);
		return ret;
	}

	/** Adds the classes to found. It doesn't go on from a class that is there already, so a circle ends too (#3333). */
	private void addAssertedDescendants(OWLClass owlClass, OWLOntology ontology, Collection<OWLClassExpression> found) {

		for (Iterator<OWLClassExpression> iterator = EntitySearcher.getSubClasses(owlClass, ontology.importsClosure())
				.iterator(); iterator.hasNext();) {
			OWLClassExpression subclass = iterator.next();
			if (subclass.isAnonymous()) {
				continue;
			}

			if (!found.add(subclass)) {
				continue;
			}

			try {
				this.addAssertedDescendants(subclass.asOWLClass(), ontology, found);
			} catch (Exception e) {
				Debug.println(this.getClass(), "Failed to add descendants of " + subclass, e);
			}
		}
	}

	/**
	 * Obtains the ancestors of a given class by visiting superclasses recursively.
	 * Note that this method only returns asserted ancestors (so, if subclass is not
	 * set explicitly, it will not catch it)
	 * 
	 * @param owlClass : class to extract ancestors. This class itself is not
	 *                 included
	 * @param ontology : ontology where owlClass resides.
	 * @return : a non null set of extracted ancestors
	 */
	protected Collection<? extends OWLClassExpression> getAssertedAncestors(OWLClass owlClass, OWLOntology ontology) {

		// initial assertion
		if (ontology == null || owlClass == null) {
			return Collections.emptySet();
		}

		Collection<OWLClassExpression> ret = new HashSet<>();
		this.addAssertedAncestors(owlClass, ontology, ret);
		return ret;
	}

	/** Adds the classes to found. It doesn't go on from a class that is there already, so a circle ends too (#3333). */
	private void addAssertedAncestors(OWLClass owlClass, OWLOntology ontology, Collection<OWLClassExpression> found) {

		for (Iterator<OWLClassExpression> iterator = EntitySearcher.getSuperClasses(owlClass, ontology.importsClosure())
				.iterator(); iterator.hasNext();) {
			OWLClassExpression superclass = iterator.next();
			if (superclass.isAnonymous()) {
				continue;
			}

			if (!found.add(superclass)) {
				continue;
			}

			try {
				this.addAssertedAncestors(superclass.asOWLClass(), ontology, found);
			} catch (Exception e) {
				Debug.println(this.getClass(), "Failed to add ancestors of " + superclass, e);
			}
		}
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see unbbayes.io.mebn.prowl2.owlapi.INonPROWLClassExtractor#
	 * resetNonPROWLClassExtractor()
	 */
	public void resetNonPROWLClassExtractor() {
	}

	/**
	 * @return the prowlOntologyNamespaceURIs : OWL classes with URIs starting with
	 *         these URIs will be considered as part of PR-OWL scheme.
	 * @see #getProwlOntologyNamespaceURI()
	 * @see #getPROWLClasses(OWLOntology)
	 */
	public Collection<IRI> getPROWLOntologyNamespaceIRIs() {
		return prowlOntologyNamespaceIRIs;
	}

	/**
	 * @param prowlOntologyNamespaceURIs : OWL classes with URIs starting with these
	 *                                   URIs will be considered as part of PR-OWL
	 *                                   scheme.
	 * @see #getProwlOntologyNamespaceURI()
	 * @see #getPROWLClasses(OWLOntology)
	 */
	public void setPROWLOntologyNamespaceIRIs(Collection<IRI> prowlOntologyNamespaceURIs) {
		this.prowlOntologyNamespaceIRIs = prowlOntologyNamespaceURIs;
	}

}
