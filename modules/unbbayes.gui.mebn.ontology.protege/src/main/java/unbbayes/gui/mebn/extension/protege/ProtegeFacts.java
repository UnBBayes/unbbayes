package unbbayes.gui.mebn.extension.protege;

import unbbayes.prs.mebn.RandomVariableFinding;
import java.util.Collection;
import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.protege.editor.owl.model.inference.NoOpReasoner;
import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLPropertyAssertionAxiom;

import unbbayes.gui.mebn.plugin.KnowledgeBaseSection;
import unbbayes.io.mebn.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.prs.mebn.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.ontology.protege.PROWL2KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.ontology.protege.PROWL2KnowledgeBaseBuilder;
import unbbayes.util.ResourceController;

/**
 * Opens a PR-OWL 2 model whose ontology has facts with the knowledge base that reads them, in the MEBN 2.0 editor (#4794,
 * #5022). A model without facts keeps MEBN's own, so the evidence files beside it can still be loaded.
 */
public class ProtegeFacts implements KnowledgeBaseSection {

	@Override
	public KnowledgeBase getKnowledgeBaseFor(MultiEntityBayesianNetwork model) throws Exception {
		return ontology(model) != null && canReason(model) && hasFacts(model)
				? new PROWL2KnowledgeBaseBuilder().buildKB(model, null)
				: null;
	}

	/**
	 * @return false when Protégé's reasoner stopped while the file opened (#4220): it would read none of the facts, so MEBN's
	 *         own stays and the evidence files beside the model can be loaded
	 */
	private static boolean canReason(MultiEntityBayesianNetwork model) {
		return !(((IOWLAPIStorageImplementorDecorator) model.getStorageImplementor()).getOWLReasoner() instanceof NoOpReasoner);
	}

	/** @return null if the model is in no ontology, or in another plug-in's */
	private static OWLOntology ontology(MultiEntityBayesianNetwork model) {
		return model.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator
				? ((IOWLAPIStorageImplementorDecorator) model.getStorageImplementor()).getAdaptee()
				: null;
	}

	/** @return whether the ontology says something with a property that a node of the model stands for */
	private static boolean hasFacts(MultiEntityBayesianNetwork model) {
		Set<IRI> properties = model.getDomainMFragList().stream()
				.flatMap(mfrag -> mfrag.getResidentNodeList().stream())
				.map(node -> IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(model, node))
				.filter(iri -> iri != null).collect(Collectors.toSet());
		return ontology(model).getImportsClosure().stream()
				.flatMap(ontology -> Stream.<AxiomType<? extends OWLAxiom>>of(AxiomType.OBJECT_PROPERTY_ASSERTION,
						AxiomType.DATA_PROPERTY_ASSERTION, AxiomType.NEGATIVE_OBJECT_PROPERTY_ASSERTION,
						AxiomType.NEGATIVE_DATA_PROPERTY_ASSERTION).flatMap(type -> ontology.getAxioms(type).stream()))
				.map(axiom -> ((OWLPropertyAssertionAxiom<?, ?>) axiom).getProperty())
				.anyMatch(property -> property.getSignature().stream().anyMatch(used -> properties.contains(used.getIRI())));
	}

	@Override
	public Collection<RandomVariableFinding> inModelFile(MultiEntityBayesianNetwork model,
			Collection<RandomVariableFinding> observations) {
		return ontology(model) == null ? null : PROWL2KnowledgeBase.statedInModel(model, observations);
	}

	@Override
	public boolean isFor(KnowledgeBase knowledgeBase) {
		return knowledgeBase != null && knowledgeBase.getClass() == PROWL2KnowledgeBase.class;
	}

	@Override
	public String getTitle(KnowledgeBase knowledgeBase) {
		return text("knowledgeBaseThisOntology");
	}

	@Override
	public List<String> getDetails(KnowledgeBase knowledgeBase) {
		return Collections.emptyList();
	}

	/** Saving writes the model's ontology file at once. */
	@Override
	public String getSaveQuestion(KnowledgeBase knowledgeBase) {
		OWLOntology ontology = ((PROWL2KnowledgeBase) knowledgeBase).getDefaultOWLReasoner().getRootOntology();
		IRI file = ontology.getOWLOntologyManager().getOntologyDocumentIRI(ontology);
		String name = "file".equals(file.getScheme()) ? new File(file.toURI()).getName() : file.toString();
		return text("knowledgeBaseSaveQuestion").replace("{0}", name);
	}

	private static String text(String key) {
		return ResourceController.newInstance()
				.getBundle(ProtegeFactsResources.class.getName(), Locale.getDefault(), ProtegeFacts.class.getClassLoader())
				.getString(key);
	}
}
