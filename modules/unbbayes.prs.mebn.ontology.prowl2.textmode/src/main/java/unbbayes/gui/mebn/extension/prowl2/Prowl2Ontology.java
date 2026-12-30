package unbbayes.gui.mebn.extension.prowl2;

import java.awt.Component;
import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.swing.JDialog;

import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.io.IRIDocumentSource;
import org.semanticweb.owlapi.model.AddImport;
import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLImportsDeclaration;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyChangeListener;
import org.semanticweb.owlapi.model.OWLOntologyIRIMapper;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.model.OWLProperty;
import org.semanticweb.owlapi.model.RemoveImport;
import org.semanticweb.owlapi.model.parameters.Imports;

import unbbayes.io.mebn.prowl2.owlapi.OtherFormatException;
import unbbayes.io.mebn.prowl2.owlapi.IPROWL2ModelUser;
import unbbayes.gui.mebn.extension.ArgumentMappingDialog;
import unbbayes.gui.mebn.extension.OWLImportTreePanelBuilder;
import unbbayes.gui.mebn.extension.OWLPropertyViewerPanel;
import unbbayes.gui.mebn.extension.PropertySelectionDialog;
import unbbayes.gui.mebn.extension.Prowl2Icons;
import unbbayes.gui.mebn.plugin.ontology.ExampleFact;
import unbbayes.gui.mebn.plugin.ontology.ImportRefusedException;
import unbbayes.gui.mebn.plugin.ontology.ImportedOntology;
import unbbayes.gui.mebn.plugin.ontology.ModelOntology;
import unbbayes.gui.mebn.plugin.ontology.OwlProperty;
import unbbayes.io.mebn.prowl2.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.io.mebn.prowl2.owlapi.mapper.AutoVersionIRIMapperFactory;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.prowl2.PROWL2MEBNFactory;

/** The ontology of a PR-OWL 2 model, with this plug-in's OWL library, for the tabs of the MEBN 2.0 editor. */
class Prowl2Ontology implements ModelOntology {

	private final MultiEntityBayesianNetwork model;
	private final OWLOntology ontology;
	private final Map<Runnable, OWLOntologyChangeListener> listeners = new HashMap<Runnable, OWLOntologyChangeListener>();

	private Prowl2Ontology(MultiEntityBayesianNetwork model, OWLOntology ontology) {
		this.model = model;
		this.ontology = ontology;
	}

	/** @return null if the model is in no ontology, or in another plug-in's */
	static Prowl2Ontology of(MultiEntityBayesianNetwork model) {
		OWLOntology ontology = model.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator
				? ((IOWLAPIStorageImplementorDecorator) model.getStorageImplementor()).getAdaptee()
				: null;
		return ontology == null ? null : new Prowl2Ontology(model, ontology);
	}

	@Override
	public List<OwlProperty> getProperties() {
		List<OwlProperty> found = new ArrayList<OwlProperty>();
		ontology.objectPropertiesInSignature(Imports.INCLUDED).forEach(property -> found.add(
				new OwlProperty(property.getIRI().toString(), OwlProperty.Kind.OBJECT, Prowl2Icons.objectProperty())));
		ontology.dataPropertiesInSignature(Imports.INCLUDED).forEach(property -> found.add(
				new OwlProperty(property.getIRI().toString(), OwlProperty.Kind.DATA, Prowl2Icons.dataProperty())));
		Object type = model.getProperty(OWLPropertyViewerPanel.SHOW_RDF_TYPE_AS_PROPERTY); // from the options
		if (type != null && Boolean.parseBoolean(type.toString())) {
			found.add(OwlProperty.rdfType(Prowl2Icons.annotationProperty()));
		}
		return found;
	}

	@Override
	public String getProperty(ResidentNode node) {
		IRI property = IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(model, node);
		return property == null ? null : property.toString();
	}

