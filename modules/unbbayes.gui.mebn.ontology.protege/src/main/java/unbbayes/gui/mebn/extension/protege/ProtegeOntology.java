package unbbayes.gui.mebn.extension.protege;

import unbbayes.gui.mebn.plugin.ontology.ExampleFact;
import org.semanticweb.owlapi.model.OWLDataPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.OWLObjectPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.AxiomType;
import java.util.Comparator;
import java.awt.Component;
import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.swing.JDialog;

import org.semanticweb.owlapi.model.AddImport;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLImportsDeclaration;
import org.semanticweb.owlapi.model.OWLNamedObject;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyChangeListener;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.model.RemoveImport;

import unbbayes.gui.mebn.extension.ArgumentMappingDialog;
import unbbayes.gui.mebn.extension.OWLImportTreePanelBuilder;
import unbbayes.gui.mebn.ontology.protege.IOWLIconsHolder;
import unbbayes.gui.mebn.ontology.protege.PropertySelectionDialog;
import unbbayes.gui.mebn.plugin.ontology.ImportRefusedException;
import unbbayes.gui.mebn.plugin.ontology.ImportedOntology;
import unbbayes.gui.mebn.plugin.ontology.ModelOntology;
import unbbayes.gui.mebn.plugin.ontology.OwlProperty;
import unbbayes.io.mebn.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.io.mebn.owlapi.ModelFolderIRIMapper;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.PROWL2MEBNFactory;
import unbbayes.prs.mebn.ResidentNode;

/**
 * The ontology of a PR-OWL 2 model, with this plug-in's OWL library, for the tabs of the MEBN 2.0 editor. The one that the model has
 * now: <i>OWL 2 entities</i> may give it Protégé's, when it wasn't opened with Protégé.
 */
class ProtegeOntology implements ModelOntology {

	private final MultiEntityBayesianNetwork model;
	private final Map<Runnable, Runnable> listeners = new HashMap<Runnable, Runnable>(); // each with how to remove it

	private ProtegeOntology(MultiEntityBayesianNetwork model) {
		this.model = model;
	}

	/** @return null if the model is in no ontology, or in another plug-in's */
	static ProtegeOntology of(MultiEntityBayesianNetwork model) {
		return ontology(model) == null ? null : new ProtegeOntology(model);
	}

	private static OWLOntology ontology(MultiEntityBayesianNetwork model) {
		return model.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator
				? ((IOWLAPIStorageImplementorDecorator) model.getStorageImplementor()).getAdaptee()
				: null;
	}

