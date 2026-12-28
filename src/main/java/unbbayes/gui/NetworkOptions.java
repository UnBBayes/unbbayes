package unbbayes.gui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

import unbbayes.controller.NetworkController;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.gui.table.IPagedGUIPotentialTableFactory;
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
final class NetworkOptions {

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
	final boolean defaultLog, defaultGrouped, defaultFirstColumn, defaultPaged, defaultDescriptions;
	private PercentText percent = new PercentText();
	private int decimals = 1;

	NetworkOptions(NetworkController controller) {
		this.controller = controller;
		defaultLog = controller.getSingleEntityNetwork().isCreateLog();
		defaultGrouped = controller.getSENController().isToGroupCPTHeaders();
		defaultFirstColumn = controller.getScreen().getNetWindowEdition().isUseFloatingColumn();
		defaultPaged = isPaged();
		defaultDescriptions = isWithDescriptions();
	}

	boolean isPaged() {
		return controller.getSENController().getGUIPotentialTableFactory() instanceof IPagedGUIPotentialTableFactory;
	}

	boolean isWithDescriptions() {
		return controller.getScreen().getGraphPane().getLabelUpdaterChain().contains(GraphPane.UPDATE_LABEL_WITH_DESCRIPTION);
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
	 *         there too, and the others keep their settings
	 */
	List<Algorithm> getAlgorithms() {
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