	@Override
	public void setProperty(ResidentNode node, String property) {
		IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model, node, property == null ? null : IRI.create(property));
	}

	@Override
	public Collection<String> getSubjectOf(Argument argument) {
		return addresses(IRIAwareMultiEntityBayesianNetwork.getIsSubjectFromMEBN(model, argument));
	}

	@Override
	public Collection<String> getObjectOf(Argument argument) {
		return addresses(IRIAwareMultiEntityBayesianNetwork.getIsObjectFromMEBN(model, argument));
	}

	private static Collection<String> addresses(Collection<IRI> some) {
		return some == null ? null : some.stream().map(IRI::toString).collect(Collectors.toList());
	}

	@Override
	public void setSubjectOf(Argument argument, String property) {
		clear(argument);
		IRIAwareMultiEntityBayesianNetwork.addSubjectToMEBN(model, argument, IRI.create(property));
	}

	@Override
	public void setObjectOf(Argument argument, String property) {
		clear(argument);
		IRIAwareMultiEntityBayesianNetwork.addObjectToMEBN(model, argument, IRI.create(property));
	}

	@Override
	public ExampleFact getExample(String property) {
		IRI wanted = IRI.create(property);
		Stream<ExampleFact> facts;
		if (property.equals(OwlProperty.rdfType(null).getAddress())) {
			facts = ontology.importsClosure().flatMap(one -> one.axioms(AxiomType.CLASS_ASSERTION))
					.filter(fact -> fact.getIndividual().isNamed() && !fact.getClassExpression().isAnonymous()
							&& isOfTheModelsDomain(fact.getClassExpression().asOWLClass()))
					.map(fact -> new ExampleFact(fact.getIndividual().asOWLNamedIndividual().getIRI().toString(),
							fact.getClassExpression().asOWLClass().getIRI().toString()));
		} else {
			facts = Stream.concat(
					ontology.importsClosure().flatMap(one -> one.axioms(AxiomType.OBJECT_PROPERTY_ASSERTION))
							.filter(fact -> !fact.getProperty().isAnonymous()
									&& fact.getProperty().asOWLObjectProperty().getIRI().equals(wanted)
									&& fact.getSubject().isNamed() && fact.getObject().isNamed())
							.map(fact -> new ExampleFact(fact.getSubject().asOWLNamedIndividual().getIRI().toString(),
									fact.getObject().asOWLNamedIndividual().getIRI().toString())),
					ontology.importsClosure().flatMap(one -> one.axioms(AxiomType.DATA_PROPERTY_ASSERTION))
							.filter(fact -> fact.getProperty().asOWLDataProperty().getIRI().equals(wanted) && fact.getSubject().isNamed())
							.map(fact -> new ExampleFact(fact.getSubject().asOWLNamedIndividual().getIRI().toString(),
									fact.getObject().getLiteral())));
		}
		return facts.min(Comparator.comparing(ExampleFact::getSubject).thenComparing(ExampleFact::getValue)).orElse(null);
	}

	/** A PR-OWL model's facts about its own nodes and tables are of PR-OWL's classes; a user's facts are not. */
	private static boolean isOfTheModelsDomain(OWLClass type) {
		String iri = type.getIRI().toString();
		return !type.isOWLThing() && !iri.startsWith(IPROWL2ModelUser.PROWL2_NAMESPACEURI + "#")
				&& !iri.startsWith(IPROWL2ModelUser.OLD_PROWL_NAMESPACEURI + "#") && !iri.startsWith(OtherFormatException.RL + "#");
	}

	@Override
	public void clear(Argument argument) {
		IRIAwareMultiEntityBayesianNetwork.clearSubjectMappingOfMEBN(model, argument);
		IRIAwareMultiEntityBayesianNetwork.clearObjectMappingOfMEBN(model, argument);
	}

	@Override
	public ResidentNode createNode(String name, MFrag mfrag) {
		return PROWL2MEBNFactory.getInstance().createResidentNode(name, mfrag);
	}

	/** With the classic editor's window, as the next one. */
	@Override
	public String askProperty(Component parent) {
		PropertySelectionDialog dialog = PropertySelectionDialog.newInstance(model);
		OWLProperty[] chosen = new OWLProperty[1];
		dialog.getOkButton().addActionListener(e -> chosen[0] = dialog.getSelectedValue());
		show(dialog, parent);
		return chosen[0] == null ? null : chosen[0].getIRI().toString();
	}

	@Override
	public void askArguments(Component parent, ResidentNode node) {
		ArgumentMappingDialog dialog = ArgumentMappingDialog.newInstance(model, null, node);
		dialog.pack();
		show(dialog, parent);
	}

	private static void show(JDialog dialog, Component parent) {
		dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		dialog.setLocationRelativeTo(parent);
		dialog.setVisible(true); // until it is closed
		dialog.dispose();
	}

	@Override
	public ImportedOntology getOntology() {
		return new Imported(ontology);
	}

	@Override
	public void addImport(ImportedOntology to, URI address) throws Exception {
		OWLOntology importing = ((Imported) to).ontology;
		OWLOntologyManager manager = importing.getOWLOntologyManager();
		Set<OWLOntology> known = manager.ontologies().collect(Collectors.toSet());
		Set<OWLImportsDeclaration> before = importing.importsDeclarations().collect(Collectors.toSet());
		boolean kept = false;
		try {
			new OWLImportTreePanelBuilder().addOWLImportDeclarationToOntology(importing, address);
			for (OWLImportsDeclaration one : importing.importsDeclarations().collect(Collectors.toList())) {
				if (!before.contains(one)) {
					makeSureItIsFoundAgain(importing, one, address);
				}
			}
			kept = true;
		} catch (NoSuchElementException e) { // the ontology's address, which it doesn't have
			throw new ImportRefusedException(ImportRefusedException.Reason.NO_ADDRESS, null);
		} finally {
			if (!kept) {
				manager.ontologies().filter(one -> !known.contains(one)).collect(Collectors.toList()).forEach(manager::removeOntology);
			}
		}
	}

	/**
	 * The file names an import by its address, and not by where it was read from. When the model is opened again, the address is
	 * looked for in the model's folder and then on the web; if it isn't there, the model doesn't open.
	 *
	 * @param readFrom where the ontology was read from
	 */
	private static void makeSureItIsFoundAgain(OWLOntology importing, OWLImportsDeclaration added, URI readFrom)
			throws ImportRefusedException {
		OWLOntologyManager manager = importing.getOWLOntologyManager();
		IRI address = added.getIRI();
		if (address.equals(IRI.create(readFrom))) {
			return;
		}
		IRI model = manager.getOntologyDocumentIRI(importing);
		List<OWLOntologyIRIMapper> places = new ArrayList<OWLOntologyIRIMapper>();
		manager.getIRIMappers().forEach(places::add); // PR-OWL 2's own ontologies are in the plug-in
		if ("file".equals(model.getScheme())) {
			places.add(new AutoVersionIRIMapperFactory().createMapper(new IRIDocumentSource(model))); // the folder as it is now
		}
		for (OWLOntologyIRIMapper place : places) {
			IRI found = place.getDocumentIRI(address);
			if (found != null && !found.equals(address)) {
				return;
			}
		}
		manager.applyChange(new RemoveImport(importing, added));
		if (!"file".equalsIgnoreCase(readFrom.getScheme())) { // where it is on the web is an address too
			manager.applyChange(new AddImport(importing, manager.getOWLDataFactory().getOWLImportsDeclaration(IRI.create(readFrom))));
			return;
		}
		throw new ImportRefusedException(ImportRefusedException.Reason.OTHER_FOLDER,
				"file".equals(model.getScheme()) ? new File(model.toURI()).getParent() : null);
	}

	@Override
	public void removeImport(ImportedOntology from, ImportedOntology imported) {
		OWLOntology importing = ((Imported) from).ontology;
		OWLOntologyManager manager = importing.getOWLOntologyManager();
		// a file may name an import by its IRI or by where it is
		List<OWLImportsDeclaration> declarations = importing.importsDeclarations()
				.filter(one -> ((Imported) imported).ontology.equals(manager.getImportedOntology(one))).collect(Collectors.toList());
		for (OWLImportsDeclaration one : declarations) {
			manager.applyChange(new RemoveImport(importing, one));
		}
	}

	@Override
	public File askFile(Component parent) {
		return new OWLImportTreePanelBuilder().chooseFile();
	}

	@Override
	public void addListener(Runnable listener) {
		OWLOntologyChangeListener own = changes -> listener.run();
		if (listeners.putIfAbsent(listener, own) == null) {
			ontology.getOWLOntologyManager().addOntologyChangeListener(own);
		}
	}

	@Override
	public void removeListener(Runnable listener) {
		OWLOntologyChangeListener own = listeners.remove(listener);
		if (own != null) {
			ontology.getOWLOntologyManager().removeOntologyChangeListener(own);
		}
	}

	/** An ontology of the OWL library. */
	private static final class Imported implements ImportedOntology {

		private final OWLOntology ontology;

		Imported(OWLOntology ontology) {
			this.ontology = ontology;
		}

		@Override
		public String getAddress() {
			return ontology.getOntologyID().getOntologyIRI()
					.orElseGet(() -> ontology.getOWLOntologyManager().getOntologyDocumentIRI(ontology)).toString();
		}

		@Override
		public List<Imported> getImports() {
			return ontology.getOWLOntologyManager().directImports(ontology).distinct().map(Imported::new).collect(Collectors.toList());
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Imported && ((Imported) other).ontology.equals(ontology);
		}

		@Override
		public int hashCode() {
			return ontology.hashCode();
		}
	}
}