	@Override
	public List<OwlProperty> getProperties() {
		List<OwlProperty> found = new ArrayList<OwlProperty>();
		OWLOntology ontology = ontology(model);
		for (OWLObjectProperty property : ontology.getObjectPropertiesInSignature(true)) { // true: the imports' too
			found.add(new OwlProperty(property.getIRI().toString(), OwlProperty.Kind.OBJECT, IOWLIconsHolder.OBJECT_PROPERTY_ICON));
		}
		for (OWLDataProperty property : ontology.getDataPropertiesInSignature(true)) {
			found.add(new OwlProperty(property.getIRI().toString(), OwlProperty.Kind.DATA, IOWLIconsHolder.DATA_PROPERTY_ICON));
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
		List<ExampleFact> facts = new ArrayList<ExampleFact>();
		for (OWLOntology one : ontology(model).getImportsClosure()) {
			for (OWLObjectPropertyAssertionAxiom fact : one.getAxioms(AxiomType.OBJECT_PROPERTY_ASSERTION)) {
				if (!fact.getProperty().isAnonymous() && fact.getProperty().asOWLObjectProperty().getIRI().equals(wanted)
						&& !fact.getSubject().isAnonymous() && !fact.getObject().isAnonymous()) {
					facts.add(new ExampleFact(fact.getSubject().asOWLNamedIndividual().getIRI().toString(),
							fact.getObject().asOWLNamedIndividual().getIRI().toString()));
				}
			}
			for (OWLDataPropertyAssertionAxiom fact : one.getAxioms(AxiomType.DATA_PROPERTY_ASSERTION)) {
				if (fact.getProperty().asOWLDataProperty().getIRI().equals(wanted) && !fact.getSubject().isAnonymous()) {
					facts.add(new ExampleFact(fact.getSubject().asOWLNamedIndividual().getIRI().toString(), fact.getObject().getLiteral()));
				}
			}
		}
		return facts.stream().min(Comparator.comparing(ExampleFact::getSubject).thenComparing(ExampleFact::getValue)).orElse(null);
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
		OWLNamedObject[] chosen = new OWLNamedObject[1];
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
		return new Imported(ontology(model));
	}

	@Override
	public void addImport(ImportedOntology to, URI address) throws Exception {
		OWLOntology importing = ((Imported) to).ontology;
		OWLOntologyManager manager = importing.getOWLOntologyManager();
		Set<OWLOntology> known = new HashSet<OWLOntology>(manager.getOntologies());
		Set<OWLImportsDeclaration> before = new HashSet<OWLImportsDeclaration>(importing.getImportsDeclarations());
		boolean kept = false;
		try {
			new OWLImportTreePanelBuilder().addOWLImportDeclarationToOntology(importing, address);
			for (OWLImportsDeclaration one : new ArrayList<OWLImportsDeclaration>(importing.getImportsDeclarations())) {
				if (!before.contains(one)) {
					makeSureItIsFoundAgain(importing, one, address);
				}
			}
			kept = true;
		} finally {
			if (!kept) {
				for (OWLOntology one : new ArrayList<OWLOntology>(manager.getOntologies())) {
					if (!known.contains(one)) {
						manager.removeOntology(one);
					}
				}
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
		OWLOntology imported = manager.getImportedOntology(added);
		IRI address = added.getIRI();
		if (imported != null && imported.getOntologyID().isAnonymous()) {
			manager.applyChange(new RemoveImport(importing, added));
			throw new ImportRefusedException(ImportRefusedException.Reason.NO_ADDRESS, null);
		}
		if (address.equals(IRI.create(readFrom))) {
			return;
		}
		URI model = manager.getOntologyDocumentIRI(importing).toURI();
		ModelFolderIRIMapper beside = new ModelFolderIRIMapper(model); // the one that a load uses
		if (beside.getDocumentIRI(address) != null) {
			return;
		}
		manager.applyChange(new RemoveImport(importing, added));
		if (!"file".equalsIgnoreCase(readFrom.getScheme())) { // where it is on the web is an address too
			manager.applyChange(new AddImport(importing, manager.getOWLDataFactory().getOWLImportsDeclaration(IRI.create(readFrom))));
			return;
		}
		throw new ImportRefusedException(ImportRefusedException.Reason.OTHER_FOLDER, 
				beside.getFolder() == null ? null : beside.getFolder().getPath());
	}

	@Override
	public void removeImport(ImportedOntology from, ImportedOntology imported) {
		OWLOntology importing = ((Imported) from).ontology;
		OWLOntologyManager manager = importing.getOWLOntologyManager();
		// a file may name an import by its IRI or by where it is
		List<OWLImportsDeclaration> declarations = importing.getImportsDeclarations().stream()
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
		OWLOntologyManager manager = ontology(model).getOWLOntologyManager(); // the model may have another one by the time it is removed
		OWLOntologyChangeListener own = changes -> listener.run();
		if (listeners.putIfAbsent(listener, () -> manager.removeOntologyChangeListener(own)) == null) {
			manager.addOntologyChangeListener(own);
		}
	}

	@Override
	public void removeListener(Runnable listener) {
		Runnable remove = listeners.remove(listener);
		if (remove != null) {
			remove.run();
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
			IRI name = ontology.getOntologyID().getOntologyIRI();
			return (name == null ? ontology.getOWLOntologyManager().getOntologyDocumentIRI(ontology) : name).toString();
		}

		@Override
		public List<Imported> getImports() {
			return ontology.getOWLOntologyManager().getDirectImports(ontology).stream().map(Imported::new).collect(Collectors.toList());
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
