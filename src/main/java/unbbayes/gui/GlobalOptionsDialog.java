package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.util.Collection;
import java.util.Collections;
import java.util.EventObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.border.TitledBorder;

import org.java.plugin.PluginManager;

import unbbayes.controller.NetworkController;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.gui.table.GUIPotentialTableFactoryImpl;
import unbbayes.gui.table.IPagedGUIPotentialTableFactory;
import unbbayes.gui.table.PagedGUIPotentialTableFactoryImpl;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;
import unbbayes.util.extension.dto.IInferenceAlgorithmOptionPanelDataTransferObject;
import unbbayes.util.extension.manager.CoreInferenceAlgorithmOptionPanelPluginManager;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * Class responsible for general configurations, like node color, size,
 * algorithm to use for compilation, etc.
 *
 * @author Rommel N. Carvalho (rommel.carvalho@gmail.com)
 * @author Michael S. Onishi
 * @created 27 of June 2001
 * @see JDialog
 */
public class GlobalOptionsDialog extends JDialog {

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;

	private NetworkController controller;

	/**
	 * Reloads algorithm plugins when plugins are reloaded. Registered with
	 * {@link UnBBayesPluginContextHolder#addWeakListener(UnBBayesPluginContextHolder.OnReloadActionListener)},
	 * so this field is what keeps it alive while this dialog is alive (and the
	 * singleton holder does not keep closed dialogs alive).
	 */
	private UnBBayesPluginContextHolder.OnReloadActionListener pluginReloadListener;

	private JTabbedPane jtp;

	private JPanel confirmationPanel;

	private JPanel miscellaneousPanel;

	private JComponent algorithmMainPanel;

	private JPanel algorithmRadioPanel;

	private JButton confirm;

	private JButton restore;

	private JButton cancel;

	private JCheckBox createLog;

	private boolean createLogBoolean;

	private ButtonGroup algorithmGroup;

	private JComponent algorithmOptionPane;

	/** The algorithms and their option panels. Radio buttons, not radio menu items: a menu item shows its dot only
	 * when selected, so the other choices looked like plain labels (#552). */
	private Map<JRadioButton, InferenceAlgorithmOptionPanel> algorithmToOptionMap = new LinkedHashMap<JRadioButton, InferenceAlgorithmOptionPanel>();

//    private String pluginDirectory = "plugins";
//    private PluginManager pluginManager;
//    private String pluginCoreID = "unbbayes.util.extension.core";
//    private String algorithmExtensionPoint = "InferenceAlgorithm";

