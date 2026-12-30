package unbbayes.gui.mebn.plugin.ontology;

import java.awt.Component;
import java.io.File;
import java.net.URI;
import java.util.Collection;
import java.util.List;

import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.ResidentNode;

/**
 * The ontology that a model is stored in, as far as the tabs of this package need it. Each plug-in that stores models in ontologies
 * has its own OWL library and its own classes for the links, and gives them to the tabs through this.
 * <p>
 * A property is named by its IRI. The tabs call what changes something inside
 * {@link unbbayes.gui.mebn.plugin.EditorContext#edit(Runnable)}, on the interface thread.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public interface ModelOntology {

	/** @return the object and data properties of the ontology and of what it imports, in any order; and <code>rdf:type</code> if it is wanted */
	List<OwlProperty> getProperties();

	/** @return the property that holds the facts of a node, or null */
	String getProperty(ResidentNode node);

	/** Links a node to the property that holds its facts. @param property null takes the link away; how the arguments fit stays */
	void setProperty(ResidentNode node, String property);

	/** @return the properties that an argument is the subject of; may be empty or null */
	Collection<String> getSubjectOf(Argument argument);

	/** @return the properties that an argument is the object of; may be empty or null */
	Collection<String> getObjectOf(Argument argument);

	/**
	 * Says that an argument is the one that a property's facts are about: the property of its node, or another one that then
	 * links this argument. What was said about the argument before goes.
	 */
	void setSubjectOf(Argument argument, String property);

	/** As {@link #setSubjectOf}, for an argument that is the value in a property's facts. */
	void setObjectOf(Argument argument, String property);

	/**
	 * @return one fact that the ontology, or what it imports, states with the property; always the same one for the same facts.
	 *         Null if there is none
	 */
	ExampleFact getExample(String property);

	/** Forgets how an argument fits. */
	void clear(Argument argument);

	/** @return a new resident node that this kind of model can store, which isn't in the MFrag yet */
	ResidentNode createNode(String name, MFrag mfrag);

	/** Asks the user for a property. @return its IRI, or null if the user cancelled */
	String askProperty(Component parent);

	/** Lets the user say how a node's arguments fit, and keeps the answer. */
	void askArguments(Component parent, ResidentNode node);

	/** @return the model's own ontology, with what it imports */
	ImportedOntology getOntology();

	/**
	 * Reads an ontology and imports it.
	 *
	 * @param to      gets the import
	 * @param address of a file, or on the web
	 * @throws ImportRefusedException if the model couldn't be opened again with this import; nothing was changed
	 * @throws Exception if it can't be read; its message is for the user
	 */
	void addImport(ImportedOntology to, URI address) throws Exception;

	/** @param from has the import now */
	void removeImport(ImportedOntology from, ImportedOntology imported);

	/** Asks the user for an ontology's file. @return null if the user cancelled */
	File askFile(Component parent);

	/** @param listener runs after each change of the ontology, on any thread, until it is removed */
	void addListener(Runnable listener);

	void removeListener(Runnable listener);
}
