package unbbayes.gui.mebn.extension.prowl2;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLProperty;
import org.semanticweb.owlapi.model.parameters.Imports;
import org.semanticweb.owlapi.vocab.OWLRDFVocabulary;

import unbbayes.gui.mebn.extension.OWLPropertyViewerPanel;
import unbbayes.io.mebn.prowl2.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.io.mebn.prowl2.owlapi.IPROWL2ModelUser;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;

/** What the tabs ask the ontology that a model is stored in. */
final class Ontologies {

	/** The ontologies that are part of PR-OWL itself, and not of what a model is about. */
	private static final List<String> PROWL_ITSELF;
	static {
		List<String> all = new ArrayList<String>(Arrays.asList(IPROWL2ModelUser.PROWL2_NAMESPACEURI,
				IPROWL2ModelUser.OLD_PROWL_NAMESPACEURI));
		all.addAll(IPROWL2ModelUser.DECISION_NAMESPACEURIS);
		PROWL_ITSELF = Collections.unmodifiableList(all);
	}

	private Ontologies() {
	}

	/** @return the ontology that the model is stored in, or null if it is in none, or in another plug-in's */
	static OWLOntology of(MultiEntityBayesianNetwork model) {
		return model != null && model.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator
				? ((IOWLAPIStorageImplementorDecorator) model.getStorageImplementor()).getAdaptee()
				: null;
	}

	/**
	 * @return the object and data properties of the model's ontology and of what it imports, by name; and <code>rdf:type</code>
	 *         if the user has turned that on in the options
	 */
	static List<OWLProperty> properties(MultiEntityBayesianNetwork model) {
		OWLOntology ontology = of(model);
		List<OWLProperty> found = new ArrayList<OWLProperty>();
		if (ontology == null) {
			return found;
		}
		found.addAll(ontology.objectPropertiesInSignature(Imports.INCLUDED).collect(Collectors.toList()));
		found.addAll(ontology.dataPropertiesInSignature(Imports.INCLUDED).collect(Collectors.toList()));
		// the words of OWL and RDFS themselves, which a file may name in its axioms: owl:topObjectProperty, rdfs:range
		found.removeIf(property -> property.getIRI().isReservedVocabulary());
		Object type = model.getProperty(OWLPropertyViewerPanel.SHOW_RDF_TYPE_AS_PROPERTY);
		if (type != null && Boolean.parseBoolean(type.toString())) {
			found.add(ontology.getOWLOntologyManager().getOWLDataFactory()
					.getOWLAnnotationProperty(OWLRDFVocabulary.RDF_TYPE.getIRI()));
		}
		found.sort((a, b) -> {
			int byName = String.CASE_INSENSITIVE_ORDER.compare(name(a.getIRI()), name(b.getIRI()));
			return byName != 0 ? byName : a.getIRI().compareTo(b.getIRI());
		});
		return found;
	}

	/** @return whether a property is one of PR-OWL's own, such as <i>hasArgument</i> */
	static boolean isProwlItself(OWLProperty property) {
		String iri = property.getIRI().toString();
		for (String own : PROWL_ITSELF) {
			if (iri.startsWith(own + "#") || iri.startsWith(own + "/")) {
				return true;
			}
		}
		return false;
	}

	/** @return the model's resident nodes, by name */
	static List<ResidentNode> nodes(MultiEntityBayesianNetwork model) {
		List<ResidentNode> nodes = new ArrayList<ResidentNode>();
		for (MFrag mfrag : model.getDomainMFragList()) {
			nodes.addAll(mfrag.getResidentNodeList());
		}
		nodes.sort(Comparator.comparing(ResidentNode::getName, String.CASE_INSENSITIVE_ORDER));
		return nodes;
	}

	/** @return the properties that have a node in the model */
	static Set<IRI> linked(MultiEntityBayesianNetwork model) {
		Set<IRI> linked = new HashSet<IRI>();
		for (ResidentNode node : nodes(model)) {
			linked.add(IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(model, node));
		}
		linked.remove(null);
		return linked;
	}

	/** @return the last part of an IRI, which is what people call the thing by */
	static String name(IRI iri) {
		String name = iri.getShortForm();
		return OWLRDFVocabulary.RDF_TYPE.getIRI().equals(iri) ? "rdf:type" : name;
	}
}
