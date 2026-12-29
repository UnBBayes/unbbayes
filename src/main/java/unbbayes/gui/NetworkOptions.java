package unbbayes.gui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;
import java.util.Set;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;

import unbbayes.controller.NetworkController;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.gui.table.IPagedGUIPotentialTableFactory;
import unbbayes.prs.INode;
import unbbayes.util.Debug;
import unbbayes.util.PercentText;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;
import unbbayes.util.extension.dto.IInferenceAlgorithmOptionPanelDataTransferObject;
import unbbayes.util.extension.manager.CoreInferenceAlgorithmOptionPanelPluginManager;

/**
 * What a network's window keeps for its options in Core 5.0 (#3000): the algorithms with their settings, what
 * <i>Restore defaults</i> brings back, and the decimals. {@link OptionsDialog} shows it, and is made anew each time.
 */
class NetworkOptions {

	/** An algorithm that can be chosen. */
	static final class Algorithm {
		/** its settings; Core or a plug-in made it */
		final InferenceAlgorithmOptionPanel panel;
		final boolean fromPlugIn;
		/** what its settings said before anybody changed them */
		final FieldValues defaults;

		Algorithm(InferenceAlgorithmOptionPanel panel, boolean fromPlugIn) {
			this.panel = panel;
			this.fromPlugIn = fromPlugIn;
			this.defaults = FieldValues.of(panel);
		}

		String getName() {
			return String.valueOf(panel.getInferenceAlgorithm().getName());
		}

		/** Lets the panel read its algorithm again. Some panels change their algorithm at once, and some do nothing here. */
		void takeBack() {
			try {
				panel.revertChanges();
			} catch (Exception e) {
				Debug.println(getClass(), "Could not take back the settings of " + getName(), e);
			}
		}

		/** @return whether these are the settings of Core's own junction tree, not of a plug-in's that is made from it */
		boolean isCoreJunctionTree() {
			return panel.getClass() == JunctionTreeOptionPanel.class;
		}

		/**
		 * @return what it is good for, in one line; null if it doesn't say. Core's texts have a line for some algorithms, by
		 *         class; the others give their description
		 */
		String getLine(ResourceBundle words) {
			IInferenceAlgorithm algorithm = panel.getInferenceAlgorithm();
			String line;
			try {
				line = words.getString("optionsLine." + algorithm.getClass().getName());
			} catch (MissingResourceException none) {
				line = algorithm.getDescription();
			}
			line = line == null ? "" : line.trim().replaceAll("\\s+", " ");
			if (line.isEmpty() || line.equals(getName())) {
				return null;
			}
			line = line.matches(".*[.!?]") ? line : line + ".";
			return fromPlugIn ? line + " " + words.getString("optionsFromPlugIn") : line;
		}
	}

	private final List<Algorithm> algorithms = new ArrayList<Algorithm>();
	private final NetworkController controller;
	/** What the window had when its options were opened first: today's <i>Reset</i> goes back there too. */
	final boolean defaultLog, defaultGrouped, defaultFirstColumn, defaultPaged;
	private PercentText percent = new PercentText();
	private int decimals = 1;

	NetworkOptions(NetworkController controller) {
		this.controller = controller;
		defaultLog = controller.getSingleEntityNetwork().isCreateLog();
		defaultGrouped = controller.getSENController().isToGroupCPTHeaders();
		defaultFirstColumn = controller.getScreen().getNetWindowEdition().isUseFloatingColumn();
		defaultPaged = isPaged();
	}

	/** The networks of the MSBN plug-in, by name, because Core doesn't have the class. */
	private static final String SECTION = "unbbayes.prs.msbn.SubNetwork";

	/** @return whether the network is a section of a larger one. Only all sections together give right numbers, so it has no choice of algorithm */
	boolean isSection() {
		for (Class<?> each = controller.getSingleEntityNetwork().getClass(); each != null; each = each.getSuperclass()) {
			if (each.getName().equals(SECTION)) {
				return true;
			}
		}
		return false;
	}

	boolean isPaged() {
		return controller.getSENController().getGUIPotentialTableFactory() instanceof IPagedGUIPotentialTableFactory;
	}

	int getDecimals() {
		return decimals;
	}

	void setDecimals(int decimals) {
		percent = new PercentText(decimals, Locale.getDefault());
		this.decimals = decimals;
	}

	PercentText getPercentText() {
		return percent;
	}