	/** Load resource file from this package */
	@SuppressWarnings("deprecation")
	private static ResourceBundle resource = unbbayes.util.ResourceController
			.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());

	private UnBBayesPluginContextHolder unbbayesPluginContextHolder = UnBBayesPluginContextHolder
			.newInstance();

	private JCheckBox groupCPTHeader;

	private boolean groupCPTHeaderBoolean;

	private boolean isToUseFloatingCPTColumn;

	private JCheckBox useFloatingCPTColumnCheckBox;

	private CoreInferenceAlgorithmOptionPanelPluginManager algorithmOptionPanelPluginManager = CoreInferenceAlgorithmOptionPanelPluginManager
			.newInstance();

	private JCheckBox useDescriptionLabelCheckBox;

	private JCheckBox usePagedCPTCheckBox;

	/**
	 * Constroi a estrutura da janela que mostra as opcoes globais
	 *
	 * @param a
	 *            rede a ser configurada (<code>TDesenhaRede</code>)
	 */
	public GlobalOptionsDialog(NetworkController con) {
		super(new Frame(), resource.getString("globalOptionTitle"), true);
		Container contentPane = getContentPane();
		setSize(550, 470);
		setResizable(true);
		this.controller = con;

		createLog = new JCheckBox(resource.getString("createLogLabel"));

		algorithmGroup = new ButtonGroup();

		// set up plugins (algorithms) and fill map (this map associates radio
		// button, its additional options and algorithm)
		this.setAlgorithmToOptionMap(this.loadAlgorithmsAsPlugins());

		// create log
		createLogBoolean = controller.getSingleEntityNetwork().isCreateLog();

		// store initial (default) value of checkbox to group cpt headers (so
		// that we can restore later)
		setGroupCPTHeaderBoolean(
				controller.getSENController().isToGroupCPTHeaders());

		// similarly, store initial value of checkbox to float 1st column of CPT

		setToUseFloatingCPTColumn(controller.getScreen().getNetWindowEdition()
				.isUseFloatingColumn());

		jtp = new JTabbedPane();
		confirmationPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
		miscellaneousPanel = new JPanel(new GridLayout(0, 1, 10, 10));
		algorithmMainPanel = new JSplitPane(JSplitPane.VERTICAL_SPLIT);

		// one algorithm per row, so that no name is cut (#532)
		algorithmRadioPanel = new JPanel(new GridLayout(0, 1));
		algorithmRadioPanel.setBorder(
				new TitledBorder(resource.getString("availableAlgorithms")));

		algorithmOptionPane = new JPanel(new FlowLayout(FlowLayout.LEADING));
		algorithmOptionPane.setBorder(
				new TitledBorder(resource.getString("algorithmParameters")));

		confirm = new JButton(resource.getString("confirmLabel"));
		confirm.setToolTipText(resource.getString("confirmToolTip"));
		confirmationPanel.add(confirm);
		confirm.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {

				controller.getSingleEntityNetwork()
						.setCreateLog(createLog.isSelected());
				controller.getSENController()
						.setToGroupCPTHeaders(getGroupCPTHeader().isSelected());
				controller.getScreen().getNetWindowEdition()
						.setUseFloatingColumn(
								getUseFloatingCPTColumnCheckBox().isSelected());

				// handle the label configuration
				if (getUseDescriptionLabelCheckBox().isSelected()) {
					// use a command to update the label with descriptions
					controller.getScreen().getGraphPane()
							.setLabelUpdaterChain(Collections.singletonList(
									GraphPane.UPDATE_LABEL_WITH_DESCRIPTION));
				} else {
					// use the default command to update the labels
					controller.getScreen().getGraphPane()
							.setLabelUpdaterChain(Collections.singletonList(
									GraphPane.UPDATE_LABEL_WITH_NAME));
				}

				if (usePagedCPTCheckBox.isSelected()) {
					controller.getSENController().setGUIPotentialTableFactory(
							new PagedGUIPotentialTableFactoryImpl());

					// disable floating column
					controller.getScreen().getNetWindowEdition()
							.setUseFloatingColumn(false);
				} else {
					controller.getSENController().setGUIPotentialTableFactory(
							new GUIPotentialTableFactoryImpl());
				}

				// commit changes (made at each option panel) on inference
				// algorithm
				InferenceAlgorithmOptionPanel currentPanel = getSelectedAlgorithmOptionPanel();
				if (currentPanel != null && !controller.getSENController()
						.refusesChoice(currentPanel.getInferenceAlgorithm())) {
					try {
						currentPanel.commitChanges();

						// updating the inference algorithm referenced by
						// controller
						controller.setInferenceAlgorithm(
								currentPanel.getInferenceAlgorithm());
					} catch (Exception exc) {
						Debug.println(getClass(), "Error committing changes",
								exc);
						JOptionPane.showMessageDialog(GlobalOptionsDialog.this,
								resource.getString("operationFail") + ": "
										+ exc.getMessage(),
								resource.getString("error"),
								JOptionPane.ERROR_MESSAGE);
					}
				}

				setVisible(false);
				dispose();
			}
		});

		restore = new JButton(resource.getString("resetLabel"));
		restore.setToolTipText(resource.getString("resetToolTip"));
		confirmationPanel.add(restore);
		restore.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				// reverting changes on algorithm plugins
				InferenceAlgorithmOptionPanel selectedAlgorithmOptionPanel = getSelectedAlgorithmOptionPanel();
				if (selectedAlgorithmOptionPanel != null) {
					try {
						selectedAlgorithmOptionPanel.revertChanges();
					} catch (Exception exc) {
						Debug.println(getClass(), "Error reverting changes",
								exc);
						JOptionPane.showMessageDialog(GlobalOptionsDialog.this,
								resource.getString("operationFail") + ": "
										+ exc.getMessage(),
								resource.getString("error"),
								JOptionPane.ERROR_MESSAGE);
					}
				}
				
				// setting to null will reset command to update the labels
				controller.getScreen().getGraphPane()
						.setLabelUpdaterChain(null);

				controller.getSingleEntityNetwork()
						.setCreateLog(createLogBoolean);
				createLog.setSelected(createLogBoolean);
				createLog.updateUI();
				createLog.repaint();

				controller.getSENController()
						.setToGroupCPTHeaders(isGroupCPTHeaderBoolean());
				groupCPTHeader.setSelected(isGroupCPTHeaderBoolean());
				groupCPTHeader.updateUI();
				groupCPTHeader.repaint();

				controller.getScreen().getNetWindowEdition()
						.setUseFloatingColumn(isToUseFloatingCPTColumn());
				useFloatingCPTColumnCheckBox
						.setSelected(isToUseFloatingCPTColumn());
				useFloatingCPTColumnCheckBox.updateUI();
				useFloatingCPTColumnCheckBox.repaint();

				repaint();
			}
		});

		cancel = new JButton(resource.getString("cancelLabel"));
		cancel.setToolTipText(resource.getString("cancelToolTip"));
		confirmationPanel.add(cancel);
		cancel.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {

				// reverting changes on algorithm plugins
				InferenceAlgorithmOptionPanel selectedAlgorithmOptionPanel = getSelectedAlgorithmOptionPanel();
				if (selectedAlgorithmOptionPanel != null) {
					try {
						selectedAlgorithmOptionPanel.revertChanges();
					} catch (Exception exc) {
						Debug.println(getClass(), "Error reverting changes",
								exc);
						JOptionPane.showMessageDialog(GlobalOptionsDialog.this,
								resource.getString("operationFail") + ": "
										+ exc.getMessage(),
								resource.getString("error"),
								JOptionPane.ERROR_MESSAGE);
					}
				}

				useDescriptionLabelCheckBox.setSelected(controller.getScreen().getGraphPane()
						.getLabelUpdaterChain()
						.contains(GraphPane.UPDATE_LABEL_WITH_DESCRIPTION));

				usePagedCPTCheckBox.setSelected(controller.getSENController()
						.getGUIPotentialTableFactory() instanceof IPagedGUIPotentialTableFactory);

				setVisible(false);
				dispose();
			}
		});

		miscellaneousPanel.add(createLog);
		
		// handling the check box to group CPT headers by default.
		groupCPTHeader = new JCheckBox(
				resource.getString("groupCPTHeaderLabel"),
				controller.getSENController().isToGroupCPTHeaders());
		miscellaneousPanel.add(groupCPTHeader);

		useFloatingCPTColumnCheckBox = new JCheckBox(
				resource.getString("floatingColumnLabel"),
				controller.getScreen().getNetWindowEdition()
						.isUseFloatingColumn());
		miscellaneousPanel.add(useFloatingCPTColumnCheckBox);

		useDescriptionLabelCheckBox = new JCheckBox(
				resource.getString("descriptionLabelCheckBoxLabel"),
				controller.getScreen().getGraphPane().getLabelUpdaterChain()
						.contains(GraphPane.UPDATE_LABEL_WITH_DESCRIPTION));
		miscellaneousPanel.add(useDescriptionLabelCheckBox);
		

		usePagedCPTCheckBox = new JCheckBox(
				resource.getString("usePagedCPTCheckBoxLabel"),
				controller.getSENController().getGUIPotentialTableFactory() instanceof IPagedGUIPotentialTableFactory);
		miscellaneousPanel.add(usePagedCPTCheckBox);
		usePagedCPTCheckBox.addItemListener(new ItemListener() {
			@Override
			public void itemStateChanged(ItemEvent e) {
				if (e.getID() != ItemEvent.ITEM_STATE_CHANGED) {
					return;
				}
				// disable grouping if CPT paging is on
				if (groupCPTHeader != null) {
					groupCPTHeader.setEnabled(!usePagedCPTCheckBox.isSelected());
				}
				// disable floating column if CPT paging is on
				if (useFloatingCPTColumnCheckBox != null) {
					useFloatingCPTColumnCheckBox.setEnabled(!usePagedCPTCheckBox.isSelected());
				}
			}
		});

		// adding radio buttons to the same radio button group (algorithmGroup)
		// and same panel (algorithmRadioPanel)
		for (JRadioButton radioItem : this.getAlgorithmToOptionMap()
				.keySet()) {
			algorithmGroup.add(radioItem);
			algorithmRadioPanel.add(radioItem);
		}

		// adding radio buttons panel to the top of algorithm tab
