package unbbayes.io.mebn.prowl2.ssbn.owlapi;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.stream.Stream;

import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLObject;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.PrefixManager;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import org.semanticweb.owlapi.util.DefaultPrefixManager;

import unbbayes.io.IPrintStreamBuilder;
import unbbayes.io.IReaderBuilder;
import unbbayes.io.IReaderPrinterBaseIO;
import unbbayes.prs.Graph;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ssbn.SSBN;

/**
 * This is the default implementation of {@link IPROWL2SSBNIO}, for storing
 * {@link SSBN} or {@link ProbabilisticNetwork} in PR-OWL format.
 * 
 * @author cardialfly
 */
public class PROWL2SSBNIOImpl implements IPROWL2SSBNIO, IReaderPrinterBaseIO {

	/** This is the default URI of a PR-OWL2 SSBN ontology schema */
	public static final String PROWL2_SSBN_NAMESPACEURI = "https://pr-owl.org/pr-owl-ssbn.owl";

	/** This is the default path to a local PR-OWL2 SSBN schema file */
	public static final String PROWL2_SSBN_MODEL_FILE_PATH = "pr-owl/pr-owl-ssbn.owl";

	/**
	 * This is a prefix manager for {@link IPROWL2SSBNIO#PROWL2_SSBN_NAMESPACEURI}
	 */
	public static final PrefixManager PROWL2_SSBN_DEFAULTPREFIXMANAGER = new DefaultPrefixManager(
			PROWL2SSBNIOImpl.PROWL2_SSBN_NAMESPACEURI + '#');

	/**
	 * Default constructor is kept public to allow instantiation with reflection
	 * (e.g., instantiation by the plug-in API).
	 */
	public PROWL2SSBNIOImpl() {
		super();
	}

	@Override
	public Graph load(File input) throws IOException {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public void save(File output, Graph net) throws IOException {
		// TODO Auto-generated method stub

		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public boolean supports(File file, boolean isLoadOnly) {
		// TODO Auto-generated method stub

		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public String[] getSupportedFileExtensions(boolean isLoadOnly) {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public String getSupportedFilesDescription(boolean isLoadOnly) {
		// TODO Auto-generated method stub

		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public void setName(String name) {
		// TODO Auto-generated method stub

		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public String getName() {
		// TODO Auto-generated method stub

		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public PrefixManager getOntologyPrefixManager(OWLOntology ontology) {
		// TODO Auto-generated method stub

		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public String extractName(OWLObject owlObject) {
		// TODO Auto-generated method stub

		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public OWLOntology getLastOWLOntology() {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public void setLastOWLOntology(OWLOntology owlModelManager) {
		// TODO Auto-generated method stub

		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public void loadMEBNFromOntology(MultiEntityBayesianNetwork mebn, OWLOntology ontology, OWLReasoner reasoner) {
		// TODO Auto-generated method stub

		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public Stream<? extends OWLClassExpression> getNonPROWLClasses(OWLOntology ontology) {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public Stream<? extends OWLClassExpression> getPROWLClasses(OWLOntology ontology) {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public void resetNonPROWLClassExtractor() {
		// TODO Auto-generated method stub

		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public Collection<IRI> getPROWLOntologyNamespaceIRIs() {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public void setPROWLOntologyNamespaceIRIs(Collection<IRI> prowlOntologyNamespaceURIs) {
		// TODO Auto-generated method stub

		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public IPrintStreamBuilder getPrintStreamBuilder() {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public void setPrintStreamBuilder(IPrintStreamBuilder builder) {
		// TODO Auto-generated method stub

		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public IReaderBuilder getReaderBuilder() {
		// TODO Auto-generated method stub
		throw new UnsupportedOperationException("Not implemented yet");
	}

	@Override
	public void setReaderBuilder(IReaderBuilder builder) {
		// TODO Auto-generated method stub

		throw new UnsupportedOperationException("Not implemented yet");
	}

}
