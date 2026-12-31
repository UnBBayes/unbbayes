package unbbayes.io.mebn.prowl2.owlapi;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.lang.ref.WeakReference;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

import javax.swing.SwingUtilities;

import unbbayes.gui.LoadWarningsDialog;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.io.LoadWarning;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.util.ResourceController;

/**
 * What a PR-OWL 2 reader left out of a model, or read in another way, in the language of the user (#3333).
 * The PR-OWL 2 plug-in and its text mode have a copy each, because neither depends on the other.
 */
public final class ReadingWarnings {

	/** {@link LoadWarning#getCode()}: a type is read without the type above it. */
	public static final String NO_PARENT = "TypeWithoutParent";

	/** {@link LoadWarning#getCode()}: the file makes several types one and the same, for example each below the other. */
	public static final String SAME_TYPE = "TypesReadWithoutTheirLinks";

	/** {@link LoadWarning#getCode()}: decision and utility nodes are read as ordinary nodes. */
	public static final String DECISION_NODES = "DecisionNodesReadAsOrdinary";

	/** {@link LoadWarning#getCode()}: a part of a context node's condition isn't in the file (#3564). */
	public static final String INCOMPLETE_CONDITION = "IncompleteCondition";

	/** {@link LoadWarning#getCode()}: the .ubf file ends too early (#3502). The words are those of MEBN's own reader. */
	public static final String UBF_INCOMPLETE = "UbfIncomplete";

	/** {@link LoadWarning#getCode()}: the .ubf file gives some entities, such as time steps, no place in their order (#3502). */
	public static final String ORDER_INCOMPLETE = "UbfOrderIncomplete";

	/** {@link LoadWarning#getCode()}: a state of a node can't be read (#3869). */
	public static final String STATE_LOST = "StateLost";

	/** {@link LoadWarning#getCode()}: one individual has several names, and each is read as an entity (#4267). */
	public static final String SEVERAL_NAMES = "IndividualWithSeveralNames";

	/** The classes and properties from whose statements the text mode draws no facts (#4994). */
	public static final String FACTS_NOT_USED = "FactsNotUsed";

	static final String NAMES_MORE = "UbfNamesMore";

	/** So many names are shown in a list at most. */
	private static final int LONGEST_LIST = 12;

	/** What was read for each model that is still in memory, for the notes on its page (#4794). */
	private static final Map<Graph, Reading> READINGS = new WeakHashMap<Graph, Reading>();

	private final List<LoadWarning> warnings = new ArrayList<LoadWarning>();

	/** @param arguments the names that the message of the code asks for */
	public void add(String code, Object... arguments) {
		add(null, code, arguments);
	}

	private void add(Node node, String code, Object... arguments) {
		LoadWarning warning = new Found(code, text(code, arguments), node, arguments);
		System.err.println(warning);
		warnings.add(warning);
	}

	/**
	 * Nothing is said about the mark of a utility node: no state is lost there, and {@link #DECISION_NODES} explains such a model.
	 *
	 * @param state the IRI of the state in the file; the user sees its name only
	 */
	public void addLostState(INode node, String state) {
		for (String ontology : IPROWL2ModelUser.DECISION_NAMESPACEURIS) {
			if (state.equals(ontology + "#" + IPROWL2ModelUser.UTILITY_MARK)) {
				return;
			}
		}
		add(node instanceof Node ? (Node) node : null, STATE_LOST, state.substring(state.lastIndexOf('#') + 1), node.getName());
	}

	static String text(String key, Object... arguments) {
		return MessageFormat.format(ResourceController.newInstance().getBundle(ReadingWarningsResources.class.getName(),
				Locale.getDefault(), ReadingWarnings.class.getClassLoader()).getString(key), arguments);
	}

	/** @return the names in one line; of a long list, the first ones and how many more there are */
	public static String list(Collection<String> names) {
		return list(", ", names);
	}

	/** @return as {@link #list(Collection)}, with this between the names */
	static String list(String between, Collection<String> names) {
		int shown = names.size() > LONGEST_LIST ? LONGEST_LIST - 1 : names.size();
		String first = String.join(between, new ArrayList<String>(names).subList(0, shown));
		return shown == names.size() ? first : text(NAMES_MORE, first, names.size() - shown);
	}

	/** @return a copy, in the order in which they were found */
	public List<LoadWarning> getAll() {
		return new ArrayList<LoadWarning>(warnings);
	}

	/**
	 * Keeps the warnings for the notes on the model's page ({@link ReadingNotes}), and shows them in the core's dialog when
	 * the main window of UnBBayes is open and the window of the model didn't take them: the classic editor doesn't. A program
	 * without that window calls {@code getLoadWarnings()}.
	 *
	 * @param model    what was read from the file
	 * @param file     the file that was opened
	 * @param warnings what the reader has to say
	 */
	public static void show(Graph model, File file, Collection<LoadWarning> warnings) {
		keep(model, file, warnings);
		if (warnings.isEmpty() || GraphicsEnvironment.isHeadless() || UnBBayesFrame.getIUnBBayes() == null) {
			return;
		}
		SwingUtilities.invokeLater(() -> { // the window of the model is built by then
			List<LoadWarning> shown = forTheDialog(model, warnings);
			if (!shown.isEmpty()) {
				showDialog(file, shown);
			}
		});
	}

