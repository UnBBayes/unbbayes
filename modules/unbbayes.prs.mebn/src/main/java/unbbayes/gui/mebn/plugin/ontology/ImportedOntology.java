package unbbayes.gui.mebn.plugin.ontology;

import java.util.List;

/**
 * An ontology in the tree of imports. The one of the model itself is the top of the tree.
 * <p>
 * <b>Not yet public API:</b> nothing in MEBN 1.x uses it, and it may change until MEBN 2.0 ships.
 */
public interface ImportedOntology {

	/** @return its IRI, or where it was read from if it has none */
	String getAddress();

	/** @return what it imports itself; the same ontology gives an equal object each time, because two may import each other */
	List<? extends ImportedOntology> getImports();
}
