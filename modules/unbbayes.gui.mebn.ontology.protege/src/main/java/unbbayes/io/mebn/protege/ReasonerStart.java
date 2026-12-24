package unbbayes.io.mebn.protege;

import java.util.EnumSet;
import java.util.Set;

import org.protege.editor.owl.model.inference.OWLReasonerManager;
import org.semanticweb.owlapi.reasoner.InferenceType;

/**
 * What Prot&eacute;g&eacute;'s reasoner prepares when UnBBayes starts it (#3628).
 */
public final class ReasonerStart {

	private ReasonerStart() {
		// static helper only
	}

	/**
	 * What {@link OWLReasonerManager#classifyAsynchronously(Set)} should prepare: everything that Prot&eacute;g&eacute; and its views
	 * ask for, except the order of the data properties.
	 * <p>
	 * HermiT needed 2 to 5 seconds for it each time a PR-OWL 2 model was opened, and UnBBayes's own questions do without
	 * ({@link unbbayes.prs.mebn.kb.extension.ontology.protege.DataValues}). If a view of Prot&eacute;g&eacute; needs it, HermiT prepares it
	 * at that moment, so no answer changes. A user who sets it as required in Prot&eacute;g&eacute;'s preferences gets it at the start.
	 */
	public static Set<InferenceType> inferences(OWLReasonerManager manager) {
		Set<InferenceType> ret = EnumSet.noneOf(InferenceType.class);
		ret.addAll(manager.getReasonerPreferences().getPrecomputedInferences());
		if (!manager.getReasonerPreferences().getRequired().contains(InferenceType.DATA_PROPERTY_HIERARCHY)) {
			ret.remove(InferenceType.DATA_PROPERTY_HIERARCHY);
		}
		return ret;
	}
}
