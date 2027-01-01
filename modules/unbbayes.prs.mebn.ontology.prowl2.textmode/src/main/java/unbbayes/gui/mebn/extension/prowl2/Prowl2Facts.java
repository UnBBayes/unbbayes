package unbbayes.gui.mebn.extension.prowl2;

import unbbayes.prs.mebn.RandomVariableFinding;
import java.util.Collection;
import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.parameters.Imports;

import unbbayes.gui.mebn.plugin.KnowledgeBaseSection;
import unbbayes.io.mebn.prowl2.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.io.mebn.prowl2.owlapi.ReadingWarningsResources;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBase;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.util.ResourceController;

/**
 * Opens a PR-OWL 2 model whose ontology has facts with the knowledge base that reads them, in the MEBN 2.0 editor (#4794). A
 * model without facts keeps MEBN's own, so the evidence files beside it can still be loaded.
 */
public class Prowl2Facts implements KnowledgeBaseSection {

	@Override
	public KnowledgeBase getKnowledgeBaseFor(MultiEntityBayesianNetwork model) throws Exception {
		return Prowl2Ontology.of(model) != null && hasFacts(model) ? new PROWL2KnowledgeBaseBuilder().buildKB(model, null) : null;
	}

	/** @return whether the ontology says something with a property that a node of the model stands for */
	static boolean hasFacts(MultiEntityBayesianNetwork model) {
		Set<IRI> properties = model.getDomainMFragList().stream()
				.flatMap(mfrag -> mfrag.getResidentNodeList().stream())
				.map(node -> IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(model, node))
				.filter(iri -> iri != null).collect(Collectors.toSet());
		OWLOntology ontology = ((IOWLAPIStorageImplementorDecorator) model.getStorageImplementor()).getAdaptee();
		return Stream.<AxiomType<? extends OWLAxiom>>of(AxiomType.OBJECT_PROPERTY_ASSERTION, AxiomType.DATA_PROPERTY_ASSERTION,
				AxiomType.NEGATIVE_OBJECT_PROPERTY_ASSERTION, AxiomType.NEGATIVE_DATA_PROPERTY_ASSERTION)
				.flatMap(type -> ontology.axioms(type, Imports.INCLUDED))
				.map(axiom -> ((OWLPropertyAssertionAxiom<?, ?>) axiom).getProperty())
				.anyMatch(property -> property.signature().anyMatch(used -> properties.contains(used.getIRI())));
	}

	@Override
	public Collection<RandomVariableFinding> inModelFile(MultiEntityBayesianNetwork model,
			Collection<RandomVariableFinding> observations) {
		return Prowl2Ontology.of(model) == null ? null : PROWL2KnowledgeBase.statedInModel(model, observations);
	}

	@Override
	public boolean isFor(KnowledgeBase knowledgeBase) {
		return knowledgeBase != null && knowledgeBase.getClass() == PROWL2KnowledgeBase.class;
	}

	@Override
	public String getTitle(KnowledgeBase knowledgeBase) {
		return ResourceController.newInstance()
				.getBundle(ReadingWarningsResources.class.getName(), Locale.getDefault(), Prowl2Facts.class.getClassLoader())
				.getString("knowledgeBaseThisOntology");
	}

	@Override
	public List<String> getDetails(KnowledgeBase knowledgeBase) {
		return Collections.emptyList();
	}

	/** Saving writes the model's ontology file at once, without keeping the old one. */
	@Override
	public String getSaveQuestion(KnowledgeBase knowledgeBase) {
		OWLOntology ontology = ((PROWL2KnowledgeBase) knowledgeBase).getDefaultOWLReasoner().getRootOntology();
		IRI file = ontology.getOWLOntologyManager().getOntologyDocumentIRI(ontology);
		String name = "file".equals(file.getScheme()) ? new File(file.toURI()).getName() : file.toString();
		return ResourceController.newInstance()
				.getBundle(ReadingWarningsResources.class.getName(), Locale.getDefault(), Prowl2Facts.class.getClassLoader())
				.getString("knowledgeBaseSaveQuestion").replace("{0}", name);
	}
}
