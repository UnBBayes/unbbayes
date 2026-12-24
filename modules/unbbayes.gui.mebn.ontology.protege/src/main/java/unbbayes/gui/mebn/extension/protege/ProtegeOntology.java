package unbbayes.gui.mebn.extension.protege;

import java.awt.Component;
import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.swing.JDialog;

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
import unbbayes.gui.mebn.plugin.ontology.ImportedOntology;
import unbbayes.gui.mebn.plugin.ontology.ModelOntology;
import unbbayes.gui.mebn.plugin.ontology.OwlProperty;
import unbbayes.io.mebn.owlapi.IOWLAPIStorageImplementorDecorator;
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
		new OWLImportTreePanelBuilder().addOWLImportDeclarationToOntology(((Imported) to).ontology, address);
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