//        algorithmMainPanel.add(algorithmRadioPanel, BorderLayout.NORTH);
		algorithmMainPanel.add(new JScrollPane(algorithmRadioPanel));

		// adding the option pane for the selected algorithm.
		Component currentOptionPanel = this.getSelectedAlgorithmOptionPanel();
		if (currentOptionPanel != null) {
			algorithmOptionPane.add(currentOptionPanel);
		}
//        algorithmMainPanel.add(algorithmOptionPane, BorderLayout.CENTER);
		algorithmMainPanel.add(algorithmOptionPane);

		// registers the "reload action" to the UnBBayesPluginContextHolder, so
		// that when we press the
		// "reload plugin" button, inference algorithm's plugins are reloaded as
		// well.
		// A new dialog is created each time the options are opened, so the
		// listener is kept in a field and added weakly: a strong listener in
		// the singleton holder would leak every dialog ever opened (issue #35).
		pluginReloadListener = new UnBBayesPluginContextHolder.OnReloadActionListener() {
			public void onReload(EventObject eventObject) {
				reloadPlugins();
			}
		};
		UnBBayesPluginContextHolder.newInstance()
				.addWeakListener(pluginReloadListener);

		jtp.addTab(resource.getString("algorithmTab"), algorithmMainPanel);
		jtp.addTab(resource.getString("miscellaneousTab"),
				new JScrollPane(miscellaneousPanel));
		contentPane.add(jtp, BorderLayout.CENTER);
		contentPane.add(confirmationPanel, BorderLayout.SOUTH);
	}

	/**
	 * Reloads plugin algorithms
	 */
	protected void reloadPlugins() {
		// load new algorithms as new map
		Map<JRadioButton, InferenceAlgorithmOptionPanel> newMap = loadAlgorithmsAsPlugins();

		// adding the plugins if they were not already added
		for (JRadioButton radioItem : newMap.keySet()) {
			if (!this.isAlreadyLoaded(newMap.get(radioItem))) {
				// if this plugin was not loaded before, add it
				this.algorithmGroup.add(radioItem);
				this.getAlgorithmRadioPanel().add(radioItem);
			}
		}

		// update the map (we use putAll because newMap may be smaller than the
		// old one)
		this.getAlgorithmToOptionMap().putAll(newMap);
	}

	/**
	 * Tells us if the option panel is already loaded as plugin
	 * 
	 * @param optionPanel
	 * @return
	 */
	private boolean isAlreadyLoaded(InferenceAlgorithmOptionPanel optionPanel) {
		if (this.getAlgorithmToOptionMap().containsValue(optionPanel)) {
			// if the panel instance itself was loaded, return true
			return true;
		}
		// perform class equivalency to determine if an algorithm with same
		// class was already loaded
		for (InferenceAlgorithmOptionPanel loadedPanels : this
				.getAlgorithmToOptionMap().values()) {
			if (loadedPanels.getClass().equals(optionPanel.getClass())) {
				// a panel using same class was loaded
				return true;
			}
		}
		// this panel was never loaded
		return false;
	}

	/**
	 * Changes the {@link #getAlgorithmOptionPane()}'s content to
	 * currentOptionPanel.
	 * 
	 * @param currentOptionPanel
	 */
	protected void setCurrentAlgorithmOptionPanel(
			Component currentOptionPanel) {
		// clear algorithm scroll pane and refills it with the current option
		// panel
		this.getAlgorithmOptionPane().removeAll();
		this.getAlgorithmOptionPane().add(currentOptionPanel);
		currentOptionPanel.setVisible(true);
		this.repaint();
	}

	/**
	 * Use the plugin framework to load algorithms and fill radio button and its
	 * option panel
	 * 
	 * @return
	 */
	protected Map<JRadioButton, InferenceAlgorithmOptionPanel> loadAlgorithmsAsPlugins() {

		Map<JRadioButton, InferenceAlgorithmOptionPanel> ret = new HashMap<JRadioButton, InferenceAlgorithmOptionPanel>();

		// we assume the plugins are already published at
		// UnBBayesFrame#loadPlugins(), so, we do not have to republish them.
		try {

			Collection<IInferenceAlgorithmOptionPanelDataTransferObject> loadedPanelClasses = getAlgorithmOptionPanelPluginManager()
					.getAllLoadedPluginOptionPanelClasses();
			if (loadedPanelClasses == null || loadedPanelClasses.isEmpty()) {
				// try reloading
				Debug.println(getClass(),
						"Reloading inference algorithm option panel plug-ins...");
				getAlgorithmOptionPanelPluginManager().reloadPlugin();
				loadedPanelClasses = getAlgorithmOptionPanelPluginManager()
						.getAllLoadedPluginOptionPanelClasses();
			}
			if (loadedPanelClasses == null) {
				Debug.println(getClass(),
						"No inference algorithm option panel plug-ins found.");
				return Collections.emptyMap();
			}

			// iterate over the loaded extensions\
			for (IInferenceAlgorithmOptionPanelDataTransferObject dto : loadedPanelClasses) {
				try {

					// Instantiating plug-in object
					InferenceAlgorithmOptionPanel algorithmOptionPanel = dto
							.getOptionPanelClass().newInstance();

					// update mediator of algorithmOptionPanel
					try {
						algorithmOptionPanel.setMediator(controller);
					} catch (Throwable e) {
						Debug.println(this.getClass(),
								"Could not set mediator for "
										+ algorithmOptionPanel,
								e);
					}

					// creating the radio buttons
					// we assume algorithm equality as class equality (if 2
					// algorithms uses the same class, we assume they are the
					// same algorithm)
					JRadioButton radio = new JRadioButton(
							algorithmOptionPanel.getInferenceAlgorithm()
									.getName(),
							(controller.getInferenceAlgorithm() != null)
									&& (controller.getInferenceAlgorithm()
											.getClass()
											.equals(algorithmOptionPanel
													.getInferenceAlgorithm()
													.getClass())));
					radio.setToolTipText(algorithmOptionPanel
							.getInferenceAlgorithm().getDescription());

					// filling the return
					ret.put(radio, algorithmOptionPanel);
				} catch (Throwable e) {
					Debug.println(getClass(), "Error processing extension", e);
					continue;
				}
			}

			// creating action listener for each radio buttons in order to open
			// the option panel when a radio button is choosen
			for (JRadioButton radio : ret.keySet()) {
				radio.addActionListener(
						new PluginRadioButtonListener(ret.get(radio)));
			}
		} catch (Throwable t) {
			Debug.println(this.getClass(),
					"Error filling Inference Algorithm's plugins", t);
		}

		return sortByName(ret);
	}

	/**
	 * @param algorithms : radio button -> option panel of each algorithm.
	 * @return a copy that iterates in the alphabetical order of the algorithm
	 *         names (ignoring case and accents), so the dialog lists them in the same order
	 *         in every run (#532).
	 */
	static Map<JRadioButton, InferenceAlgorithmOptionPanel> sortByName(
			Map<JRadioButton, InferenceAlgorithmOptionPanel> algorithms) {
		final java.text.Collator collator = java.text.Collator.getInstance();
		collator.setStrength(java.text.Collator.PRIMARY);
		List<Map.Entry<JRadioButton, InferenceAlgorithmOptionPanel>> entries = new ArrayList<Map.Entry<JRadioButton, InferenceAlgorithmOptionPanel>>(
				algorithms.entrySet());
		Collections.sort(entries, new Comparator<Map.Entry<JRadioButton, InferenceAlgorithmOptionPanel>>() {
			public int compare(Map.Entry<JRadioButton, InferenceAlgorithmOptionPanel> a,
					Map.Entry<JRadioButton, InferenceAlgorithmOptionPanel> b) {
				int byName = collator.compare(String.valueOf(a.getKey().getText()),
						String.valueOf(b.getKey().getText()));
				if (byName != 0) {
					return byName;
				}
				// same name at this strength: break the tie by the panel class, so the order is stable
				return className(a.getValue()).compareTo(className(b.getValue()));
			}
		});
		Map<JRadioButton, InferenceAlgorithmOptionPanel> sorted = new LinkedHashMap<JRadioButton, InferenceAlgorithmOptionPanel>();
		for (Map.Entry<JRadioButton, InferenceAlgorithmOptionPanel> entry : entries) {
			sorted.put(entry.getKey(), entry.getValue());
		}
		return sorted;
	}

	private static String className(InferenceAlgorithmOptionPanel panel) {
		return panel == null ? "" : panel.getClass().getName();
	}

	/**
	 * Returns a map (radio button -> respective InferenceAlgorithmOptionPanel)
	 * for those "default" algorithms, Those algorithms are treated like
	 * plugins, but they are not actually inside plugins directory. Contents:
	 * {Junction Tree, Likelihood, gibbs, gaussian mixture}.
	 * 
	 * @return map of default plugins (usually, the default plugins are core
	 *         classes).
	 * @deprecated this is done in {@link #loadAlgorithmsAsPlugins()} already.
	 *             Default algorithms are automatically loaded by
	 *             {@link #getAlgorithmOptionPanelPluginManager()}
	 */
	@Deprecated
	protected Map<JRadioButton, InferenceAlgorithmOptionPanel> getDefaultAlgorithms() {

		Map<JRadioButton, InferenceAlgorithmOptionPanel> ret = new HashMap<JRadioButton, InferenceAlgorithmOptionPanel>();
		JRadioButton radio = null; // key of the map
		InferenceAlgorithmOptionPanel algorithmOptionPanel = null; // the mapped
																	// object

		// we assume algorithm equality as class equality (if 2 algorithms uses
		// the same class, we assume they are the same algorithm)

		// junction tree
		algorithmOptionPanel = new JunctionTreeOptionPanel();
		try {
			algorithmOptionPanel.setMediator(controller);
		} catch (Throwable e) {
			try {
				Debug.println(getClass(),
						"Failed to set mediator for " + algorithmRadioPanel, e);
			} catch (Throwable t) {
				t.printStackTrace();
			}
		}
		radio = new JRadioButton(
				algorithmOptionPanel.getInferenceAlgorithm().getName(),
				(controller.getInferenceAlgorithm() != null)
						&& (controller.getInferenceAlgorithm().getClass()
								.equals(algorithmOptionPanel
										.getInferenceAlgorithm().getClass())));
		radio.setToolTipText(
				algorithmOptionPanel.getInferenceAlgorithm().getDescription());
		ret.put(radio, algorithmOptionPanel);

		// likelihood weighting
//    	algorithmOptionPanel = new LikelihoodWeightingOptionPanel();
//    	radio = new JRadioButton(algorithmOptionPanel.getInferenceAlgorithm().getName(), 
//				(controller.getInferenceAlgorithm()!= null) && (controller.getInferenceAlgorithm().getClass().equals(algorithmOptionPanel.getInferenceAlgorithm().getClass())));
//		radio.setToolTipText(algorithmOptionPanel.getInferenceAlgorithm().getDescription());
//		ret.put(radio, algorithmOptionPanel);

		// gibbs
//    	algorithmOptionPanel = new GibbsSamplingOptionPanel();
//    	radio = new JRadioButton(algorithmOptionPanel.getInferenceAlgorithm().getName(), 
//				(controller.getInferenceAlgorithm()!= null) && (controller.getInferenceAlgorithm().getClass().equals(algorithmOptionPanel.getInferenceAlgorithm().getClass())));
//		radio.setToolTipText(algorithmOptionPanel.getInferenceAlgorithm().getDescription());
//		ret.put(radio, algorithmOptionPanel);

		// gaussian mixture algorithm
//		@deprecated Continuous node is no longer supported in UnBBayes core. It has 
//		now been replaced by the CPS plugin available at http://sourceforge.net/projects/prognos/.
//    	algorithmOptionPanel = new GaussianMixtureOptionPanel();
//    	radio = new JRadioButton(algorithmOptionPanel.getInferenceAlgorithm().getName(), 
//				(controller.getInferenceAlgorithm()!= null) && (controller.getInferenceAlgorithm().getClass().equals(algorithmOptionPanel.getInferenceAlgorithm().getClass())));
//		radio.setToolTipText(algorithmOptionPanel.getInferenceAlgorithm().getDescription());
//		ret.put(radio, algorithmOptionPanel);

		return ret;
	}

	/**
	 * Obtains the currently selected (by j option radio button) panel for
	 * algorithm options
	 * 
	 * @return
	 */
	private InferenceAlgorithmOptionPanel getSelectedAlgorithmOptionPanel() {
		if (this.getAlgorithmToOptionMap() == null) {
			return null;
		}
		for (JRadioButton option : this.getAlgorithmToOptionMap()
				.keySet()) {
			if (option.isSelected()) {
				return this.getAlgorithmToOptionMap().get(option);
			}
		}
		return null;
	}

	/**
	 * @return the algorithmRadioPanel
	 */
	public JPanel getAlgorithmRadioPanel() {
		return algorithmRadioPanel;
	}

	/**
	 * @param algorithmRadioPanel
	 *            the algorithmRadioPanel to set
	 */
	public void setAlgorithmRadioPanel(JPanel algorithmRadioPanel) {
		this.algorithmRadioPanel = algorithmRadioPanel;
	}

	/**
	 * @return the algorithmToOptionMap
	 */
	public Map<JRadioButton, InferenceAlgorithmOptionPanel> getAlgorithmToOptionMap() {
		return algorithmToOptionMap;
	}

	/**
	 * @param algorithmToOptionMap
	 *            the algorithmToOptionMap to set
	 */
	public void setAlgorithmToOptionMap(
			Map<JRadioButton, InferenceAlgorithmOptionPanel> algorithmToOptionMap) {
		this.algorithmToOptionMap = algorithmToOptionMap;
	}

	/**
	 * @return the algorithmOptionPane
	 */
	public JComponent getAlgorithmOptionPane() {
		return algorithmOptionPane;
	}

	/**
	 * @param algorithmOptionPane
	 *            the algorithmOptionPane to set
	 */
	public void setAlgorithmOptionPane(JComponent algorithmOptionPane) {
		this.algorithmOptionPane = algorithmOptionPane;
	}

	/**
	 * The directory where this class will search for plugins.
	 * 
	 * @return the pluginDirectory
	 * @deprecated use {@link #getAlgorithmOptionPanelPluginManager()}
	 */
	@Deprecated
	public String getPluginDirectory() {
		return getAlgorithmOptionPanelPluginManager()
				.getUnbbayesPluginContextHolder().getPluginsDirectoryName();
	}

	/**
	 * 
	 * The directory where this class will search for plugins.
	 * 
	 * @param pluginDirectory
	 *            the pluginDirectory to set
	 * @deprecated use {@link #getAlgorithmOptionPanelPluginManager()}
	 */
	@Deprecated
	public void setPluginDirectory(String pluginDirectory) {
		getAlgorithmOptionPanelPluginManager().getUnbbayesPluginContextHolder()
				.setPluginsDirectoryName(pluginDirectory);
	}

	/**
	 * @return the pluginManager
	 * @deprecated use {@link #getAlgorithmOptionPanelPluginManager()}
	 */
	@Deprecated
	public PluginManager getPluginManager() {
		return getAlgorithmOptionPanelPluginManager()
				.getUnbbayesPluginContextHolder().getPluginManager();
	}

	/**
	 * The ID of the core plugin.
	 * 
	 * @return the pluginCoreID
	 * @deprecated use {@link #getAlgorithmOptionPanelPluginManager()}
	 */
	@Deprecated
	public String getPluginCoreID() {
		return getAlgorithmOptionPanelPluginManager()
				.getUnbbayesPluginContextHolder().getPluginCoreID();
	}

	/**
	 * The ID of the core plugin.
	 * 
	 * @param pluginCoreID
	 *            the pluginCoreID to set
	 * @deprecated use {@link #getAlgorithmOptionPanelPluginManager()}
	 */
	@Deprecated
	public void setPluginCoreID(String pluginCoreID) {
		getAlgorithmOptionPanelPluginManager().getUnbbayesPluginContextHolder()
				.setPluginCoreID(pluginCoreID);
	}

	/**
	 * This is the extension point id for InferenceAlgorithm.
	 * 
	 * @return the algorithmExtensionPoint
	 * @deprecated use {@link #getAlgorithmOptionPanelPluginManager()} and
	 *             {@link CoreInferenceAlgorithmOptionPanelPluginManager#getMainExtensionPointID()}
	 */
	@Deprecated
	public String getAlgorithmExtensionPoint() {
		return getAlgorithmOptionPanelPluginManager().getMainExtensionPointID();
	}

	/**
	 * This is the extension point id for InferenceAlgorithm.
	 * 
	 * @param algorithmExtensionPoint
	 *            the algorithmExtensionPoint to set
	 * @deprecated use {@link #getAlgorithmOptionPanelPluginManager()} and
	 *             {@link CoreInferenceAlgorithmOptionPanelPluginManager#setMainExtensionPointID(String)}
	 */
	@Deprecated
	public void setAlgorithmExtensionPoint(String algorithmExtensionPoint) {
		getAlgorithmOptionPanelPluginManager()
				.setMainExtensionPointID(algorithmExtensionPoint);
	}

	/**
	 * A component aware listener for Plugin's radio buttons. It simply updates
	 * GlobalOptionsDialog depending on what "algorithms" option is called.
	 * 
	 * @author Shou Matsumoto
	 *
	 */
	protected class PluginRadioButtonListener implements ActionListener {
		Component component;

		public PluginRadioButtonListener(Component component) {
			super();
			this.component = component;
		}

		public void actionPerformed(ActionEvent e) {
			setCurrentAlgorithmOptionPanel(this.component);
		}
	}

	/**
	 * @return the unbbayesPluginContextHolder
	 */
	public UnBBayesPluginContextHolder getUnBBayesPluginContextHolder() {
		return unbbayesPluginContextHolder;
	}

	/**
	 * @param unbbayesPluginContextHolder
	 *            the unbbayesPluginContextHolder to set
	 */
	public void setUnBBayesPluginContextHolder(
			UnBBayesPluginContextHolder unbbayesPluginContextHolder) {
		this.unbbayesPluginContextHolder = unbbayesPluginContextHolder;
	}

	/**
	 * @return the groupCPTHeader
	 */
	public JCheckBox getGroupCPTHeader() {
		return groupCPTHeader;
	}

	/**
	 * @param groupCPTHeader
	 *            the groupCPTHeader to set
	 */
	public void setGroupCPTHeader(JCheckBox groupCPTHeader) {
		this.groupCPTHeader = groupCPTHeader;
	}

	/**
	 * @return the groupCPTHeaderBoolean
	 */
	public boolean isGroupCPTHeaderBoolean() {
		return groupCPTHeaderBoolean;
	}

	/**
	 * @param groupCPTHeaderBoolean
	 *            the groupCPTHeaderBoolean to set
	 */
	public void setGroupCPTHeaderBoolean(boolean groupCPTHeaderBoolean) {
		this.groupCPTHeaderBoolean = groupCPTHeaderBoolean;
	}

	/**
	 * @return the isToUseFloatingCPTColumn
	 */
	public boolean isToUseFloatingCPTColumn() {
		return isToUseFloatingCPTColumn;
	}

	/**
	 * @param isToUseFloatingCPTColumn
	 *            the isToUseFloatingCPTColumn to set
	 */
	public void setToUseFloatingCPTColumn(boolean isToUseFloatingCPTColumn) {
		this.isToUseFloatingCPTColumn = isToUseFloatingCPTColumn;
	}

	/**
	 * @return the useFloatingCPTColumnCheckBox
	 */
	public JCheckBox getUseFloatingCPTColumnCheckBox() {
		return useFloatingCPTColumnCheckBox;
	}

	/**
	 * @param useFloatingCPTColumnCheckBox
	 *            the useFloatingCPTColumnCheckBox to set
	 */
	public void setUseFloatingCPTColumnCheckBox(
			JCheckBox useFloatingCPTColumnCheckBox) {
		this.useFloatingCPTColumnCheckBox = useFloatingCPTColumnCheckBox;
	}

	/**
	 * @return the plugin manager to be used to load
	 *         {@link InferenceAlgorithmOptionPanel}.
	 * @see #loadAlgorithmsAsPlugins()
	 */
	public CoreInferenceAlgorithmOptionPanelPluginManager getAlgorithmOptionPanelPluginManager() {
		return algorithmOptionPanelPluginManager;
	}

	/**
	 * @param algorithmOptionPanelPluginManager
	 *            : the plugin manager to be used to load
	 *            {@link InferenceAlgorithmOptionPanel}.
	 * @see #loadAlgorithmsAsPlugins()
	 */
	public void setAlgorithmOptionPanelPluginManager(
			CoreInferenceAlgorithmOptionPanelPluginManager algorithmOptionPanelPluginManager) {
		this.algorithmOptionPanelPluginManager = algorithmOptionPanelPluginManager;
	}


	/**
	 * @return the useDescriptionLabelCheckBox
	 */
	public JCheckBox getUseDescriptionLabelCheckBox() {
		return useDescriptionLabelCheckBox;
	}

	/**
	 * @param useDescriptionLabelCheckBox the useDescriptionLabelCheckBox to set
	 */
	public void setUseDescriptionLabelCheckBox(
			JCheckBox useDescriptionLabelCheckBox) {
		this.useDescriptionLabelCheckBox = useDescriptionLabelCheckBox;
	}

	/**
	 * @return the usePagedCPTCheckBox
	 */
	public JCheckBox getUsePagedCPTCheckBox() {
		return usePagedCPTCheckBox;
	}

	/**
	 * @param usePagedCPTCheckBox the usePagedCPTCheckBox to set
	 */
	public void setUsePagedCPTCheckBox(JCheckBox usePagedCPTCheckBox) {
		this.usePagedCPTCheckBox = usePagedCPTCheckBox;
	}
}