	static synchronized void keep(Graph model, File file, Collection<LoadWarning> warnings) {
		List<LoadWarning> noted = withoutThoseOfMebn(warnings);
		if (noted.isEmpty()) {
			READINGS.remove(model);
		} else {
			for (LoadWarning warning : noted) {
				if (model instanceof MultiEntityBayesianNetwork && warning instanceof Found && ORDER_INCOMPLETE.equals(warning.getCode())) {
					((Found) warning).findUnplaced((MultiEntityBayesianNetwork) model);
				}
			}
			READINGS.put(model, new Reading(file, noted));
		}
	}

	/** @return what the dialog still has to say: nothing when the notes on the model's page say it */
	static synchronized List<LoadWarning> forTheDialog(Graph model, Collection<LoadWarning> warnings) {
		Reading reading = READINGS.get(model);
		return reading != null && reading.noted ? new ArrayList<LoadWarning>() : withoutThoseOfMebn(warnings);
	}

	/** @return the warnings of a model, or null when its reader had none */
	static synchronized Reading reading(Graph model) {
		return READINGS.get(model);
	}

	/** Marks warnings as said on the model's page, so that the window doesn't say them again. */
	static synchronized void saidOnThePage(Reading reading) {
		reading.noted = true;
	}

	static void showDialog(File file, List<LoadWarning> shown) {
		new LoadWarningsDialog(UnBBayesFrame.getIUnBBayes(), file, shown).setVisible(true);
	}

	/**
	 * Leaves out the incomplete conditions: MEBN 1.24.0 and later, which this plug-in needs, tell the user about them
	 * when the window opens, whatever read the model. Shown here too, they would come twice (#3958).
	 */
	static List<LoadWarning> withoutThoseOfMebn(Collection<LoadWarning> warnings) {
		List<LoadWarning> shown = new ArrayList<LoadWarning>(warnings);
		shown.removeIf(warning -> INCOMPLETE_CONDITION.equals(warning.getCode()));
		return shown;
	}

	/** What a reader had to say about one model. */
	static final class Reading {
		final File file;
		final List<LoadWarning> warnings;
		/** Whether a window says it on the model's page. */
		private boolean noted;

		private Reading(File file, List<LoadWarning> warnings) {
			this.file = file;
			this.warnings = warnings;
		}
	}

	/** A warning with the names in it, and the node that it is about. The node is held weakly: the model is the key. */
	static final class Found extends LoadWarning {

		private static final long serialVersionUID = 1L;

		private final transient WeakReference<Node> node;
		private final transient Object[] names;

		private Found(String code, String message, Node node, Object[] names) {
			super(code, message);
			this.node = new WeakReference<Node>(node);
			this.names = names;
		}

		Node node() {
			return node.get();
		}

		Object[] names() {
			return names;
		}

		/** The entities that the file left without a place, right after it was read; null when the model has no such type. */
		private transient List<WeakReference<ObjectEntityInstance>> unplaced;

		/** The type of those entities: held itself, because the user may rename it. */
		private transient WeakReference<ObjectEntity> orderedType;

		private void findUnplaced(MultiEntityBayesianNetwork model) {
			ObjectEntity type = model.getObjectEntityContainer().getObjectEntityByName(String.valueOf(names[0]));
			if (type != null) {
				orderedType = new WeakReference<ObjectEntity>(type);
				unplaced = new ArrayList<WeakReference<ObjectEntityInstance>>();
				for (ObjectEntityInstance instance : type.getInstanceList()) {
					if (hasNoPlace(instance)) {
						unplaced.add(new WeakReference<ObjectEntityInstance>(instance));
					}
				}
			}
		}

		/** @return the names of those that still have no place, or null when the model can't tell */
		List<String> stillUnplaced(MultiEntityBayesianNetwork model) {
			if (unplaced == null) {
				return null;
			}
			ObjectEntity type = orderedType.get();
			if (type == null || !model.getObjectEntityContainer().getListEntity().contains(type)) {
				type = null; // the type was deleted
			}
			List<String> left = new ArrayList<String>();
			for (WeakReference<ObjectEntityInstance> reference : unplaced) {
				ObjectEntityInstance instance = reference.get();
				// an only entity has nothing to be before or after
				if (instance != null && type != null && type.getInstanceList().size() > 1
						&& type.getInstanceList().contains(instance) && hasNoPlace(instance)) {
					left.add(instance.getName());
				}
			}
			Collections.sort(left);
			return left;
		}

		private static boolean hasNoPlace(ObjectEntityInstance instance) {
			return instance instanceof ObjectEntityInstanceOrdereable && ((ObjectEntityInstanceOrdereable) instance).getPrev() == null
					&& ((ObjectEntityInstanceOrdereable) instance).getProc() == null;
		}
	}
}