	/**
	 * @return Core's algorithms and then those of the plug-ins, each by name. A plug-in that was loaded since the last time is
	 *         there too. The others keep what their fields say, but show the nodes that the network has now
	 */
	List<Algorithm> getAlgorithms() {
		for (Algorithm each : algorithms) {
			showTheNodesOfNow(each);
		}
		CoreInferenceAlgorithmOptionPanelPluginManager manager = CoreInferenceAlgorithmOptionPanelPluginManager.newInstance();
		try {
			if (manager.getAllLoadedPluginOptionPanelClasses() == null || manager.getAllLoadedPluginOptionPanelClasses().isEmpty()) {
				manager.reloadPlugin();
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Could not load the algorithms of plug-ins", e);
		}
		add(manager.loadDefaultAlgorithms(), false); // first, so that they never count as a plug-in's
		if (manager.getAllLoadedPluginOptionPanelClasses() != null) {
			add(manager.getAllLoadedPluginOptionPanelClasses(), true);
		}
		java.text.Collator collator = java.text.Collator.getInstance();
		algorithms.sort((a, b) -> a.fromPlugIn != b.fromPlugIn ? (a.fromPlugIn ? 1 : -1)
				: collator.compare(a.getName(), b.getName()));
		return new ArrayList<Algorithm>(algorithms);
	}

	/**
	 * Some settings list the nodes of the network, as those of <i>Maximum a Posteriori</i> do. UnBBayes 4 makes the panels anew
	 * each time; here they are kept, so their nodes would get old.
	 */
	private void showTheNodesOfNow(Algorithm algorithm) {
		FieldValues said = FieldValues.of(algorithm.panel);
		algorithm.takeBack(); // makes such a list again
		for (JComboBox<?> each : said.getChoices()) { // the Bayes factor's choice of a node; taking back leaves it as it is
			chooseFromTheNodesOfNow(each);
		}
		said.restore(); // what was typed for an algorithm that isn't in use stays too
	}

	/** Gives a choice of nodes the network's nodes, and leaves any other choice alone. The chosen node stays if it is still there. */
	private void chooseFromTheNodesOfNow(JComboBox<?> choice) {
		Set<Object> offered = new HashSet<Object>();
		for (int i = 0; i < choice.getItemCount(); i++) {
			if (!(choice.getItemAt(i) instanceof INode)) {
				return;
			}
			offered.add(choice.getItemAt(i));
		}
		List<? extends INode> nodes = controller.getNetwork().getNodes();
		if (offered.isEmpty() || nodes.size() == offered.size() && offered.containsAll(nodes)) {
			return; // a new name shows by itself, because the choice holds the nodes
		}
		Object chosen = choice.getSelectedItem();
		@SuppressWarnings("unchecked") // it holds nothing but nodes
		JComboBox<INode> ofNodes = (JComboBox<INode>) choice;
		ofNodes.setModel(new DefaultComboBoxModel<INode>(nodes.toArray(new INode[0]))); // chooses the first
		if (chosen == null || nodes.contains(chosen)) {
			ofNodes.setSelectedItem(chosen);
		}
	}

	private void add(Collection<? extends IInferenceAlgorithmOptionPanelDataTransferObject> loaded, boolean fromPlugIn) {
		for (IInferenceAlgorithmOptionPanelDataTransferObject each : loaded) {
			add(each.getOptionPanelClass(), fromPlugIn);
		}
	}

	/** Adds an algorithm by the class of its settings, unless it is there already. A plug-in that fails is left out. */
	void add(Class<? extends InferenceAlgorithmOptionPanel> settings, boolean fromPlugIn) {
		for (Algorithm each : algorithms) {
			if (each.panel.getClass().equals(settings)) {
				return;
			}
		}
		try {
			InferenceAlgorithmOptionPanel panel = settings.getDeclaredConstructor().newInstance();
			try {
				panel.setMediator(controller);
			} catch (Exception | LinkageError e) { // the algorithm can still be chosen, as in UnBBayes 4
				Debug.println(getClass(), "Could not give the window to " + settings, e);
			}
			Algorithm algorithm = new Algorithm(panel, fromPlugIn);
			algorithm.getName(); // one without an algorithm fails here, and not when the window is open
			algorithms.add(algorithm);
		} catch (Exception | LinkageError e) {
			Debug.println(getClass(), "Could not use the algorithm of " + settings, e);
		}
	}
}
