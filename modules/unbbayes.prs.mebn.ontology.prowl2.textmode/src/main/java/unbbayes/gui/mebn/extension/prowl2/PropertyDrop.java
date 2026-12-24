package unbbayes.gui.mebn.extension.prowl2;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import org.semanticweb.owlapi.model.OWLProperty;

import unbbayes.gui.mebn.plugin.CanvasDropHandler;
import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.prowl2.OWLPropertyDTO;
import unbbayes.prs.mebn.prowl2.PROWL2MEBNFactory;

/**
 * Makes a resident node of each OWL property that is dropped on the canvas, as the classic tab does on its own canvas: a yes-or-no
 * node with the property's name, which defines the property's uncertainty.
 */
class PropertyDrop implements CanvasDropHandler {

	/** How far below each other several properties land, so that no node hides another. */
	static final int STEP = 60;

	/** How many of the properties that couldn't be nodes the note names. */
	static final int NAMED = 3;

	private final EditorContext context;

	PropertyDrop(EditorContext context) {
		this.context = context;
	}

	@Override
	public boolean accepts(DataFlavor[] flavors) {
		return Arrays.asList(flavors).contains(OWLPropertyDTO.DEFAULT_DATA_FLAVORS[0]);
	}

	@Override
	public boolean drop(Transferable data, double x, double y) throws Exception {
		Object dropped = data.getTransferData(OWLPropertyDTO.DEFAULT_DATA_FLAVORS[0]);
		if (!(dropped instanceof Collection)) {
			return false; // another plug-in's: the form of the data says only that it is a Java object
		}
		List<OWLProperty> properties = new ArrayList<OWLProperty>();
		for (Object one : (Collection<?>) dropped) {
			if (one instanceof OWLProperty) {
				properties.add((OWLProperty) one);
			}
		}
		return addAll(properties, new Point2D.Double(x, y)) > 0;
	}

	/**
	 * Adds a node for each property to the MFrag on the canvas and selects the first new one. A property that can't be a node, for
	 * example because its name is taken, doesn't stop the others; one note above the canvas names them all.
	 *
	 * @param place where the first one goes, or null for the middle of what the canvas shows
	 * @return how many were added
	 */
	int addAll(List<OWLProperty> properties, Point2D place) {
		if (properties.isEmpty() || context.isEditingPaused()) {
			return 0;
		}
		ResidentNode first = null;
		int added = 0;
		List<String> problems = new ArrayList<String>();
		for (OWLProperty property : properties) {
			String name = nodeName(property);
			ResidentNode taken = nodeCalled(name);
			if (taken != null) {
				problems.add(Texts.get("nameInMFrag", name, taken.getMFrag().getName()));
				continue;
			}
			try {
				ResidentNode node = add(property, name, place == null ? null : new Point2D.Double(place.getX(), place.getY() + added * STEP));
				first = first == null ? node : first;
				added++;
			} catch (MEBNException e) {
				problems.add(Texts.get("otherReason", name, e.getMessage()));
			}
		}
		if (first != null) {
			context.selectNode(first);
		}
		tell(added, problems);
		return added;
	}

	/** Says in the status line what was added, and in a note what wasn't. */
	private void tell(int added, List<String> problems) {
		int all = added + problems.size();
		if (problems.isEmpty()) {
			context.showNote(null, null); // the one about an earlier drop
		} else {
			context.showNote(all == 1 ? Texts.get("nodeNotAdded") : added == 0 ? Texts.get("noneAdded", all)
					: Texts.get(added == 1 ? "someAdded" : "severalAdded", added, all), reasons(problems));
		}
		if (added > 0) {
			String mfrag = context.getCurrentMFrag().getName();
			String said = added == 1 ? Texts.get("nodeAdded", mfrag) : Texts.get("nodesAdded", added, mfrag);
			context.say(problems.isEmpty() ? said : said + " "
					+ (problems.size() == 1 ? Texts.get("oneWasnt") : Texts.get("othersWerent", problems.size())));
		}
	}

	/** The first ones are enough to see what is wrong: a note with all of a long selection would hide the canvas. */
	private static String reasons(List<String> problems) {
		if (problems.size() <= NAMED + 1) { // "and 1 more" would take the room of the one it leaves out
			return String.join(" ", problems);
		}
		return String.join(" ", problems.subList(0, NAMED)) + " " + Texts.get("moreProblems", problems.size() - NAMED);
	}

	private ResidentNode nodeCalled(String name) {
		for (ResidentNode node : Ontologies.nodes(context.getModel())) {
			if (node.getName().equals(name)) {
				return node;
			}
		}
		return null;
	}

	/** <code>rdf:type</code> is the one name with a sign that a file can't have in a node's name; the link keeps the property. */
	private static String nodeName(OWLProperty property) {
		return Ontologies.name(property.getIRI()).replace(':', '_');
	}

	private ResidentNode add(OWLProperty property, String name, Point2D place) throws MEBNException {
		MultiEntityBayesianNetwork model = context.getModel();
		MFrag mfrag = context.getCurrentMFrag();
		ResidentNode node = PROWL2MEBNFactory.getInstance().createResidentNode(name, mfrag);
		node.setDescription(name);
		node.addPossibleValueLink(model.getBooleanStatesEntityContainer().getFalseStateEntity());
		node.addPossibleValueLink(model.getBooleanStatesEntityContainer().getTrueStateEntity());
		node.addPossibleValueLink(model.getBooleanStatesEntityContainer().getAbsurdStateEntity());
		node.setTypeOfStates(IResidentNode.BOOLEAN_RV_STATES);
		if (place == null) {
			context.addNode(node);
		} else {
			context.addNode(node, place.getX(), place.getY());
		}
		// after the node is in the model, so that a name that is refused leaves no link behind; and as an edit of its own, so
		// that what shows the links hears of it
		context.edit(() -> IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model, node, property.getIRI()));
		return node;
	}
}
