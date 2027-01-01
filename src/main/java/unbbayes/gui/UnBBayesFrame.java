package unbbayes.gui;

import javax.swing.event.InternalFrameListener;
import javax.swing.event.InternalFrameEvent;
import javax.swing.event.InternalFrameAdapter;
import java.awt.event.ContainerEvent;
import java.awt.event.ContainerAdapter;
import com.formdev.flatlaf.util.UIScale;
import java.awt.Rectangle;
import java.awt.Insets;
import java.awt.Dimension;
import java.awt.BorderLayout;
import java.awt.event.KeyEvent;
import java.awt.event.InputEvent;
import unbbayes.gui.plugins.PluginManagerWindow;
import unbbayes.util.extension.manager.RefusedPlugin;
import unbbayes.gui.util.DocsBrowser;
import unbbayes.util.DocsLinks;
import unbbayes.gui.util.Shortcuts;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Event;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyListener;
import java.awt.event.MouseListener;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.beans.PropertyVetoException;
import java.beans.VetoableChangeListener;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;

import javax.swing.AbstractButton;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JPopupMenu.Separator;
import javax.swing.JScrollPane;
import javax.swing.JToolBar;
import javax.swing.event.MenuListener;
import javax.swing.event.MenuEvent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;

import org.java.plugin.PluginManager;
import org.java.plugin.registry.Extension;
import org.java.plugin.registry.Extension.Parameter;
import org.java.plugin.registry.ExtensionPoint;
import org.java.plugin.registry.PluginDescriptor;

import unbbayes.controller.ConfigurationsController;
import unbbayes.controller.FileHistoryController;
import unbbayes.util.ApplicationDirectory;
import unbbayes.controller.IconController;
import unbbayes.controller.LongPropagation;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.controller.MainController;
import unbbayes.gui.util.SplitToggleButton;
import unbbayes.gui.util.TextAreaDialog;
import unbbayes.io.BaseIO;
import unbbayes.io.SaveRefusedException;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.LoadWarning;
import unbbayes.util.Debug;
import unbbayes.util.extension.PluginCore;
import unbbayes.util.extension.PluginTexts;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.util.extension.UnBBayesModuleBuilder;
import unbbayes.util.extension.builder.NetworkWindowBuilder;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * This class extends <code>JFrame</code> and it is responsible for the UnBBayes
 * main panel.
 * 
 * @author Rommel Novaes Carvalho (rommel.carvalho@gmail.com)
 * @author Michael S. Onishi (mso@gmail.com)
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 * @author Shou Matsumoto (cardialfly@yahoo.com)
 * @created 06/27/2001
 * 
 * @see JFrame
 */
public class UnBBayesFrame extends JFrame {

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;

	private MDIDesktopPane desktop;
	/** The windows as tabs, side by side or in a cascade (#2982); null with the classic window. */
	private WindowTabs windowTabs;
	/** The one tool bar (#2983); null with the classic window, which has its bars in {@link #topPanel}. */
	private MainToolBar mainToolBar;
	private EditMenu editMenu;

	private JPanel topPanel;

	private JPanel bottomPanel;

	private JToolBar jtbFile;

	private JToolBar jtbView;

	private JToolBar jtbTools;

	private JToolBar jtbWindow;

	// TODO CHANGE HELP
	private JToolBar jtbHelp;

	private MainController controller;

	private JButton newNet;

	// private JButton newMsbn;
	// private JButton newMebn;
	// private JButton newOobn;
	private JButton openNet;

	private JButton saveNet;
	/** <i>Save</i> and <i>Save as</i> of the <i>File</i> menu, which the classic window switches with its windows. */
	private JMenuItem saveMenuItem, saveAsMenuItem;

	// private JButton learn;
	private JButton metal;

	private JButton motif;

	private JButton homeSystem;

	private JButton tile;

	private JButton cascade;

	private JButton help;

//	private JButton about;
//
//	private URL helpSetURL;
//
//	private HelpSet set;
//
//	private JHelp jHelp;

	/** Client property of a module's window: the title of an example that has not been saved yet (#2905). */
	static final String EXAMPLE_TITLE = "unbbayes.exampleTitle";

	/** What is asked before a network with numeric nodes is saved or closed (#4031). */
	private final SaveQuestions saveQuestions = new SaveQuestions(this, resource);

	/** Client property of a window that asks about its unsaved changes when it closes (#2908). */
	private static final String ASKS_BEFORE_CLOSING = "unbbayes.asksBeforeClosing";
	/** Whether the windows close because UnBBayes quits: the one question has been answered for all of them (#2984). */
	private boolean closingToQuit;

	/** Client property of a module's window: the file name Save offers for an example (#2905). */
	private static final String EXAMPLE_FILE_NAME = "unbbayes.exampleFileName";

	/** Client properties of a copy's window (#2991): the name that its own is made of, and the folder that Save offers, if any. */
	private static final String COPY_OF = "unbbayes.copyOf", COPY_FOLDER = "unbbayes.copyFolder";

	private ActionListener alNewBN;

	// private ActionListener alTAN;
	// private ActionListener alBAN;
	// private ActionListener alNewMSBN;
	// private ActionListener alNewMEBN;
	// private ActionListener alNewOOBN;
	private ActionListener alOpen;

	private ActionListener alSave;

	private ActionListener alSaveAs;

	private ActionListener alExit;

	private ActionListener alTbFile;

	private ActionListener alTbView;

	private ActionListener alTbTools;

	private ActionListener alTbWindow;

	private ActionListener alTbHelp;

	private ActionListener alMetal;

	private ActionListener alMotif;

	private ActionListener alHomeSystem;

	// private ActionListener alLearn;
	// private ActionListener alIL;
	// private ActionListener alMetaphor;
	// private ActionListener alMedicalMetaphor;
	// private ActionListener alUnBMiner;
	private ActionListener alCascade;

	private ActionListener alTile;

	private ActionListener alHelp;

	private ActionListener alAbout;

	// private ActionListener alLogic;
	// private ActionListener alLW;
	// private ActionListener alGibbs;

	private JFileChooser chooser;
	/** The list of formats of the Save window that was just closed with Save, until the file is written; else null. */
	private SaveFormatPanel chosenFormats;

	/** After a save was refused: the class of the format that would keep what was refused, or null. */
	private Class<? extends BaseIO> refusedFormatKeeper;

	/** The format that the file window starts on, only for the Save as that follows a refusal in the same window. */
	private Class<? extends BaseIO> offeredFormat;
	/** Whether the file being written is the window's own, and no file window was opened for it: a plain Save. */
	private boolean plainSave;

	private FileHistoryController fileHistoryController;

	protected IconController iconController = IconController.getInstance();

	private static UnBBayesFrame singleton = null;

	/** Load resource file from this package */
	private static ResourceBundle resource = unbbayes.util.ResourceController
			.newInstance().getBundle(
					unbbayes.gui.resources.GuiResources.class.getName());

	private JMenuBar menu;

	/**
	 * The Help menu. Kept so that menus added later (the Plug-ins menu and the menus of plug-in
	 * categories) can be inserted before it: by convention Help is the last menu (issue #242).
	 */
	private JMenu helpMenu;

	// Adding plugin support
	private JToolBar pluginToolBar;

	private SplitToggleButton pluginSplitButton;

	private JMenu pluginMenu;

	private UnBBayesPluginContextHolder unbbayesPluginContextHolder = UnBBayesPluginContextHolder
			.newInstance();

	// private String pluginDirectory = "plugins";
	private String pluginModuleExtensionPoint = "Module";

	/** Map: ID -> {@link UnBBayesModule} or {@link UnBBayesModuleBuilder} */
	private Map<String, Class<?>> pluginMap = null;

	// this is the menu item for reloading a set of plugins at plugin folder
	private JMenuItem reloadPluginsMenuItem;

	// these are menus also accessed by plugins
	private JMenu newMenu;

	private JMenu toolsMenu;

	private JMenu samplingMenu;

	// This is a split button for tools
	private SplitToggleButton toolsSplitButton;

	// It maps a module category into a menu
	private Map<String, List<JComponent>> moduleCategoryToComponentsMap = new HashMap<String, List<JComponent>>();

	private Separator pluginMenuSeparator;

	private Map<JComponent, JComponent> mapOfComponentsToBeRemovedAtPluginReload = new HashMap<JComponent, JComponent>();

	private JToolBar jtbNew;

	private ActionListener alTileHorizontally;

	private JButton tileHorizontally;

	/**
	 * Shows the UnBBayes brand mark as the window icon and, where the platform has one, as the
	 * application icon in the Dock or taskbar (issue #1271). The window gets every size of the mark
	 * ({@link IconController#getUnBBayesIconImages()}); if none is found it falls back to the single
	 * {@code /icons/unbbayes.png}. On macOS a window icon is not shown in the Dock, so the 1024 px
	 * mark also goes to {@link java.awt.Taskbar#setIconImage(java.awt.Image)} when that is supported.
	 *
	 * @param frame the window
	 * @param icons where the images come from
	 */
	static void applyBrandIcon(JFrame frame, IconController icons) {
		java.util.List<java.awt.Image> images = icons.getUnBBayesIconImages();
		if (images.isEmpty()) {
			frame.setIconImage(icons.getUnBBayesIcon().getImage());
			return;
		}
		frame.setIconImages(images);
		setTaskbarIcon(images.get(images.size() - 1)); // the largest
	}

	/**
	 * Sets the Dock/taskbar icon where the Java runtime has {@code java.awt.Taskbar} (Java 9 and later).
	 * It is called by reflection because the core is compiled for Java 8 (#1440), where the class does not exist;
	 * on Java 8, or on a desktop that refuses it, nothing happens and the window icon is enough.
	 * The packaged Mac app keeps the icon of its own that the Dock already shows (#3917): see {@link #hasOwnDockIcon()}.
	 *
	 * @param image the icon, the largest size available
	 */
	static void setTaskbarIcon(java.awt.Image image) {
		if (hasOwnDockIcon()) {
			return;
		}
		try {
			Class<?> taskbarClass = Class.forName("java.awt.Taskbar");
			if (!Boolean.TRUE.equals(taskbarClass.getMethod("isTaskbarSupported").invoke(null))) {
				return;
			}
			Object taskbar = taskbarClass.getMethod("getTaskbar").invoke(null);
			Class<?> featureClass = Class.forName("java.awt.Taskbar$Feature");
			Object iconFeature = Enum.valueOf(featureClass.asSubclass(Enum.class), "ICON_IMAGE");
			if (Boolean.TRUE.equals(taskbarClass.getMethod("isSupported", featureClass).invoke(taskbar, iconFeature))) {
				taskbarClass.getMethod("setIconImage", java.awt.Image.class).invoke(taskbar, image);
			}
		} catch (ReflectiveOperationException | RuntimeException e) {
			// Java 8, a security manager or an unusual desktop: the window icon is enough
		}
	}

	/** @return whether this is the packaged Mac app: jpackage's launcher sets {@code jpackage.app-path}; the ZIP doesn't have it */
	static boolean hasOwnDockIcon() {
		return Shortcuts.isMac() && System.getProperty("jpackage.app-path") != null;
	}

	/**
	 * Makes the application menu's Quit (Cmd+Q on a Mac) ask about unsaved changes like File &gt; Exit (#2908); without a
	 * handler, macOS ends the program at once. By reflection, as {@link #setTaskbarIcon}: the class came with Java 9.
	 */
	private void installQuitHandler() {
		try {
			Class<?> desktopClass = Class.forName("java.awt.Desktop");
			if (!Boolean.TRUE.equals(desktopClass.getMethod("isDesktopSupported").invoke(null))) {
				return;
			}
			Object awtDesktop = desktopClass.getMethod("getDesktop").invoke(null);
			Class<?> actionClass = Class.forName("java.awt.Desktop$Action");
			Object quitAction = Enum.valueOf(actionClass.asSubclass(Enum.class), "APP_QUIT_HANDLER");
			if (!Boolean.TRUE.equals(desktopClass.getMethod("isSupported", actionClass).invoke(awtDesktop, quitAction))) {
				return;
			}
			Class<?> handlerClass = Class.forName("java.awt.desktop.QuitHandler");
			Object handler = java.lang.reflect.Proxy.newProxyInstance(UnBBayesFrame.class.getClassLoader(),
					new Class<?>[] { handlerClass }, (proxy, method, args) -> {
						if (method.getDeclaringClass() == Object.class) { // not part of the handler
							return "equals".equals(method.getName()) ? (Object) (proxy == args[0])
									: "hashCode".equals(method.getName()) ? (Object) System.identityHashCode(proxy)
											: "UnBBayes quit handler";
						}
						answerQuitRequest(args[1]);
						return null;
					});
			desktopClass.getMethod("setQuitHandler", handlerClass).invoke(awtDesktop, handler);
		} catch (ReflectiveOperationException | RuntimeException e) {
			Debug.println(getClass(), "No handler for the application menu's Quit", e); // Java 8 or another desktop
		}
	}

	/** @param response a {@code java.awt.desktop.QuitResponse}: it has to hear yes or no, or macOS waits */
	void answerQuitRequest(Object response) throws ReflectiveOperationException {
		boolean quit = false;
		try {
			quit = !isDisplayable() || confirmQuit();
			if (quit) {
				controller.saveConfigurations();
			}
		} catch (IOException e) {
			Debug.println(getClass(), "Could not save configurations", e);
		} finally {
			Class.forName("java.awt.desktop.QuitResponse").getMethod(quit ? "performQuit" : "cancelQuit").invoke(response);
		}
	}

	/**
	 * Build the main program frame, adjusting the layouts and building the
	 * buttons, labels, and others elements of the interface. Create too the
	 * listeners.
	 * 
	 * @see ActionListener
	 * @see MouseListener
	 * @see KeyListener
	 */
	public UnBBayesFrame(MainController _controller) {
		super(resource.getString("unbbayesTitle"));
		this.controller = _controller;
		this.setSize(Toolkit.getDefaultToolkit().getScreenSize());

		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		addWindowListener(new ListenerCloserFrame());
		installQuitHandler();

		fileHistoryController = FileHistoryController.getInstance();

		Container contentPane = getContentPane();

		// instantiate panels
		desktop = new MDIDesktopPane();
		if (WindowStyle.current() == WindowStyle.NEW) {
			windowTabs = new WindowTabs(desktop, UnBBayesFrame::tabName, UnBBayesFrame::fileForTab,
					UnBBayesFrame::unsavedForTab, resource);
		}
		// with the one tool bar, this is only its place for the plug-ins' buttons
		topPanel = windowTabs != null ? MainToolBar.plugInsPlace() : new JPanel(new FlowLayout(FlowLayout.LEFT));
		bottomPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 1));

		createActionListeners();
		createMenu();
		createToolBars();
		assignActionListeners();

		// add panels to the content pane
		contentPane.add(mainToolBar != null ? mainToolBar : topPanel, BorderLayout.NORTH);
		contentPane.add(windowTabs != null ? windowTabs : new JScrollPane(desktop), BorderLayout.CENTER);
		contentPane.add(bottomPanel, BorderLayout.SOUTH);

		applyBrandIcon(this, iconController);
		if (windowTabs != null) {
			startPage = new StartPage(coreExamples(), new StartActions(), resource,
					unbbayes.util.ResourceController.newInstance().getDefaultLocale());
			windowTabs.setStart(startPage, resource.getString("startTab"));
			PartKeys.install(getRootPane(), this::keyParts); // F6 and Shift+F6
			Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(getGraphicsConfiguration());
			Rectangle screen = getGraphicsConfiguration().getBounds();
			setMinimumSize(smallestSize(UIScale.scale(new Dimension(640, 400)), // the page's smallest window (#2994)
					new Dimension(screen.width - insets.left - insets.right, screen.height - insets.top - insets.bottom)));
			FileDrop.install(this, this::openFile);
		} else {
			desktop.setStartArea(new StartArea(coreExamples(),
					() -> alNewBN.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "start")),
					() -> alOpen.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "start")),
					this::openExample, this::showExamples));
		}

		setLocationByPlatform(true);
		setExtendedState(JFrame.MAXIMIZED_BOTH);
		setVisible(true);

		singleton = this;

		// fills up the moduleCategoryToJMenuMap
		this.setModuleCategoryToComponentsMap(this
				.buildModuleCategoryToComponentsMap());

		// plugin support
		this.loadPlugins();

		// hide menu item if empty
		updatePluginMenuVisibility();

		nameToolbarButtons();
	}

	/** @return what F6 goes through now: tool bar, tabs, and the parts of the window in front or the start page */
	JComponent[] keyParts() {
		List<JComponent> parts = new ArrayList<JComponent>();
		parts.add(mainToolBar);
		parts.add(windowTabs.getStrip());
		JInternalFrame front = desktop.getSelectedFrame();
		PartKeys own = front == null ? null : PartKeys.under(front);
		if (front == null) {
			parts.add(startPage);
		} else if (own != null) { // such as the MEBN editor, whose header and table are parts of their own
			parts.addAll(Arrays.asList(own.getParts()));
		} else {
			EditorColumns columns = showingColumns(front.getContentPane());
			parts.addAll(columns != null ? columns.getParts() : Collections.singletonList((JComponent) front.getContentPane()));
		}
		return parts.toArray(new JComponent[0]);
	}

	/** @return the columns of the view that shows in this window, or null: a plug-in's window may have none */
	private static EditorColumns showingColumns(Container in) {
		for (Component child : in.getComponents()) {
			if (child.isVisible()) {
				if (child instanceof EditorColumns) {
					return (EditorColumns) child;
				}
				EditorColumns found = child instanceof Container ? showingColumns((Container) child) : null;
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	/**
	 * Gives every icon button of the toolbars (new, open, save, the plug-in buttons...) an accessible name equal to
	 * its tooltip, so VoiceOver and UI automation do not read blank buttons (#2385, #1853). The split buttons name
	 * themselves ({@link SplitToggleButton#setToolTipText(String)}). Called again after the plug-ins reload, which
	 * adds buttons.
	 */
	private void nameToolbarButtons() {
		if (topPanel != null) {
			unbbayes.gui.util.AccessibleNames.fromToolTips(topPanel);
		}
	}

	/**
	 * Hide plugin menu or tool bar if it is empty
	 */
	protected void updatePluginMenuVisibility() {

		// if we have no plugins, we should not show the tool bar or the menu
		if ((this.getPluginSplitButton().getMenu().getComponents() == null)
				|| (this.getPluginSplitButton().getMenu().getComponents().length == 0)) {
			this.getPluginToolBar().setVisible(false);
		} else {
			this.getPluginToolBar().setVisible(true);
		}

		if ((this.getPluginMenu().getPopupMenu().getComponents() == null)
				|| (this.getPluginMenu().getPopupMenu().getComponents().length <= 2)) { // at
																						// least
																						// "reload and split"
			this.getPluginMenuSeparator().setVisible(false);
		} else {
			this.getPluginMenuSeparator().setVisible(true);
		}

		// hide tool JTB or menu if the split button is empty
		if ((this.getToolsSplitButton().getMenu().getComponents() == null)
				|| (this.getToolsSplitButton().getMenu().getComponents().length == 0)) {
			this.getJtbTools().setVisible(false);
		} else {
			this.getJtbTools().setVisible(true);
		}
		if ((this.getToolsMenu().getPopupMenu().getComponents() == null)
				|| (this.getToolsMenu().getPopupMenu().getComponents().length == 0)) {
			this.getToolsMenu().setVisible(false);
		} else {
			this.getToolsMenu().setVisible(true);
		}

		// hide sampling if empty
		if ((this.getSamplingMenu().getPopupMenu().getComponents() == null)
				|| (this.getSamplingMenu().getPopupMenu().getComponents().length == 0)) {
			this.getSamplingMenu().setVisible(false);
		} else {
			this.getSamplingMenu().setVisible(true);
		}

		if (windowTabs != null) { // New network is an entry of its own there
			newMenu.setVisible(newMenu.getMenuComponentCount() > 0);
		}
		if (mainToolBar != null) {
			jtbNew.setVisible(jtbNew.getComponentCount() > 0);
			mainToolBar.plugInsChanged();
		}

		this.repaint();
	}

	/**
	 * Returns the selected window.
	 * 
	 * @return the selected window.
	 */
	public JInternalFrame getSelectedWindow() {
		return desktop.getSelectedFrame();
	}

	/**
	 * @return why the window in front isn't saved, or null when it can be saved, when there is no window, or when it is a
	 *         page that gives no reason
	 */
	private String saveOffReason() {
		JInternalFrame selected = getSelectedWindow();
		if (selected instanceof PageWindow) {
			return ((PageWindow) selected).getSaveOffReason();
		}
		return selected == null || canSaveWindowInFront() ? null
				: resource.getString(windowTabs != null ? "saveOffNoFile" : "saveOffNoFileClassic");
	}

	/**
	 * Adds a new window.
	 * 
	 * @param newWindow
	 *            nova janela.
	 */
	public void addWindow(JInternalFrame newWindow) {
		if (newWindow instanceof UnBBayesModule) {
			askBeforeClosing((UnBBayesModule) newWindow);
		}
		desktop.add(newWindow);
	}

	/**
	 * Adds a new window/module.
	 * 
	 * @param newWindow
	 *            new module to add.
	 */
	public void addWindow(UnBBayesModule newModule) {
		if (newModule instanceof PageWindow && goToPage(newModule)) {
			return;
		}
		askBeforeClosing(newModule);
		desktop.add(newModule);
		newModule.setUnbbayesFrame(this);
	}

	/** Shows the page of this class that is open already, and drops the new one. @return whether there was one */
	private boolean goToPage(UnBBayesModule newPage) {
		for (JInternalFrame frame : desktop.getAllFrames()) {
			if (frame != newPage && frame.getClass() == newPage.getClass() && !frame.isClosed()) {
				try {
					frame.setIcon(false);
					frame.setSelected(true);
				} catch (PropertyVetoException e) {
					Debug.println(getClass(), "Could not show " + frame.getTitle(), e);
				}
				frame.toFront();
				newPage.dispose();
				return true;
			}
		}
		return false;
	}

	/**
	 * Whether <i>Save</i> has something to save in the window in front: it is a module with a file format (see
	 * {@link IPersistenceAwareWindow#getIO()}) and not a page, or the case table of a network, which saves the network.
	 */
	boolean canSaveWindowInFront() {
		JInternalFrame selected = getSelectedWindow();
		if (selected != null && selected.isClosed()) {
			return false;
		}
		if (selected instanceof CasesWindow) {
			return true;
		}
		return selected instanceof UnBBayesModule && !(selected instanceof PageWindow)
				&& ((UnBBayesModule) selected).getIO() != null;
	}

	/**
	 * The classic window has no menu listener and no timer that would look at the window in front, so <i>Save</i> follows
	 * the windows as they are selected and closed (#4871).
	 */
	private void followSaveWithWindows() {
		final InternalFrameListener follow = new InternalFrameAdapter() {
			public void internalFrameActivated(InternalFrameEvent e) {
				switchSave();
			}

			public void internalFrameDeactivated(InternalFrameEvent e) {
				switchSave();
			}

			public void internalFrameClosed(InternalFrameEvent e) {
				switchSave();
			}
		};
		desktop.addContainerListener(new ContainerAdapter() {
			public void componentAdded(ContainerEvent e) {
				if (e.getChild() instanceof JInternalFrame) {
					JInternalFrame window = (JInternalFrame) e.getChild();
					window.removeInternalFrameListener(follow); // it comes back after it was an icon
					window.addInternalFrameListener(follow);
					switchSave();
				}
			}

			public void componentRemoved(ContainerEvent e) {
				switchSave();
			}
		});
		switchSave();
	}

	/**
	 * Switches the classic window's <i>Save</i> entries and button on or off for the window in front. With no window they
	 * stay on, as they always have there.
	 */
	private void switchSave() {
		JInternalFrame selected = getSelectedWindow();
		boolean on = selected == null || selected.isClosed() || canSaveWindowInFront();
		String reason = on ? null : saveOffReason();
		for (AbstractButton save : new AbstractButton[] { saveMenuItem, saveAsMenuItem }) {
			save.setEnabled(on);
			save.setToolTipText(reason);
		}
		if (saveNet != null) {
			saveNet.setEnabled(on);
			saveNet.setToolTipText(reason != null ? reason : resource.getString("saveToolTip"));
		}
	}

	/**
	 * Makes a window ask about its unsaved changes when it closes, by its close button or by
	 * {@link JInternalFrame#setClosed(boolean)} (#2908). Not while it compiles: then the window itself
	 * refuses to close (#125).
	 */
	private void askBeforeClosing(final UnBBayesModule module) {
		if (module.getClientProperty(ASKS_BEFORE_CLOSING) != null) {
			return; // added before
		}
		module.putClientProperty(ASKS_BEFORE_CLOSING, Boolean.TRUE);
		if (module instanceof NetworkWindow) {
			((NetworkWindow) module).markUnchanged(); // just opened or created
		}
		module.addVetoableChangeListener(new VetoableChangeListener() {
			public void vetoableChange(PropertyChangeEvent evt) throws PropertyVetoException {
				boolean closing = JInternalFrame.IS_CLOSED_PROPERTY.equals(evt.getPropertyName())
						&& Boolean.TRUE.equals(evt.getNewValue());
				boolean compiling = module instanceof NetworkWindow && ((NetworkWindow) module).isCompiling();
				if (closing && !compiling && !closingToQuit && !confirmClose(module)) {
					throw new PropertyVetoException(module.getTitle(), evt);
				}
			}
		});
	}

	/**
	 * Shows the non-fatal problems found while opening a file (issue #116), if there are any:
	 * a non-modal dialog that lists them, and a message in the status bar of a network window.
	 * Call it on the event dispatch thread, after the module is added.
	 * @param module : the module that opened the file, see {@link UnBBayesModule#getLoadWarnings()}
	 * @param file : the file that was opened
	 * @return the dialog, already visible, or null if there were no warnings
	 */
	public LoadWarningsDialog showLoadWarnings(UnBBayesModule module, File file) {
		List<LoadWarning> warnings = (module == null) ? null : module.getLoadWarnings();
		if (warnings == null || warnings.isEmpty()) {
			return null;
		}
		for (LoadWarning warning : warnings) {
			Debug.println(getClass(), "Warning loading " + file + ": " + warning);
		}
		if (module instanceof NetworkWindow) {
			((NetworkWindow) module).setStatus(java.text.MessageFormat.format(
					resource.getString("loadWarningsStatus"), warnings.size()));
		}
		LoadWarningsDialog dialog = new LoadWarningsDialog(this, file, warnings);
		dialog.setVisible(true);
		return dialog;
	}

	/**
	 * Method responsible for creating all ActionListeners needed.
	 */
	public void createActionListeners() {

		// create an ActionListener for opening new window for BN
		alNewBN = new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				setCursor(new Cursor(Cursor.WAIT_CURSOR));
				controller.newPN();
				setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			}
		};

		// create an ActionListener for opening new window for MSBN
		// alNewMSBN = new ActionListener() {
		// public void actionPerformed(ActionEvent ae) {
		// setCursor(new Cursor(Cursor.WAIT_CURSOR));
		// controller.newMSBN();
		// setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
		// }
		// };

		// create an ActionListener for opening new window for MEBN
		// alNewMEBN = new ActionListener() {
		// public void actionPerformed(ActionEvent ae) {
		// setCursor(new Cursor(Cursor.WAIT_CURSOR));
		// controller.newMEBN();
		// setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
		// }
		// };

		// create an ActionListener for opening new window for OOBN
		// alNewOOBN = new ActionListener() {
		// public void actionPerformed(ActionEvent ae) {
		// setCursor(new Cursor(Cursor.WAIT_CURSOR));
		// controller.newOOBN();
		// setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
		// }
		// };

		// alTAN = new ActionListener() {
		// public void actionPerformed(ActionEvent ae) {
		// String[] nets = new String[] { "txt" };
		// int classe = 0;
		// chooser = new
		// JFileChooser(fileHistoryController.getCurrentDirectory());
		// chooser.setMultiSelectionEnabled(false);
		// chooser.addChoosableFileFilter(new SimpleFileFilter(nets,
		// resource.getString("textFileFilter")));
		// int option = chooser.showOpenDialog(UnBBayesFrame.this);
		// File file;
		// if (option == JFileChooser.APPROVE_OPTION) {
		// file = chooser.getSelectedFile();
		// fileHistoryController.setCurrentDirectory(chooser
		// .getCurrentDirectory());
		// try {
		// new ConstructionController(file, controller, classe);
		// } catch (InvalidParentException e) {
		// // TODO Auto-generated catch block
		// e.printStackTrace();
		// }
		// }
		//
		// }
		// };
		// alBAN = new ActionListener() {
		// public void actionPerformed(ActionEvent ae) {
		// String[] nets = new String[] { "txt" };
		// int classe = 0;
		// chooser = new
		// JFileChooser(fileHistoryController.getCurrentDirectory());
		// chooser.setMultiSelectionEnabled(false);
		// chooser.addChoosableFileFilter(new SimpleFileFilter(nets,
		// resource.getString("textFileFilter")));
		// int option = chooser.showOpenDialog(UnBBayesFrame.this);
		// File file;
		// if (option == JFileChooser.APPROVE_OPTION) {
		// file = chooser.getSelectedFile();
		// fileHistoryController.setCurrentDirectory(chooser
		// .getCurrentDirectory());
		// try {
		// new ConstructionController(file, controller, classe, true);
		// } catch (InvalidParentException e) {
		// // TODO Auto-generated catch block
		// e.printStackTrace();
		// }
		// }
		//
		// }
		// };

		// create an ActionListener for loading
		alOpen = new OpenFileUsingModulesActionListener(null);

		// create an ActionListener for saving

		alSave = new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				saveSelectedWindow(false);
			}
		};

		// Create an action listener for saving as.
		alSaveAs = new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				saveSelectedWindow(true);
			}
		};

		// create an ActionListener for exiting
		alExit = new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				if (!confirmQuit()) {
					return;
				}
				exit();
			}
		};

		// create an ActionListener for opening new window for learning
		// alLearn = new ActionListener() {
		// public void actionPerformed(ActionEvent ae) {
		// String[] nets = new String[] { "txt" };
		// chooser = new
		// JFileChooser(fileHistoryController.getCurrentDirectory());
		// chooser.setMultiSelectionEnabled(false);
		// chooser.addChoosableFileFilter(new SimpleFileFilter(nets,
		// resource.getString("textFileFilter")));
		// int option = chooser.showOpenDialog(UnBBayesFrame.this);
		// File file;
		// if (option == JFileChooser.APPROVE_OPTION) {
		// file = chooser.getSelectedFile();
		// fileHistoryController.setCurrentDirectory(chooser
		// .getCurrentDirectory());
		// new ConstructionController(file, controller);
		// }
		// }
		// };

		// alIL = new ActionListener() {
		// public void actionPerformed(ActionEvent ae) {
		// new ILBridge(controller);
		// }
		// };

		// alMetaphor = new ActionListener() {
		// public void actionPerformed(ActionEvent ae) {
		// AFINMetaphorFrame frame = new AFINMetaphorFrame();
		// frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		// frame.setVisible(true);
		// }
		// };

		// alMedicalMetaphor = new ActionListener() {
		// public void actionPerformed(ActionEvent ae) {
		// MetaphorFrame frame = new MetaphorFrame();
		// frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		// frame.setVisible(true);
		// }
		// };

		// alUnBMiner = new ActionListener() {
		// public void actionPerformed(ActionEvent ae) {
		// UnBMinerFrame frame = new UnBMinerFrame();
		// frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		// frame.setVisible(true);
		// }
		// };

		// alLogic = new ActionListener() {
		// public void actionPerformed(ActionEvent ae) {
		// // ControladorPrincipal cp = new ControladorPrincipal();
		// new MCMainController(new MatrixMonteCarloSampling());
		// }
		// };

		// alLW = new ActionListener() {
		// public void actionPerformed(ActionEvent ae) {
		// // ControladorPrincipal cp = new ControladorPrincipal();
		// new MCMainController(new LikelihoodWeightingSampling());
		// }
		// };
		//
		// alGibbs = new ActionListener() {
		// public void actionPerformed(ActionEvent ae) {
		// new MCMainController(new GibbsSampling());
		// }
		// };

		// create an ActionListener for showing the File Tool Bar
		alTbFile = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				setCursor(new Cursor(Cursor.WAIT_CURSOR));
				if (((JCheckBoxMenuItem) e.getSource()).getState()) {
					topPanel.add(jtbFile);
				} else {
					topPanel.remove(jtbFile);
				}
				// lay out its subcomponents again after an container has been
				// added, removed or modified
				validate();
				setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			}

		};

		// create an ActionListener for showing the View Tool Bar
		alTbView = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				setCursor(new Cursor(Cursor.WAIT_CURSOR));
				if (((JCheckBoxMenuItem) e.getSource()).getState()) {
					topPanel.add(jtbView);
				} else {
					topPanel.remove(jtbView);
				}
				// lay out its subcomponents again after an container has been
				// added, removed or modified
				validate();
				setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			}

		};

		// create an ActionListener for showing the Tools Tool Bar
		alTbTools = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				setCursor(new Cursor(Cursor.WAIT_CURSOR));
				if (((JCheckBoxMenuItem) e.getSource()).getState()) {
					topPanel.add(jtbTools);
				} else {
					topPanel.remove(jtbTools);
				}
				// lay out its subcomponents again after an container has been
				// added, removed or modified
				validate();
				setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			}

		};

		// create an ActionListener for showing the Window Tool Bar
		alTbWindow = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				setCursor(new Cursor(Cursor.WAIT_CURSOR));
				if (((JCheckBoxMenuItem) e.getSource()).getState()) {
					topPanel.add(jtbWindow);
				} else {
					topPanel.remove(jtbWindow);
				}
				// lay out its subcomponents again after an container has been
				// added, removed or modified
				validate();
				setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			}

		};

		// create an ActionListener for showing the Help Tool Bar
		alTbHelp = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				setCursor(new Cursor(Cursor.WAIT_CURSOR));
				if (((JCheckBoxMenuItem) e.getSource()).getState()) {
					topPanel.add(jtbHelp);
				} else {
					topPanel.remove(jtbHelp);
				}
				// lay out its subcomponents again after an container has been
				// added, removed or modified
				validate();
				setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			}

		};

		// create an ActionListener for choosing the light theme
		alMetal = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				setCursor(new Cursor(Cursor.WAIT_CURSOR));
				Theme.LIGHT.apply();
				setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			}

		};

		// create an ActionListener for choosing the dark theme
		alMotif = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				setCursor(new Cursor(Cursor.WAIT_CURSOR));
				Theme.DARK.apply();
				setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			}

		};

		// create an ActionListener for following the operating system's light/dark setting
		alHomeSystem = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				setCursor(new Cursor(Cursor.WAIT_CURSOR));
				Theme.SYSTEM.apply();
				setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			}

		};

		// create an ActionListener for ordering windows as cascade
		alCascade = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				if (windowTabs != null) {
					windowTabs.arrange(WindowTabs.Arrangement.CASCADE);
				} else {
					desktop.cascadeFrames();
				}
			}
		};

		// create an ActionListener for ordering windows as tile
		alTile = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				desktop.tileFrames();
			}
		};
		
		// create an ActionListener for ordering windows as horizontal tile
		alTileHorizontally = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				if (windowTabs != null) {
					windowTabs.arrange(WindowTabs.Arrangement.TILE);
				} else {
					desktop.tileFramesHorizontally();
				}
			}
		};

		// create an ActionListener for opening the user guide in the browser
		alHelp = new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				// the docs site replaced the JavaHelp window (#449)
				DocsBrowser.openFor(singleton);
			}
		};

		alAbout = new ActionListener() {
			public void actionPerformed(ActionEvent ae) {

				javax.swing.SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						showAboutPane();
					}
				});

			}
		};
	}

	/**
	 * Show a JFileChooser to select a file.
	 * 
	 * @param filterMessage
	 *            message for the filter in the file chooser.
	 * @param nets
	 *            filter supported for file types.
	 * @return
	 */
	protected File chooseFile(String filterMessage, String[] nets) {
		File file;

		JInternalFrame selected = desktop.getSelectedFrame();
		UnBBayesModule window = selected instanceof UnBBayesModule ? (UnBBayesModule) selected : null;
		File present = window == null || window.getFile() == null ? new File("model") : window.getFile();
		SaveFormatPanel formats = window == null ? null
				: SaveFormatPanel.of(window.getIO(), present, window.getPersistingGraph(), resource, offeredFormat);
		chooser = new SaveFileChooser(fileHistoryController.getCurrentDirectory(), resource,
				chosen -> filesToAskAbout(window, chosen, formats));
		chooser.setMultiSelectionEnabled(false);
		// a folder is never taken as the file, so that opening one keeps the name in the box (#5133)
		chooser.setFileSelectionMode(writesIntoFolder(window, formats == null ? null : formats.getChosen())
				? JFileChooser.FILES_AND_DIRECTORIES : JFileChooser.FILES_ONLY);
		// chooser.setDialogTitle(dialogueTitle);

		chooser.setFileView(new FileIcon(UnBBayesFrame.this));
		SimpleFileFilter fileFilter = new SimpleFileFilter(nets, filterMessage);
		chooser.addChoosableFileFilter(fileFilter);
		chooser.setFileFilter(fileFilter);	// make sure chooser selected the default file filter
		if (formats != null) {
			if (offeredFormat != null) {
				formats.choose(offeredFormat);
			}
			((SaveFileChooser) chooser).setFormats(formats);
		}
		File suggested = suggestedFileForExample(desktop.getSelectedFrame());
		if (suggested != null) {
			chooser.setCurrentDirectory(suggested.getParentFile());
			// the offered name takes the ending of the chosen format
			chooser.setSelectedFile(formats == null ? suggested
					: new File(suggested.getParentFile(), formats.renamed(suggested.getName())));
		}
		int option = chooser.showSaveDialog(null);
		if (option == JFileChooser.APPROVE_OPTION) {
			file = chooser.getSelectedFile();
			chosenFormats = formats;
			return file;
		}
		return null;
	}

	/**
	 * Whether the format writes its files into a folder, as the MSBN plug-in's do, so that <i>Save as</i> lets the user
	 * choose one. Such a format names no ending to save with.
	 *
	 * @param chosen the format chosen in the list of formats, or null for the window's own
	 */
	static boolean writesIntoFolder(UnBBayesModule window, BaseIO chosen) {
		BaseIO writer = chosen != null || window == null ? chosen : window.getIO();
		if (writer == null) {
			return false;
		}
		String[] endings = writer.getSupportedFileExtensions(false);
		return endings == null || endings.length == 0;
	}

	/**
	 * The files that the save window asks about before they are replaced. When the question about what the chosen format
	 * loses is going to come, the model's own files are left to that one, so that they aren't asked about twice (#2223).
	 *
	 * @param formats the list of formats of the save window, or null
	 */
	private static List<File> filesToAskAbout(UnBBayesModule window, File chosen, SaveFormatPanel formats) {
		BaseIO writer = formats != null ? formats.getChosen() : window == null ? null : window.getIO();
		List<File> replaced = replacedFiles(window, chosen, writer);
		if (window == null || writer == null) {
			return replaced;
		}
		List<File> model = filesOfTheModel(window);
		BaseIO readBy = formats == null ? null : formatOf(window, window.getFile());
		if (saveOverQuestion(window, writer, readBy) != null && writesOver(window, writer, chosen, model)) {
			return existingFiles(replaced, model);
		}
		return replaced;
	}

	/** @return the format in which the window's delegator reads or writes the file, or null if unknown */
	private static BaseIO formatOf(UnBBayesModule window, File file) {
		return window.getIO() instanceof FileExtensionIODelegator && file != null
				? ((FileExtensionIODelegator) window.getIO()).getPresentFormat(file) : null;
	}

	/**
	 * The files that saving to the chosen one would replace, for the question of Save as (#3047). A format says itself what
	 * it writes ({@link BaseIO#getFilesWritten(File, Graph)}). If one that takes a name without extension says nothing else, the
	 * name with its first extension counts too, because older formats add it without saying so. That doesn't hold for a folder
	 * and a model that isn't a single network: such a format writes into the folder, as the MSBN plug-in does.
	 */
	static List<File> replacedFiles(UnBBayesModule window, File chosen) {
		return replacedFiles(window, chosen, window == null ? null : window.getIO());
	}

	/** As {@link #replacedFiles(UnBBayesModule, File)}, for the format that is going to write. */
	static List<File> replacedFiles(UnBBayesModule window, File chosen, BaseIO writer) {
		if (window == null || writer == null) {
			return existingFiles(Collections.singletonList(chosen), Collections.emptyList());
		}
		unbbayes.prs.Graph graph = window.getPersistingGraph();
		List<File> written = new ArrayList<File>(writer.getFilesWritten(chosen, graph));
		boolean intoFolder = chosen.isDirectory() && graph != null && !(graph instanceof unbbayes.prs.bn.SingleEntityNetwork);
		String[] extensions = writer == window.getIO() ? window.getSupportedFileExtensions(false) : writer.getSupportedFileExtensions(false);
		if (!intoFolder && written.equals(Collections.singletonList(chosen)) && chosen.getName().indexOf('.') < 0 && extensions != null
				&& extensions.length > 0 && writer.supports(chosen, false)) {
			written.add(new File(chosen.getPath() + "." + extensions[0]));
		}
		return existingFiles(written, ownFiles(window));
	}

	/** @return the files that the window was read from or saved to, which it may write again without a question */
	private static List<File> ownFiles(UnBBayesModule window) {
		List<File> own = new ArrayList<File>();
		if (window.getFile() != null) {
			own.add(fileOnDisk(window.getFile()));
			if (window.getIO() != null) {
				own.addAll(window.getIO().getFilesWritten(window.getFile(), window.getPersistingGraph()));
			}
		}
		return own;
	}

	/** @return those of the files that exist, without the window's own */
	private static List<File> existingFiles(List<File> files, List<File> own) {
		List<File> existing = new ArrayList<File>();
		for (File file : files) {
			if (file.isFile() && own.stream().noneMatch(o -> isSameFile(o, file))) {
				existing.add(file);
			}
		}
		return existing;
	}

	private static boolean isSameFile(File one, File other) {
		try {
			return one.isFile() && java.nio.file.Files.isSameFile(one.toPath(), other.toPath());
		} catch (IOException e) {
			return false; // cannot tell: ask
		}
	}

	/**
	 * @param window the window to save
	 * @return for an example that was not saved yet, the place Save offers: its file name in the folder of the last file, or
	 *         in the user's Documents when that folder is part of UnBBayes itself (#2905). The name is a free one, so
	 *         that an earlier copy of the example is not in the way. An example in a
	 *         format that UnBBayes only reads, such as {@code .dne}, gets the first format its window can save. Null for
	 *         any other window. A copy (#2991) gets its own name, in the folder of the original
	 */
	File suggestedFileForExample(JInternalFrame window) {
		if (!(window instanceof UnBBayesModule) || ((UnBBayesModule) window).getFile() != null
				|| window.getClientProperty(EXAMPLE_FILE_NAME) == null) {
			return null;
		}
		File ofOriginal = (File) window.getClientProperty(COPY_FOLDER);
		File folder = ofOriginal != null ? ofOriginal : fileHistoryController.getCurrentDirectory();
		File app = ApplicationDirectory.resolve("examples").getAbsoluteFile().getParentFile();
		if (folder.getAbsoluteFile().toPath().startsWith(app.toPath())) {
			folder = FileHistoryController.getDocumentsDirectory();
		}
		String name = (String) window.getClientProperty(EXAMPLE_FILE_NAME);
		String[] extensions = ((UnBBayesModule) window).getSupportedFileExtensions(false);
		int dot = name.lastIndexOf('.');
		if (extensions != null && extensions.length > 0
				&& Arrays.stream(extensions).noneMatch(name.substring(dot + 1)::equalsIgnoreCase)) {
			name = (dot > 0 ? name.substring(0, dot) : name) + "." + extensions[0];
		}
		return freeFile(folder, name);
	}

	/** @return the file with this name in the folder or, if there is one already, with the first free number: asia-2.net */
	private static File freeFile(File folder, String name) {
		int dot = name.lastIndexOf('.');
		String base = dot > 0 ? name.substring(0, dot) : name;
		String extension = dot > 0 ? name.substring(dot) : "";
		File file = new File(folder, name);
		for (int i = 2; file.exists(); i++) {
			file = new File(folder, base + "-" + i + extension);
		}
		return file;
	}

	/**
	 * Opens an example as a copy (#2905): the window has no file, so Save asks for a place, and the example's own path, which
	 * can be inside the app and stop working later, does not enter the recent files.
	 * @param example the example to open
	 */
	void openExample(ExampleLibrary.Example example) {
		new OpenFileUsingModulesActionListener(example.getFile(), example)
				.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "example"));
	}

	/**
	 * In the new window, takes an example's network to <i>Beliefs</i>, so that the first thing a new user sees is an answer
	 * (#2992). It does what <i>Compile</i> does, so a network that can't be compiled says why. Today's window stays in the
	 * editor, and so does a window that isn't a network's.
	 * @param window the example's window, already on the desktop
	 */
	private static void showAnswers(UnBBayesModule window) {
		if (WindowStyle.current() == WindowStyle.NEW && window instanceof NetworkWindow
				&& ((NetworkWindow) window).getNetWindowEdition() != null) {
			((NetworkWindow) window).getNetWindowEdition().getBtnCompile().doClick(0);
		}
	}

	/**
	 * Reads a network that comes with UnBBayes, an example (#2905) or a lesson's (#3354), as a copy: the window has no
	 * file, so Save asks for a place, and the path that was read doesn't enter the recent files.
	 *
	 * @param file   the file to read; Save offers its name
	 * @param module the window to read it into; the caller adds it to the desktop
	 * @param name   the name for the window's title
	 * @return the window, or null if the module opened nothing
	 * @throws IOException if the file can't be read
	 */
	public UnBBayesModule loadCopy(File file, UnBBayesModule module, String name) throws IOException {
		Runnable recentFiles = ConfigurationsController.getInstance().getConfigurations().rememberPreviewFiles();
		try {
			UnBBayesModule copy = controller.loadNet(file, module);
			if (copy != null) {
				String title = java.text.MessageFormat.format(resource.getString("exampleWindowTitle"), name);
				copy.putClientProperty(EXAMPLE_TITLE, title);
				copy.putClientProperty(EXAMPLE_FILE_NAME, file.getName());
				copy.setFile(null);
				copy.setTitle(title);
			}
			return copy;
		} finally {
			recentFiles.run(); // loading adds the file to them
		}
	}

	/** Opens a file as <i>File &gt; Open</i> does once it is chosen. */
	private void openFile(File file) {
		new OpenFileUsingModulesActionListener(file)
				.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "file"));
	}

	/** What the start page does (#2992). */
	class StartActions implements StartPage.Actions {

		private final Locale locale = unbbayes.util.ResourceController.newInstance().getDefaultLocale();

		public void newNetwork() {
			alNewBN.actionPerformed(new ActionEvent(UnBBayesFrame.this, ActionEvent.ACTION_PERFORMED, "start"));
		}

		public void openFile() {
			chooseFileToOpen();
		}

		/** The entries of <i>File &rsaquo; New from a plug-in</i>. The last one opens the plug-in manager at <i>More plug-ins</i>. */
		public JPopupMenu otherKinds() {
			JPopupMenu menu = new JPopupMenu();
			for (Component entry : newMenu.getMenuComponents()) {
				if (entry instanceof JMenuItem) {
					JMenuItem original = (JMenuItem) entry;
					JMenuItem item = new JMenuItem(original.getText(), original.getIcon());
					item.setToolTipText(original.getToolTipText());
					item.addActionListener(e -> original.doClick(0));
					menu.add(item);
				}
			}
			if (menu.getComponentCount() > 0) {
				menu.addSeparator();
			}
			menu.add(new JMenuItem(resource.getString("startMorePlugIns")))
					.addActionListener(e -> pluginManager.accept(true));
			return menu;
		}

		public List<StartPage.Recent> recentFiles() {
			unbbayes.gui.Configurations configurations = ConfigurationsController.getInstance().getConfigurations();
			List<StartPage.Recent> files = new ArrayList<StartPage.Recent>();
			for (String name : configurations.getPreviewOpenFiles()) {
				files.add(0, new StartPage.Recent(new File(name), configurations.getPreviewOpenedAt(name)));
			}
			files.sort((a, b) -> Long.compare(b.getOpenedAt(), a.getOpenedAt()));
			return files;
		}

		public void openRecent(File file) {
			UnBBayesFrame.this.openFile(file);
		}

		public void removeRecent(File file) {
			ConfigurationsController.getInstance().getConfigurations().getPreviewOpenFiles().remove(file.toString());
		}

		public void openExample(ExampleLibrary.Example example) {
			UnBBayesFrame.this.openExample(example);
		}

		public void allExamples() {
			showExamples();
		}

		public void gallery() {
			showGallery();
		}

		public void firstNetwork() {
			browse(WindowStyle.current() == WindowStyle.NEW ? DocsLinks.firstNetworkNewWindow(locale) : DocsLinks.firstNetwork(locale));
		}

		public void whatsNew() {
			browse(DocsLinks.whatsNew(locale));
		}

		private void browse(java.net.URI page) {
			DocsBrowser.open(UnBBayesFrame.this, page, DocsBrowser.DESKTOP, DocsBrowser.DIALOG);
		}
	}

	/**
	 * Opens the network of a window, with its evidence, in a window of its own (#2991). The copy has no file and counts as unsaved.
	 * Where the original shows its beliefs, the copy is compiled and shows them too.
	 * @return the window of the copy
	 * @throws NetworkCopy.PartsLostException if no format keeps everything; then nothing opens
	 */
	NetworkWindow openCopy(NetworkWindow original) throws NetworkCopy.PartsLostException {
		original.applyTypedText();
		NetworkWindow copy = new NetworkWindow(NetworkCopy.of(original));
		String name = nameForCopies(original);
		String title = titleOfCopy(name);
		copy.putClientProperty(COPY_OF, name);
		copy.putClientProperty(COPY_FOLDER, original.getFile() != null ? original.getFile().getAbsoluteFile().getParentFile()
				: original.getClientProperty(COPY_FOLDER));
		copy.putClientProperty(EXAMPLE_TITLE, title);
		copy.putClientProperty(EXAMPLE_FILE_NAME, title.replaceAll("[\\\\/:]", "_") + extensionFor(original)); // Save offers it
		copy.updateTitle();
		addWindow(copy);
		copy.markUnsavedCopy();
		copy.setDecimals(original.getDecimals());
		original.getController().getSENController().copyEvidenceTo(copy.getController().getSENController());
		if (original.isCompiled()) {
			new unbbayes.controller.CompilationThread(copy.getController(), copy);
		}
		if (original.getBeliefs() != null) {
			original.getBeliefs().giveWaitingTo(copy);
		}
		fileChanged();
		return copy;
	}

	/**
	 * Opens a network that was just made and has no file, such as a learned one (#3137): the new window shows its beliefs.
	 * It counts as unsaved until it is saved, so closing it asks.
	 *
	 * @param network the network, with its probabilities and positions; no other window may hold it
	 * @param name    the name for the network and its tab, which <i>Save</i> offers as the file's; where a tab has it
	 *                already, a number follows: <i>clinic 2</i>
	 * @param folder  where <i>Save</i> starts, or null for the current one
	 * @return the window of the network
	 */
	public NetworkWindow openUnsaved(ProbabilisticNetwork network, String name, File folder) {
		String title = name;
		for (int i = 2; hasWindow(title); i++) {
			title = name + " " + i;
		}
		network.setName(title); // the panel of the network shows it
		NetworkWindow window = new NetworkWindow(network);
		window.putClientProperty(EXAMPLE_TITLE, title);
		window.putClientProperty(EXAMPLE_FILE_NAME, title.replaceAll("[\\\\/:]", "_") + ".net");
		window.putClientProperty(COPY_FOLDER, folder);
		window.updateTitle();
		addWindow(window);
		window.markUnsavedCopy();
		showAnswers(window);
		fileChanged();
		return window;
	}

	/** @return "asia" for asia.net, and for the copies of it, also after they were saved under the name that Save offered */
	private static String nameForCopies(NetworkWindow original) {
		String offered = (String) original.getClientProperty(EXAMPLE_FILE_NAME);
		String fileName = original.getFile() != null ? original.getFile().getName() : offered;
		String copied = (String) original.getClientProperty(COPY_OF);
		if (copied != null && withoutExtension(fileName).equals(withoutExtension(offered))) {
			return copied;
		}
		return fileName == null ? original.getNet().getName() : withoutExtension(fileName);
	}

	private static String withoutExtension(String fileName) {
		return fileName.replaceFirst("(?<=.)\\.[^.]*$", "");
	}

	/** @return the extension of the original's file, or else the first one that its window can save */
	private static String extensionFor(NetworkWindow original) {
		String fileName = original.getFile() != null ? original.getFile().getName()
				: (String) original.getClientProperty(EXAMPLE_FILE_NAME);
		if (fileName != null) {
			return fileName.substring(withoutExtension(fileName).length());
		}
		String[] extensions = original.getSupportedFileExtensions(false);
		return extensions == null || extensions.length == 0 ? "" : "." + extensions[0];
	}

	/** @return "asia (copy)", or with a number if a window has that name already */
	private String titleOfCopy(String name) {
		String title = java.text.MessageFormat.format(resource.getString("copyWindowTitle"), name);
		for (int i = 2; hasWindow(title); i++) {
			title = java.text.MessageFormat.format(resource.getString("copyWindowTitleNumber"), name, String.valueOf(i));
		}
		return title;
	}

	private boolean hasWindow(String title) {
		return Arrays.stream(desktop.getAllFrames()).anyMatch(each -> title.equals(each.getTitle()) || each instanceof NetworkWindow
				&& ((NetworkWindow) each).getFile() != null && title.equals(withoutExtension(((NetworkWindow) each).getFile().getName())));
	}

	/** Does what <i>File &rsaquo; Open…</i> does, for a card of a plug-in's page (#4747). */
	public void chooseFileToOpen() {
		alOpen.actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "start"));
	}

	/** Shows File &gt; Open Example, also for a module's own button. The lists are read now, not at start-up. */
	public void showExamples() {
		new OpenExampleDialog(this, exampleGroups(), this::openExample, this::showGallery).setVisible(true);
	}

	void showGallery() {
		// the checked download is opened the way a chosen file is (module choice, load warnings)
		GalleryOpenDialog.show(this, file -> new OpenFileUsingModulesActionListener(file)
				.actionPerformed(new ActionEvent(UnBBayesFrame.this, ActionEvent.ACTION_PERFORMED, "gallery")));
	}

	/** @return the app's own examples, in the order of their list */
	private List<ExampleLibrary.Example> coreExamples() {
		return ExampleLibrary.read(ApplicationDirectory.resolve("examples"), Arrays.asList("net", "dne", "xml"),
				Locale.getDefault());
	}

	/** @return the app's own examples first, then those of each installed plug-in that has an examples folder */
	List<ExampleLibrary.Group> exampleGroups() {
		List<ExampleLibrary.Group> groups = new ArrayList<ExampleLibrary.Group>();
		groups.add(new ExampleLibrary.Group(resource.getString("exampleCoreGroup"), coreExamples()));
		List<ExampleLibrary.Group> plugins = new ArrayList<ExampleLibrary.Group>();
		List<String> extensions = null;
		for (PluginDescriptor plugin : getUnbbayesPluginContextHolder().getPluginManager().getRegistry().getPluginDescriptors()) {
			try {
				// plugin.xml is at the top of the plug-in's folder, whether that is the app's or the user's
				File folder = new File(new File(plugin.getLocation().toURI()).getParentFile(), "examples");
				if (folder.isDirectory()) {
					if (extensions == null) { // asks every module, so only when a plug-in has examples
						extensions = new ArrayList<String>(Arrays.asList(getAllSupportedFileExtensions(getPluginMap().values())));
						extensions.remove("txt"); // data sets are not models
					}
					String name = displayName(plugin);
					for (PluginDescriptor other : getUnbbayesPluginContextHolder().getPluginManager().getRegistry().getPluginDescriptors()) {
						if (other != plugin && displayName(other).equalsIgnoreCase(name)) {
							name = plugin.getId(); // "NoisyMax" is the end of two ids: say which one
							break;
						}
					}
					plugins.add(new ExampleLibrary.Group(name, ExampleLibrary.read(folder, extensions, Locale.getDefault())));
				}
			} catch (Exception e) { // one plug-in never hides the others
				Debug.println(getClass(), "Could not list the examples of " + plugin.getId(), e);
			}
		}
		Collections.sort(plugins, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
		groups.addAll(plugins);
		return groups;
	}

	/** @return the name of the plug-in's module, as the menus show it, if it has just one; else the end of the plug-in's id */
	private static String displayName(PluginDescriptor plugin) {
		String name = null;
		int modules = 0;
		for (Extension extension : plugin.getExtensions()) {
			if ("Module".equals(extension.getExtendedPointId()) && extension.getParameter("name") != null) {
				name = extension.getParameter("name").valueAsString();
				modules++;
			}
		}
		if (modules == 1) {
			return name;
		}
		String end = plugin.getId().substring(plugin.getId().lastIndexOf('.') + 1);
		return Character.toUpperCase(end.charAt(0)) + end.substring(1);
	}

	/** File > Save and File > Save as: saves the window in front, and says how it went. */
	void saveSelectedWindow(boolean saveAs) {
		// the menu entries stay on while the menu is closed, so the shortcut arrives here on any window (#4871)
		if (!canSaveWindowInFront()) {
			Debug.println(this.getClass(), "No focused window to save.");
			return;
		}
		JInternalFrame selected = desktop.getSelectedFrame();
		if (selected instanceof CasesWindow) {
			((CasesWindow) selected).toNetwork(); // the table is a part of that window's network
			selected = desktop.getSelectedFrame();
		}
		setCursor(new Cursor(Cursor.WAIT_CURSOR));
		try {
			UnBBayesModule module = (UnBBayesModule) selected;
			showSaveResult(module, saveModule(module, saveAs, false), false);
		} finally {
			setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
		}
	}

	/**
	 * The file to save a window to: its own, or the one the user chooses if it has none, if its format cannot be written
	 * or for Save as. The window takes the chosen file; cancelled, it keeps what it had (#2905).
	 * @return the file, or null if the user cancelled
	 */
	private File fileToSave(UnBBayesModule window, boolean saveAs) {
		File file = window.getFile();
		boolean supports = true;
		if (file != null && !saveAs) {
			try {
				supports = window.getIO().supports(file, false);
			} catch (Exception e) {
				Debug.println(getClass(), e.getMessage(), e);
			}
		}
		chosenFormats = null;
		plainSave = !(file == null || saveAs || !supports);
		if (!plainSave) {
			file = chooseFile(window.getSupportedFilesDescription(false), window.getSupportedFileExtensions(false));
			if (file != null) {
				window.setFile(file);
			}
		}
		return file;
	}

	/**
	 * Saves a window to its file, or to the one the user chooses. If that fails, the window keeps the file it had, so that
	 * its title does not name a file that was never written and saving again asks again.
	 * @param closes whether the window closes once it is saved
	 * @return as {@link #writeModule(UnBBayesModule, File, List)}
	 */
	private String saveModule(UnBBayesModule module, boolean saveAs, boolean closes) {
		refusedFormatKeeper = null;
		applyTypedText(module);
		if (module instanceof NetworkWindow && ((NetworkWindow) module).getRefusedName() != null) {
			// nothing is saved while a refused name stands in the panel
			return ((NetworkWindow) module).explainRefusedName(false);
		}
		if (module instanceof NetworkWindow && !saveQuestions.savesWithMarks((NetworkWindow) module, closes)) {
			return "";
		}
		File before = module.getFile();
		List<File> own = ownFiles(module);
		File file = fileToSaveAfterAsking(module, saveAs);
		if (file == null) {
			return "";
		}
		String problem = writeModule(module, file, own);
		if (problem == null && module instanceof NetworkWindow) {
			saveQuestions.saved((NetworkWindow) module);
			if (((NetworkWindow) module).notesLeftOut(fileOnDisk(file))) {
				((NetworkWindow) module).setStatus(resource.getString("notesNotKept"));
			}
		}
		if (problem != null && !file.equals(before)) {
			module.setFile(before);
			fileChanged();
		}
		return problem;
	}

	/**
	 * As {@link #fileToSave(UnBBayesModule, boolean)}, asking first what the window wants asked before the file that was
	 * read is written over ({@link UnBBayesModule#getSaveOverQuestion(BaseIO)}).
	 * @return the file, or null if the user cancelled; then the window keeps the file it had
	 */
	private File fileToSaveAfterAsking(UnBBayesModule module, boolean saveAs) {
		File read = module.getFile();
		// taken before a file is chosen: the window takes the chosen one
		List<File> readFiles = filesOfTheModel(module);
		BaseIO readBy = formatOf(module, read);
		boolean chooses = saveAs;
		while (true) {
			File file = fileToSave(module, chooses);
			if (file == null) {
				return null;
			}
			BaseIO writer = chosenFormats == null ? module.getIO() : chosenFormats.getChosen();
			// without a list, the delegator stands for the format: it has nothing of its own to say
			String question = saveOverQuestion(module, writer, chosenFormats == null ? null : readBy);
			if (question == null || !writesOver(module, writer, file, readFiles)) {
				return file;
			}
			int answer = askToSaveOver(question);
			if (answer == 1) {
				return file;
			}
			module.setFile(read);
			fileChanged();
			if (answer != 0) { // Cancel, Esc or the close button of the question
				chosenFormats = null;
				plainSave = false;
				return null;
			}
			chooses = true;
		}
	}

	/**
	 * @param writer the format that is going to write
	 * @param readBy the format that the model was read with, or null if unknown
	 * @return what to ask before this format writes over the model's files: the window's question, else that of a format
	 * that is not the model's own, else null
	 */
	private static String saveOverQuestion(UnBBayesModule module, BaseIO writer, BaseIO readBy) {
		String question = module.getSaveOverQuestion(writer);
		if (question == null && readBy != null && writer.getFormatClass() != readBy.getFormatClass()) {
			question = writer.getSaveOverQuestion(module.getPersistingGraph());
		}
		return question;
	}

	/** @return 0 for <i>Save as…</i>, 1 for <i>Save over it</i>, another number for <i>Cancel</i> */
	private int askToSaveOver(String question) {
		Object[] answers = { resource.getString("saveOverSaveAs"), resource.getString("saveOverReplace"),
				resource.getString("closeCancel") };
		return JOptionPane.showOptionDialog(this, question, resource.getString("saveOverTitle"),
				JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE, null, answers, answers[0]);
	}

	/** @return the file that the window was read from, with those that its format writes beside it */
	private static List<File> filesOfTheModel(UnBBayesModule module) {
		List<File> files = new ArrayList<File>();
		File read = module.getFile();
		if (read != null) {
			files.add(fileOnDisk(read));
			BaseIO io = module.getIO();
			if (io instanceof FileExtensionIODelegator) {
				// the delegator says nothing when two formats could write the file
				io = ((FileExtensionIODelegator) io).getPresentFormat(read);
			}
			if (io != null) {
				files.addAll(io.getFilesWritten(read, module.getPersistingGraph()));
			}
		}
		return files;
	}

	/** @return whether writing the chosen file with this format would write over one of the model's files */
	private static boolean writesOver(UnBBayesModule module, BaseIO writer, File chosen, List<File> model) {
		List<File> written = new ArrayList<File>(writer.getFilesWritten(chosen, module.getPersistingGraph()));
		written.add(chosen);
		String[] endings = writer.getSupportedFileExtensions(false);
		if (chosen.getName().indexOf('.') < 0 && endings != null && endings.length > 0) {
			written.add(new File(chosen.getPath() + "." + endings[0])); // a format may add it
		}
		for (File file : written) {
			for (File own : model) {
				try {
					if (file.exists() && own.exists() && Files.isSameFile(file.toPath(), own.toPath())) {
						return true;
					}
				} catch (IOException e) {
					Debug.println(UnBBayesFrame.class, e.getMessage(), e);
					return true; // better one question too many than a file lost
				}
			}
		}
		return false;
	}

	/**
	 * The tabs read a window's file again (#2982). A title with the same file name sends no event, and a plug-in's
	 * window may not change its title at all.
	 */
	private void fileChanged() {
		if (windowTabs != null) {
			windowTabs.syncLater();
		}
	}

	/**
	 * Saves a UnBBayes module in a File, and shows a message that says whether it worked.
	 * 
	 * @param currentWindow module for saving
	 * 
	 * @param file file to save the module.
	 */
	/**
	 * Saves a window as <i>File &rsaquo; Save</i> does, and says what went wrong. A save that works shows no message box,
	 * as this may be one step of closing; the window says in its own words what was saved.
	 * @return whether it was saved
	 */
	public boolean save(UnBBayesModule module) {
		String problem = saveModule(module, false, false);
		return showSaveResult(module, problem, true) && !"".equals(problem);
	}

	protected void saveNetwork(UnBBayesModule currentWindow, File file) {
		showSaveResult(currentWindow, writeModule(currentWindow, file, ownFiles(currentWindow)), false);
	}

	/**
	 * Tells the user what came of saving, as returned by {@link #writeModule(UnBBayesModule, File, List)}. Beside what
	 * went wrong there is <i>Save as…</i> (#2223), unless a refused name stands in the panel.
	 * @param closes whether the window closes once it is saved; then a save that works says nothing
	 * @return whether the window is saved
	 */
	private boolean showSaveResult(UnBBayesModule module, String problem, boolean closes) {
		while (problem != null && problem.length() > 0) {
			if (module instanceof NetworkWindow && ((NetworkWindow) module).getRefusedName() != null) {
				JOptionPane.showMessageDialog(this, problem, resource.getString("error"), JOptionPane.ERROR_MESSAGE);
				return false; // Save as would only fail the same way
			}
			Object[] answers = { resource.getString("saveOverSaveAs"), resource.getString("closeCancel") };
			if (JOptionPane.showOptionDialog(this, problem, resource.getString("error"), JOptionPane.YES_NO_OPTION,
					JOptionPane.ERROR_MESSAGE, null, answers, answers[0]) != 0) {
				return false;
			}
			bringToFront(module); // the file window offers the formats of the window in front
			offeredFormat = refusedFormatKeeper;
			try {
				problem = saveModule(module, true, closes);
			} finally {
				offeredFormat = null;
			}
		}
		if (problem != null) {
			return false;
		}
		if (!closes) {
			JOptionPane.showMessageDialog(this, resource.getString("saveSucess"), resource.getString("sucess"),
					JOptionPane.INFORMATION_MESSAGE);
		}
		return true;
	}

	/**
	 * Writes a module to a file, without a message about the result.
	 * @param own the files the module had before, which may be replaced without a question
	 * @return null if it was saved; empty if the user cancelled; else what went wrong
	 */
	private String writeModule(UnBBayesModule currentWindow, File file, List<File> own) {
		applyTypedText(currentWindow);
		refusedFormatKeeper = null;
		boolean plain = plainSave;
		try {
			BaseIO io = currentWindow.getIO();
			SaveFormatPanel formats = chosenFormats;
			chosenFormats = null;
			try {
				if (formats == null) {
					FileExtensionIODelegator all = io instanceof FileExtensionIODelegator ? (FileExtensionIODelegator) io : null;
					if (all != null) {
						all.setKeepingFormat(plainSave);
					}
					try {
						controller.saveNet(file, currentWindow);
					} finally {
						plainSave = false;
						if (all != null) {
							all.setKeepingFormat(false);
						}
					}
				} else { // the user chose the format, so there is nothing left to ask
					io = formats.getChosen();
					formats.applyOption();
					try {
						controller.saveNet(file, io, currentWindow.getPersistingGraph());
						if (currentWindow.getIO() instanceof FileExtensionIODelegator) {
							((FileExtensionIODelegator) currentWindow.getIO()).savedBy(file, io); // so Save keeps the format
						}
					} finally {
						formats.resetOption();
					}
				}
			} catch (FileExtensionIODelegator.MoreThanOneCompatibleIOException more) {
				// Loading treats this in the module, because only the module knows its formats. Saving treats it here,
				// because the window to save is known: ask the user which format to write.
				String[] possibleValues = FileExtensionIODelegator.getNamesFromIOs(more.getIOs());
				String selectedValue = (String) JOptionPane.showInputDialog(
						UnBBayesFrame.this,
						resource.getString("IOConflictMessage"),
						resource.getString("IOConflictTitle"),
						JOptionPane.INFORMATION_MESSAGE, null, possibleValues,
						possibleValues[0]);
				if (selectedValue == null) {
					return "";
				}
				io = FileExtensionIODelegator.findIOByName(more.getIOs(), selectedValue);
				// only now is it known which files this writes, so the file window could not ask (#3047)
				List<File> written = io.getFilesWritten(file, currentWindow.getPersistingGraph());
				// nor what this format replaces, which can be asked about only now (#2223)
				BaseIO readBy = formatOf(currentWindow, file);
				String question = saveOverQuestion(currentWindow, io, readBy);
				if (question != null && writesOver(currentWindow, io, file, plain ? filesOfTheModel(currentWindow) : own)) {
					int answer = askToSaveOver(question);
					if (answer == 0) {
						return saveModule(currentWindow, true, false);
					}
					if (answer != 1) {
						return "";
					}
				} else if (!SaveFileChooser.confirmsReplacing(this, resource, existingFiles(written, own))) {
					return "";
				}
				controller.saveNet(file, io, currentWindow.getPersistingGraph());
				if (currentWindow.getIO() instanceof FileExtensionIODelegator) {
					((FileExtensionIODelegator) currentWindow.getIO()).savedBy(file, io); // so Save keeps the format
				}
			}
			showSavedFileName(currentWindow, file);
			if (currentWindow instanceof NetworkWindow) {
				((NetworkWindow) currentWindow).markSaved(io, fileOnDisk(file));
			}
			ConfigurationsController.getInstance().addFileToListRecentFiles(file);
			return null;
		} catch (Exception e) {
			Debug.println(getClass(), "Could not save Bayesian Network", e);
			if (e instanceof SaveRefusedException) {
				refusedFormatKeeper = ((SaveRefusedException) e).getFormatThatKeeps();
			}
			return e.getMessage() == null || e.getMessage().length() == 0 ? e.toString() : e.getMessage();
		}
	}

	/** @return the file that saving wrote: a format may add its extension to a name that has none, such as ".net.gz" */
	private static File fileOnDisk(final File chosen) {
		File newest = chosen;
		File[] candidates = chosen.isFile() || chosen.getParentFile() == null ? null
				: chosen.getParentFile().listFiles((folder, name) -> name.startsWith(chosen.getName() + "."));
		if (candidates != null) {
			for (File candidate : candidates) {
				if (candidate.lastModified() > newest.lastModified()) { // 0 for the chosen one, which does not exist
					newest = candidate;
				}
			}
		}
		return newest;
	}

	/** Takes over what is typed, before a question about it. */
	private static void applyTypedText(UnBBayesModule module) {
		if (module instanceof NetworkWindow) {
			((NetworkWindow) module).applyTypedText();
		} else if (module != null) {
			commitRows(module.getContentPane()); // an editor that shows the pane of another window, as OOBN's (#5054)
		}
	}

	/** Applies what is typed in the row above the canvas of each editor pane inside. */
	private static void commitRows(Container in) {
		for (Component each : in.getComponents()) {
			if (each instanceof PNEditionPane) {
				((PNEditionPane) each).commitRow();
			} else if (each instanceof Container) {
				commitRows((Container) each);
			}
		}
	}

	/** @return whether something is marked in a window that saving wouldn't keep either */
	private String notInAnyFile(UnBBayesModule module) {
		return module instanceof NetworkWindow ? saveQuestions.getWhatFileLacks((NetworkWindow) module) : null;
	}

	/** Whether to ask before this window closes. A module that cannot tell is asked about, never closed silently. */
	private static boolean hasUnsavedChanges(UnBBayesModule module) {
		try {
			return module.hasUnsavedChanges();
		} catch (RuntimeException e) {
			Debug.println(UnBBayesFrame.class, "Could not tell whether " + module.getTitle() + " has changes", e);
			return true;
		}
	}

	/** @return the name of a window's tab (#2982) */
	private static String tabName(JInternalFrame window) {
		return window instanceof UnBBayesModule ? nameOf((UnBBayesModule) window) : window.getTitle();
	}

	private void addRecentFiles(JMenu recentFilesMenu) {
		for (String nameOfFile : ConfigurationsController.getInstance().getConfigurations().getPreviewOpenFiles()) {
			JMenuItem fileMenuItem = new JMenuItem(nameOfFile);
			fileMenuItem.addActionListener(new OpenFileUsingModulesActionListener(new File(nameOfFile)));
			recentFilesMenu.add(fileMenuItem);
		}
	}

	/** Fills <i>File</i> as on the page of Core 5.0 (#2983): <i>New network</i> first, and what plug-ins make after it. */
	private void fillFileMenu(JMenu fileMenu, final JMenu recent, JMenuItem newNetwork, JMenuItem open, JMenuItem example,
			JMenuItem gallery, JMenuItem getAll, final JMenuItem save, final JMenuItem saveAs, JMenuItem exit) {
		// New from a plug-in has only what plug-ins add to it, and hides without them
		newMenu.remove(newNetwork);
		name(newNetwork, "fileNewNetwork");
		name(newMenu, "fileNewFromPlugIn");
		name(recent, "fileOpenRecent");
		open.setText(resource.getString("barOpen"));
		example.setText(resource.getString("fileOpenExample"));
		gallery.setText(resource.getString("fileOpenFromGallery"));
		getAll.setText(resource.getString("fileGetAllGallery"));
		saveAs.setText(resource.getString("fileSaveAs"));
		final JMenuItem print = new JMenuItem();
		name(print, "filePrint");
		print.setAccelerator(Shortcuts.menuKey(KeyEvent.VK_P));
		print.addActionListener(e -> PrintChoice.ask(this, getSelectedWindow(), false, resource));
		final JMenuItem picture = new JMenuItem();
		name(picture, "filePicture");
		picture.addActionListener(e -> PrintChoice.ask(this, getSelectedWindow(), true, resource));
		for (JMenuItem item : new JMenuItem[] { newNetwork, newMenu, open, example, gallery, getAll, recent, null, save,
				saveAs, null, print, picture, null, exit }) {
			if (item == null) {
				fileMenu.addSeparator();
			} else {
				item.setIcon(null);
				fileMenu.add(item);
			}
		}
		recent.setEnabled(recent.getMenuComponentCount() > 0);
		// Like Edit: off only while the menu is open, because an entry that is off takes its shortcut with it
		fileMenu.addMenuListener(new MenuListener() {
			public void menuSelected(MenuEvent e) {
				boolean canSave = canSaveWindowInFront();
				save.setEnabled(canSave);
				saveAs.setEnabled(canSave);
				save.setToolTipText(saveOffReason());
				saveAs.setToolTipText(saveOffReason());
				print.setEnabled(PrintChoice.canPrint(getSelectedWindow()));
				picture.setEnabled(print.isEnabled());
				recent.removeAll();
				addRecentFiles(recent);
				recent.setEnabled(recent.getMenuComponentCount() > 0);
			}

			public void menuDeselected(MenuEvent e) {
				save.setEnabled(true);
				saveAs.setEnabled(true);
				print.setEnabled(true);
				picture.setEnabled(true);
			}

			public void menuCanceled(MenuEvent e) {
				menuDeselected(e);
			}
		});
	}

	private void name(JMenuItem item, String key) {
		item.setText(resource.getString(key));
		item.setMnemonic(resource.getString(key + "Mn").charAt(0));
	}

	/** Adds the two ways to tile, <i>Cascade</i> and <i>Tabs</i> to the <i>Window</i> menu, with a mark at the one of now (#2982). */
	private void addArrangements(JMenu windowMenu) {
		ButtonGroup group = new ButtonGroup();
		for (final WindowTabs.Arrangement one : new WindowTabs.Arrangement[] { WindowTabs.Arrangement.TILE,
				WindowTabs.Arrangement.TILE_DOWN, WindowTabs.Arrangement.CASCADE, WindowTabs.Arrangement.TABS }) {
			String key = one == WindowTabs.Arrangement.TILE ? "windowTileItem"
					: one == WindowTabs.Arrangement.TILE_DOWN ? "windowTileDownItem"
					: one == WindowTabs.Arrangement.CASCADE ? "cascadeItem" : "windowTabsItem";
			final JMenuItem item = new JRadioButtonMenuItem(resource.getString(key),
					one == windowTabs.getArrangement());
			item.setMnemonic(resource.getString(key + "Mn").charAt(0));
			item.addActionListener(e -> windowTabs.arrange(one));
			windowTabs.addPropertyChangeListener(WindowTabs.ARRANGEMENT_PROPERTY,
					e -> item.setSelected(e.getNewValue() == one));
			if (one == WindowTabs.Arrangement.TILE || one == WindowTabs.Arrangement.TILE_DOWN) {
				offerWithTwoWindows(item);
			}
			group.add(item);
			windowMenu.add(item);
		}
	}

	/** Switches a way to tile off while fewer than two windows are open, and its tooltip then says why (#2982). */
	private void offerWithTwoWindows(AbstractButton button) {
		String tooltip = button.getToolTipText();
		PropertyChangeListener update = e -> {
			button.setEnabled(windowTabs.canTile());
			button.setToolTipText(windowTabs.canTile() ? tooltip : resource.getString("windowTileNeedsTwo"));
		};
		windowTabs.addPropertyChangeListener(WindowTabs.CAN_TILE_PROPERTY, update);
		update.propertyChange(null);
	}

	/** @return the file of a window's tab (#2982), or null */
	private static File fileForTab(JInternalFrame window) {
		return window instanceof UnBBayesModule ? ((UnBBayesModule) window).getFile() : null;
	}

	/** @return whether a window's tab has the dot of unsaved changes (#2982); null while it compiles, when it can't be told */
	private static Boolean unsavedForTab(JInternalFrame window) {
		if (window instanceof NetworkWindow && ((NetworkWindow) window).isCompiling()) {
			return null;
		}
		return window instanceof UnBBayesModule && hasUnsavedChanges((UnBBayesModule) window);
	}

	/** @return the name of a window's file, or of its content while it has no file */
	private static String nameOf(UnBBayesModule module) {
		if (module.getFile() != null) {
			return module.getFile().getName();
		}
		if (module.getClientProperty(EXAMPLE_TITLE) == null && module instanceof NetworkWindow) {
			return ((NetworkWindow) module).getNet().getName();
		}
		return module.getTitle();
	}

	/** @return a sentence about what the format of the last save could not keep, or null if there are other changes too */
	private static String notKept(UnBBayesModule module) {
		Set<String> parts = module instanceof NetworkWindow ? ((NetworkWindow) module).getOnlyNotKept()
				: Collections.<String>emptySet();
		if (parts.isEmpty()) {
			return null;
		}
		Set<String> names = new java.util.TreeSet<String>();
		for (String part : parts) {
			names.add(resource.getString(part.endsWith("/size") || part.equals("net/node size") ? "notKeptSize"
					: part.endsWith("/counts") ? "notKeptCounts"
					: part.endsWith("/notes") ? "notKeptNotes"
					: part.endsWith("/" + NetworkContent.DISTRIBUTION) ? "notKeptDistribution"
					: part.endsWith("/position") ? "notKeptPosition" // the NET reader moves nodes at 0 or less
					: "notKeptOther"));
		}
		StringBuilder list = new StringBuilder();
		for (String name : names) {
			list.append(list.length() == 0 ? "" : ", ").append(name);
		}
		return java.text.MessageFormat.format(resource.getString("notKept"), list);
	}

	/** Brings a window to the front, so that the file window and the question are about what the user sees. */
	private static void bringToFront(JInternalFrame module) {
		try {
			if (module.isIcon()) {
				module.setIcon(false);
			}
			module.setSelected(true);
		} catch (PropertyVetoException e) {
			Debug.println(UnBBayesFrame.class, "Could not bring " + module.getTitle() + " to the front", e);
		}
	}

	/**
	 * Asks about evidence that no file has (#5022), and saves it if the user wants that.
	 * @return whether the window can close, or hand its model to a window that won't ask
	 */
	public boolean confirmEvidence(UnBBayesModule module) {
		if (!module.hasUnsavedEvidence()) {
			return true;
		}
		bringToFront(module);
		boolean canSave = module.canSaveEvidence();
		Object[] answers = canSave
				? new Object[] { resource.getString("closeSaveEvidence"), resource.getString("closeDontSave"),
						resource.getString("closeCancel") }
				: new Object[] { resource.getString("closeAnyway"), resource.getString("closeCancel") };
		int answer = JOptionPane.showOptionDialog(this,
				java.text.MessageFormat.format(resource.getString(canSave ? "closeEvidence" : "closeEvidenceNoSave"),
						nameOf(module)),
				resource.getString(canSave ? "closeEvidenceTitle" : "closeEvidenceNoSaveTitle"), JOptionPane.DEFAULT_OPTION,
				JOptionPane.QUESTION_MESSAGE, null, answers, answers[canSave ? 0 : 1]); // without a save, Cancel
		if (!canSave) {
			return answer == 0;
		}
		return answer == 1 || answer == 0 && module.saveEvidence();
	}

	/**
	 * Asks what to do with the unsaved changes of a window that is closing (#2908), and saves them if the user wants that.
	 * @return whether the window can close: it has no changes, they were saved, or the user does not want them
	 */
	private boolean confirmClose(UnBBayesModule module) {
		if (module instanceof PageWindow) {
			return confirmLeave(module);
		}
		applyTypedText(module);
		// the model first, then the evidence: "Don't save" for one is no answer about the other
		return confirmChanges(module) && confirmEvidence(module);
	}

	/** @return whether the window can close as far as its file goes */
	private boolean confirmChanges(UnBBayesModule module) {
		while (hasUnsavedChanges(module)) {
			bringToFront(module);
			String notKept = notKept(module);
			// what a format cannot keep needs another file, so the button says so
			Object[] answers = { resource.getString(notKept == null ? "closeSave" : "closeSaveAs"),
					resource.getString(notKept == null ? "closeDontSave" : "closeAnyway"),
					resource.getString("closeCancel") };
			String question = notKept == null
					? java.text.MessageFormat.format(resource.getString("closeQuestion"), nameOf(module))
					: java.text.MessageFormat.format(resource.getString("closeNotKept"), nameOf(module), notKept);
			int answer = JOptionPane.showOptionDialog(this, question, resource.getString("closeQuestionTitle"),
					JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE, null, answers, answers[0]);
			if (answer == 1) {
				return true;
			}
			if (answer != 0) { // Cancel, Esc or the close button of the question
				return false;
			}
			String problem = saveModule(module, notKept != null, true);
			if (problem != null && !showSaveResult(module, problem, true)) {
				return false; // not saved, so the window stays
			}
			if (!hasUnsavedChanges(module)) {
				return true; // saving has asked about what is marked, so closing doesn't
			}
		}
		if (notInAnyFile(module) == null) {
			return true;
		}
		bringToFront(module);
		return saveQuestions.closesWithMarks((NetworkWindow) module);
	}

	/** @return whether a page may close: there is nothing to lose in it, or the person says so */
	private boolean confirmLeave(UnBBayesModule page) {
		PageWindow.CloseQuestion question = ((PageWindow) page).getCloseQuestion();
		if (question == null) {
			return true;
		}
		bringToFront(page);
		Object[] answers = { question.getLeave(), resource.getString("closeCancel") };
		return JOptionPane.showOptionDialog(this, question.getText(), question.getTitle(), JOptionPane.YES_NO_OPTION,
				JOptionPane.QUESTION_MESSAGE, null, answers, answers[1]) == 0;
	}

	/** Ends the program, after {@link #confirmQuit()}. */
	private void exit() {
		saveSettings();
		end();
	}

	private void saveSettings() {
		try {
			controller.saveConfigurations();
		} catch (IOException e) {
			Debug.println(getClass(), "Could not save configurations", e);
		}
	}

	private void end() {
		setVisible(false);
		dispose();
		System.exit(0);
	}

	private JMenuItem managePluginsMenuItem;

	/** Shows the plug-in manager: with true at <i>More plug-ins</i>, with false at <i>Installed</i>. Tests put another in its place. */
	java.util.function.Consumer<Boolean> pluginManager = this::managePlugins;

	/** The start page of the new window style, or null. */
	private StartPage startPage;

	/** Whether the message at the start was looked for. A reload of the plug-ins isn't a start. */
	private boolean askedAtStart;

	/**
	 * With the new window style, the first start says in one message which plug-ins need attention, from the plug-in manager (#4072); in any other case,
	 * the notice of the loader says what the console said.
	 */
	private void showPluginProblems() {
		if (askedAtStart || java.awt.GraphicsEnvironment.isHeadless()
				|| WindowStyle.current() != WindowStyle.NEW && !PluginManagerWindow.isRestarted(getUnbbayesPluginContextHolder())) {
			PluginProblemsNotice.showIfNew(this, this.getUnbbayesPluginContextHolder());
			return;
		}
		askedAtStart = true;
		// taken now, so that the window shows each once: what the message names isn't repeated, and the rest still reaches the user
		List<String> problems = getUnbbayesPluginContextHolder().takeUnshownPluginProblems();
		List<RefusedPlugin> refused = getUnbbayesPluginContextHolder().takeUnshownRefusals();
		javax.swing.SwingUtilities.invokeLater(() -> PluginManagerWindow.atStart(this, getUnbbayesPluginContextHolder(), this::restartWith,
				this::countPluginProblems, this::showPluginChanges, refused, problems,
				(leftRefused, leftProblems) -> PluginProblemsNotice.show(this, leftRefused, leftProblems)));
	}

	/** <i>6 plug-ins were changed. Show</i>, at the bottom of the start page (#4558). The old window style has no such page. */
	private void showPluginChanges(int made) {
		if (startPage != null) {
			startPage.setNews(made > 0 ? PluginManagerWindow.saysChanged(made) : null, PluginManagerWindow.saysShow(),
					() -> pluginManager.accept(false));
		}
	}

	/** <i>Manage plug-ins… (5)</i>: how many need attention. */
	private void countPluginProblems(int count) {
		if (managePluginsMenuItem != null && count > 0) {
			managePluginsMenuItem.setText(resource.getString("managePlugins") + " (" + count + ")");
		}
	}

	/** Restarts after asking about unsaved work (#4069). */
	private void restartWith(Runnable again) {
		if (confirmQuit()) {
			saveSettings(); // before the new UnBBayes starts and reads them, and not after that
			again.run();
			end();
		}
	}

	/** Shows the plug-in manager (#4069). */
	private void managePlugins(boolean isMore) {
		showPluginChanges(0); // opened another way: the window says it
		PluginManagerWindow.open(this, getUnbbayesPluginContextHolder(), isMore, this::restartWith);
	}

	/**
	 * Asks once about every window with unsaved changes before UnBBayes quits (#2908), and saves the ones the user leaves
	 * checked. A window that could not be saved brings the question back, with the reason; the saved ones leave the list.
	 * @return whether UnBBayes can quit
	 */
	boolean confirmQuit() {
		boolean isNew = windowTabs != null;
		if (!isNew && refuseToCloseWhileCompiling()) {
			return false;
		}
		for (JInternalFrame window : desktop.getAllFrames()) {
			if (window instanceof UnBBayesModule && window instanceof PageWindow && !confirmLeave((UnBBayesModule) window)) {
				return false;
			}
		}
		Set<UnBBayesModule> evidenceSaved = new java.util.HashSet<UnBBayesModule>();
		List<QuitDialog.Line> lines = Collections.<QuitDialog.Line>emptyList();
		while (true) {
			lines = linesForQuitting(lines, evidenceSaved);
			if (lines.isEmpty()) {
				return !isNew || closeAllToQuit();
			}
			final QuitDialog dialog = new QuitDialog(this, lines, resource);
			if (isNew) {
				dialog.follow(this::getCalculating, () -> linesForQuitting(dialog.getLines(), evidenceSaved));
			}
			if (!dialog.ask()) {
				return false;
			}
			lines = dialog.getLines();
			boolean allSaved = true;
			for (QuitDialog.Line line : lines) {
				if (line.save && line.evidence) {
					bringToFront(line.module);
					line.failed = !line.module.saveEvidence();
					if (line.failed) { // the editor has said why, if it wasn't cancelled
						line.message = resource.getString("quitNotSaved");
						allSaved = false;
					} else {
						evidenceSaved.add(line.module);
					}
				} else if (line.save) {
					bringToFront(line.module);
					String problem = saveModule(line.module, notKept(line.module) != null, true);
					if (line.module instanceof NetworkWindow && ((NetworkWindow) line.module).getRefusedName() != null) {
						problem = ((NetworkWindow) line.module).explainRefusedName(true); // the line says "not saved" itself
					}
					if (line.module instanceof NetworkWindow && saveQuestions.isCorrecting()) {
						return false; // the user sees the place to correct now
					}
					line.failed = problem != null && problem.length() > 0;
					if (problem != null) {
						line.message = (resource.getString("quitNotSaved") + " " + problem).trim();
					}
					allSaved &= problem == null && !hasUnsavedChanges(line.module);
				}
			}
			if (allSaved && !isNew) {
				return true;
			}
			if (allSaved && getCalculating().isEmpty()) {
				return closeAllToQuit();
			}
		}
	}

	/**
	 * @param before the lines that were shown before: what the user checked, and why a file wasn't saved, stays
	 * @return a line for each window that would lose something, or that is still calculating
	 */
	private List<QuitDialog.Line> linesForQuitting(List<QuitDialog.Line> before, Set<UnBBayesModule> evidenceSaved) {
		Set<UnBBayesModule> calculating = getCalculating();
		List<QuitDialog.Line> lines = new ArrayList<QuitDialog.Line>();
		JInternalFrame[] frames = desktop.getAllFrames(); // the one in front first
		if (windowTabs != null) {
			java.util.Arrays.sort(frames, java.util.Comparator.comparingInt(windowTabs::positionOf));
		}
		for (JInternalFrame frame : frames) {
			if (!(frame instanceof UnBBayesModule)) {
				continue;
			}
			UnBBayesModule module = (UnBBayesModule) frame;
			if (calculating.contains(module)) { // its changes can't be told until it is done
				QuitDialog.Line line = new QuitDialog.Line(module, nameOf(module), resource.getString("quitCalculating"));
				line.calculating = true;
				line.before = lineToKeep(before, module);
				line.save = false;
				lines.add(line);
				continue;
			}
			applyTypedText(module);
			if (!hasUnsavedChanges(module)) {
				String notInFile = notInAnyFile(module);
				if (notInFile != null) {
					QuitDialog.Line line = new QuitDialog.Line(module, nameOf(module), notInFile);
					line.canSave = false;
					lines.add(line);
				}
				addEvidenceLine(lines, before, evidenceSaved, module);
				continue;
			}
			String notKept = notKept(module);
			QuitDialog.Line line = lineToKeep(before, module);
			if (line == null) {
				line = new QuitDialog.Line(module, nameOf(module), resource.getString("quitUnsaved"));
			}
			line.needsAnotherFile = notKept != null;
			if (notKept != null && !line.failed) { // the reason of a failed save matters more
				line.message = java.text.MessageFormat.format(resource.getString("quitNotKept"), notKept);
			}
			lines.add(line);
			addEvidenceLine(lines, before, evidenceSaved, module);
		}
		return lines;
	}

	/** Adds the line about the window's evidence, if no file has it (#5022). */
	private void addEvidenceLine(List<QuitDialog.Line> lines, List<QuitDialog.Line> before,
			Set<UnBBayesModule> evidenceSaved, UnBBayesModule module) {
		if (evidenceSaved.contains(module) || !module.hasUnsavedEvidence()) {
			return;
		}
		boolean canSave = module.canSaveEvidence();
		QuitDialog.Line line = null;
		for (QuitDialog.Line each : before) { // what the user chose, and that a save failed, stay
			if (each.module == module && each.evidence && each.canSave == canSave) {
				line = each;
			}
		}
		if (line == null) {
			line = new QuitDialog.Line(module, nameOf(module),
					resource.getString(canSave ? "quitEvidence" : "quitEvidenceNoSave"));
			line.evidence = true;
			line.canSave = canSave;
		}
		lines.add(line);
	}

	/** @return the module's last line with something to save, also if it has calculated since then; or null */
	private static QuitDialog.Line lineToKeep(List<QuitDialog.Line> before, UnBBayesModule module) {
		for (QuitDialog.Line each : before) {
			if (each.module == module && !each.evidence) {
				QuitDialog.Line line = each.calculating ? each.before : each;
				return line != null && line.canSave ? line : null;
			}
		}
		return null;
	}

	/** @return the networks that compile or update now; the classic window has refused to quit before it asks for them */
	private Set<UnBBayesModule> getCalculating() {
		Set<UnBBayesModule> calculating = new java.util.HashSet<UnBBayesModule>();
		for (JInternalFrame frame : desktop.getAllFrames()) {
			if (windowTabs != null && frame instanceof NetworkWindow
					&& (((NetworkWindow) frame).isCompiling() || LongPropagation.isRunningFor(frame))) {
				calculating.add((NetworkWindow) frame);
			}
		}
		return calculating;
	}

	/**
	 * Closes every window by its own close action, without the question of {@link #confirmClose}, which was asked for all. What
	 * can refuse to close, such as a plug-in's window, still does. Core's networks close last, because they don't refuse.
	 * @return whether UnBBayes can quit: no window refused
	 */
	private boolean closeAllToQuit() {
		List<JInternalFrame> frames = new ArrayList<JInternalFrame>(java.util.Arrays.asList(desktop.getAllFrames()));
		Collections.sort(frames, java.util.Comparator.comparing(frame -> frame.getClass() == NetworkWindow.class));
		closingToQuit = true;
		try {
			for (JInternalFrame frame : frames) {
				// a window that never closes by its own action can't refuse either
				if (!frame.isVisible() || !frame.isClosable()
						|| frame.getDefaultCloseOperation() == JInternalFrame.DO_NOTHING_ON_CLOSE) {
					continue;
				}
				try {
					frame.doDefaultCloseAction();
				} catch (RuntimeException | LinkageError e) { // a plug-in's mistake: it must not keep UnBBayes open for ever
					Debug.println(getClass(), frame.getTitle() + " failed to close; UnBBayes quits without it", e);
					continue;
				}
				if (frame.isVisible()) {
					Debug.println(getClass(), frame.getTitle() + " refused to close, so UnBBayes doesn't quit");
					bringToFront(frame);
					return false;
				}
			}
			return true;
		} finally {
			closingToQuit = false;
		}
	}

	/**
	 * Shows the name of the file a network was just saved to in the title of its window,
	 * as opening a file does (see {@link NetworkWindow#openFile(File)}). Without this, the
	 * title kept the old file name after Save as (#159).
	 * @param savedWindow : the window whose network was saved
	 * @param file : the file it was saved to
	 */
	protected void showSavedFileName(UnBBayesModule savedWindow, File file) {
		if (savedWindow instanceof NetworkWindow && file != null) {
			((NetworkWindow) savedWindow).setFile(file); // the name as on disk (#622)
		} else if (savedWindow != null && file != null && savedWindow.getClientProperty(EXAMPLE_TITLE) != null) {
			savedWindow.setTitle(file.getName()); // a plug-in's window: no longer "(example)" (#2905)
		}
		fileChanged();
	}

	private void showAboutPane() {
		AboutPane abourPane = new AboutPane();
		abourPane.pack();
		abourPane.setVisible(true);
	}

	/**
	 * Method responsible for creating the menu used in this class, JFrame.
	 */
	public void createMenu() {
		menu = new JMenuBar();

		// create menus and set their mnemonic
		JMenu fileMenu = new JMenu(resource.getString("fileMenu"));
		JMenu recentFilesMenu = new JMenu(resource.getString("recentFilesMenu"));
		JMenu lafMenu = new JMenu(resource.getString("lafMenu"));
		JMenu viewMenu = new JMenu(resource.getString("viewMenu"));
		JMenu tbMenu = new JMenu(resource.getString("tbMenu"));
		newMenu = new JMenu(resource.getString("newMenu"));
		toolsMenu = new JMenu(resource.getString("toolsMenu"));
		samplingMenu = new JMenu(resource.getString("samplingMenu"));
		JMenu windowMenu = new JMenu(resource.getString("windowMenu"));
		helpMenu = new JMenu(resource.getString("helpMenu"));

		fileMenu.setMnemonic(resource.getString("fileMenuMn").charAt(0));
		recentFilesMenu.setMnemonic(resource.getString("recentFilesMn").charAt(
				0));
		newMenu.setMnemonic(resource.getString("newMenuMn").charAt(0));
		lafMenu.setMnemonic(resource.getString("lafMenuMn").charAt(0));
		viewMenu.setMnemonic(resource.getString("viewMenuMn").charAt(0));
		tbMenu.setMnemonic(resource.getString("tbMenuMn").charAt(0));
		toolsMenu.setMnemonic(resource.getString("toolsMenuMn").charAt(0));
		windowMenu.setMnemonic(resource.getString("windowMenuMn").charAt(0));
		helpMenu.setMnemonic(resource.getString("helpMenuMn").charAt(0));

		// create menu items, set their mnemonic and their key accelerator
		JMenuItem newBN = new JMenuItem(resource.getString("newBN"),
				iconController.getNewBNIcon());
		// JMenuItem newMSBN = new JMenuItem(resource.getString("newMSBN"),
		// iconController.getNewIcon());
		// JMenuItem newMEBN = new JMenuItem(resource.getString("newMEBN"),
		// iconController.getNewIcon());

		// JMenuItem newOOBN = new JMenuItem(resource.getString("newOOBN"),
		// iconController.getNewIcon());

		newBN.setMnemonic(resource.getString("newBNMn").charAt(0));
		// newMSBN.setMnemonic(resource.getString("newMSBNMn").charAt(0));
		// newMEBN.setMnemonic(resource.getString("newMEBNMn").charAt(0));
		// newOOBN.setMnemonic(resource.getString("newOOBNMn").charAt(0));

		JMenuItem openItem = new JMenuItem(resource.getString("openItem"),
				iconController.getOpenIcon());
		JMenuItem galleryItem = new JMenuItem(resource.getString("galleryOpenItem"));
		JMenuItem openAsItem = new JMenuItem(OpenAs.text("openAsTitle"));
		OpenFileUsingModulesActionListener alOpenAs = new OpenFileUsingModulesActionListener(null);
		alOpenAs.asks = true;
		openAsItem.addActionListener(alOpenAs);
		openAsItem.setMnemonic(OpenAs.text("openAsItemMn").charAt(0));
		galleryItem.setMnemonic(resource.getString("galleryOpenItemMn").charAt(0));
		galleryItem.addActionListener(ev -> showGallery());
		JMenuItem exampleItem = new JMenuItem(resource.getString("exampleOpenItem"));
		exampleItem.setMnemonic(resource.getString("exampleOpenItemMn").charAt(0));
		exampleItem.addActionListener(ev -> showExamples());
		JMenuItem galleryAllItem = new JMenuItem(resource.getString("galleryAllItem"));
		galleryAllItem.setMnemonic(resource.getString("galleryAllItemMn").charAt(0));
		galleryAllItem.addActionListener(ev -> GalleryGetAllDialog.show(UnBBayesFrame.this));
		JMenuItem saveItem = new JMenuItem(resource.getString("saveItem"),
				iconController.getSaveIcon());
		JMenuItem saveAsItem = new JMenuItem(resource.getString("saveAsItem"),
				iconController.getSaveIcon());

		JMenuItem exitItem = new JMenuItem(resource.getString("exitItem"), 'X');
		JMenuItem tbFile = new JCheckBoxMenuItem(resource.getString("tbFile"),
				true);
		JMenuItem tbNewProject = new JCheckBoxMenuItem(
				resource.getString("tbNewProject"), true);
		JMenuItem tbView = new JCheckBoxMenuItem(resource.getString("tbView"),
				true);
		JMenuItem tbTools = new JCheckBoxMenuItem(
				resource.getString("tbTools"), true);
		JMenuItem tbWindow = new JCheckBoxMenuItem(
				resource.getString("tbWindow"), true);
		JMenuItem tbHelp = new JCheckBoxMenuItem(resource.getString("tbHelp"),
				true);

		// Check box item for plugin toolbar
		JMenuItem tbPlugin = new JCheckBoxMenuItem(
				resource.getString("tbPlugin"), true);

		JMenuItem metalItem = new JMenuItem(resource.getString("lightThemeItem"),
				iconController.getMetalIcon());
		JMenuItem motifItem = new JMenuItem(resource.getString("darkThemeItem"),
				iconController.getMotifIcon());
		JMenuItem homeItem = new JMenuItem(resource.getString("systemThemeItem"),
				iconController.getHomeIcon());
		JMenuItem cascadeItem = new JMenuItem(
				resource.getString("cascadeItem"),
				iconController.getCascadeIcon());
		JMenuItem tileItem = new JMenuItem(resource.getString("tileItem"),
				iconController.getTileIcon());
		JMenuItem tileHorizontallyItem = new JMenuItem(resource.getString("tileHorizontallyItem"),
				iconController.getTileHorizontallyIcon());
		JMenuItem helpItem = new JMenuItem(resource.getString("helpItem"),
				iconController.getHelpIcon());
		JMenuItem aboutItem = new JMenuItem(resource.getString("aboutItem"));

		openItem.setMnemonic(resource.getString("openItemMn").charAt(0));
		saveItem.setMnemonic(resource.getString("saveItemMn").charAt(0));
		saveAsItem.setMnemonic(resource.getString("saveAsItemMn").charAt(0));
		exitItem.setMnemonic(resource.getString("exitItemMn").charAt(0));
		metalItem.setMnemonic(resource.getString("metalItemMn").charAt(0));
		motifItem.setMnemonic(resource.getString("motifItemMn").charAt(0));
		homeItem.setMnemonic(resource.getString("windowsItemMn").charAt(0));
		cascadeItem.setMnemonic(resource.getString("cascadeItemMn").charAt(0));
		tileItem.setMnemonic(resource.getString("tileItemMn").charAt(0));
		tileHorizontallyItem.setMnemonic(resource.getString("tileHorizontallyItemMn").charAt(0));
		helpItem.setMnemonic(resource.getString("helpItemMn").charAt(0));
		aboutItem.setMnemonic(resource.getString("aboutItemMn").charAt(0));

		// Fixed keys with the platform's menu shortcut key (⌘ on macOS, Ctrl elsewhere).
		// They used to come from the translated mnemonics, so they changed with the
		// language (Portuguese "Abrir" made Open Ctrl+A, the usual Select All).
		newBN.setAccelerator(Shortcuts.menuKey(KeyEvent.VK_N));
		openItem.setAccelerator(Shortcuts.menuKey(KeyEvent.VK_O));
		saveItem.setAccelerator(Shortcuts.menuKey(KeyEvent.VK_S));
		saveAsItem.setAccelerator(Shortcuts.menuKey(KeyEvent.VK_S, InputEvent.SHIFT_DOWN_MASK));
		helpItem.setAccelerator(Shortcuts.helpKey());

		// Learning menu itens
		// JMenuItem learningItem = new
		// JMenuItem(resource.getString("learningItem"),
		// iconController.getLearningIcon());
		// JMenuItem tanItem = new JMenuItem(resource.getString("tanItem"));
		// JMenuItem banItem = new JMenuItem(resource.getString("banItem"));
		// JMenuItem logicItem = new JMenuItem(resource.getString("logicItem"));
		// JMenuItem lwItem = new
		// JMenuItem(resource.getString("likelihoodWeightingItem"));
		// JMenuItem gibbsItem = new JMenuItem(resource.getString("gibbsItem"));
		// JMenuItem iLearningItem = new
		// JMenuItem(resource.getString("ILearningItem"));
		// JMenuItem metaphorItem = new
		// JMenuItem(resource.getString("MetaphorItem"));
		// JMenuItem medicalMetaphorItem = new
		// JMenuItem(resource.getString("MedicalMetaphorItem"));
		// JMenuItem unbMinerItem = new
		// JMenuItem(resource.getString("UnBMinerItem"));

		// learningItem.setMnemonic(resource.getString("learningItemMn").charAt(0));
		// tanItem.setMnemonic(resource.getString("tanItemMn").charAt(0));
		// banItem.setMnemonic(resource.getString("banItemMn").charAt(0));
		// iLearningItem.setMnemonic(resource.getString("ILearningItemMn").charAt(0));

		// logicItem.setMnemonic(resource.getString("logicItemMn").charAt(0));
		// lwItem.setMnemonic(resource.getString("likelihoodWeightingItemMn").charAt(0));
		// gibbsItem.setMnemonic(resource.getString("gibbsItemMn").charAt(0));

		// learningItem.setAccelerator(KeyStroke.getKeyStroke(resource.getString(
		// "learningItemMn").charAt(0), Event.CTRL_MASK, false));

		// add ActionListener to all menu items
		newBN.addActionListener(alNewBN);
		// newMSBN.addActionListener(alNewMSBN);
		// newMEBN.addActionListener(alNewMEBN);
		// newOOBN.addActionListener(alNewOOBN);
		openItem.addActionListener(alOpen);
		saveMenuItem = saveItem;
		saveAsMenuItem = saveAsItem;
		saveItem.addActionListener(alSave);
		saveAsItem.addActionListener(alSaveAs);
		exitItem.addActionListener(alExit);
		tbFile.addActionListener(alTbFile);
		tbView.addActionListener(alTbView);
		tbTools.addActionListener(alTbTools);
		tbWindow.addActionListener(alTbWindow);
		tbHelp.addActionListener(alTbHelp);
		tbNewProject.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				setCursor(new Cursor(Cursor.WAIT_CURSOR));
				if (((JCheckBoxMenuItem) e.getSource()).getState()) {
					topPanel.add(getJtbNew());
				} else {
					topPanel.remove(getJtbNew());
				}
				// lay out its subcomponents again after an container has been
				// added, removed or modified
				validate();
				setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			}
		});

		// action litener for enable/disable option for plugin toolbar
		tbPlugin.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				setCursor(new Cursor(Cursor.WAIT_CURSOR));
				if (((JCheckBoxMenuItem) e.getSource()).getState()) {
					topPanel.add(getPluginToolBar());
				} else {
					topPanel.remove(getPluginToolBar());
				}
				// lay out its subcomponents again after an container has been
				// added, removed or modified
				validate();
				setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			}
		});

		metalItem.addActionListener(alMetal);
		motifItem.addActionListener(alMotif);
		homeItem.addActionListener(alHomeSystem);
		// learningItem.addActionListener(alLearn);
		// iLearningItem.addActionListener(alIL);
		// metaphorItem.addActionListener(alMetaphor);
		// medicalMetaphorItem.addActionListener(alMedicalMetaphor);
		// unbMinerItem.addActionListener(alUnBMiner);
		cascadeItem.addActionListener(alCascade);
		tileItem.addActionListener(alTile);
		tileHorizontallyItem.addActionListener(alTileHorizontally);

		// logicItem.addActionListener(alLogic);
		// lwItem.addActionListener(alLW);
		// gibbsItem.addActionListener(alGibbs);

		helpItem.addActionListener(alHelp);
		aboutItem.addActionListener(alAbout);

		// add menu items to their respective menu

		// tanItem.addActionListener(alTAN);
		// banItem.addActionListener(alBAN);

		newMenu.add(newBN);
		// newMenu.add(newMSBN);
		// newMenu.add(newMEBN);
		// newMenu.add(newOOBN);
		addRecentFiles(recentFilesMenu);
		if (windowTabs != null) {
			fillFileMenu(fileMenu, recentFilesMenu, newBN, openItem, exampleItem, galleryItem, galleryAllItem, saveItem,
					saveAsItem, exitItem);
			ThemeItems.addTo(lafMenu, resource, alMetal, alMotif, alHomeSystem);
			helpItem.setIcon(null); // the design's menus are words only
		} else {
			fileMenu.add(newMenu);
			fileMenu.add(openItem);
			fileMenu.add(exampleItem);
			fileMenu.add(galleryItem);
			fileMenu.add(galleryAllItem);
			fileMenu.add(saveItem);
			fileMenu.add(saveAsItem);
			fileMenu.addSeparator();

			fileMenu.add(recentFilesMenu);

			fileMenu.addSeparator();
			fileMenu.add(exitItem);

			lafMenu.add(metalItem);
			lafMenu.add(motifItem);
			lafMenu.add(homeItem);
		}
		fileMenu.insert(openAsItem, java.util.Arrays.asList(fileMenu.getMenuComponents()).indexOf(openItem) + 1);

		tbMenu.add(tbNewProject);
		tbMenu.add(tbFile);
		tbMenu.add(tbView);
		tbMenu.add(tbTools);
		tbMenu.add(tbWindow);
		tbMenu.add(tbHelp);

		// Adding the enable/disable option for plugin toolbar
		tbMenu.add(tbPlugin);

		if (windowTabs == null) { // the new window has one bar, which always shows (#2983)
			viewMenu.add(tbMenu);
			viewMenu.addSeparator();
		}
		// dot grid of the network canvases, remembered between sessions (issue #32)
		viewMenu.add(new ShowGridMenuItem(resource));
		if (windowTabs != null) {
			viewMenu.add(NamesMenu.create(resource));
			JCheckBoxMenuItem keys = new JCheckBoxMenuItem(resource.getString("keysItem"), KeysLine.isWanted());
			keys.setName("viewKeys");
			keys.setMnemonic(resource.getString("keysItemMn").charAt(0));
			keys.addActionListener(e -> KeysLine.setWanted(keys.isSelected()));
			viewMenu.add(keys);
		}
		// order of the nodes in the compiled view's evidence tree, remembered too (issue #57)
		viewMenu.add(EvidenceTreeOrderControls.createMenu(resource));
		viewMenu.addSeparator();
		// zoom of the selected network canvas: ⌘+ ⌘− ⌘0 ⇧⌘1 (issue #59)
		EditMenu.WindowSupplier selectedWindow = new EditMenu.WindowSupplier() {
			public JInternalFrame getSelectedWindow() {
				return UnBBayesFrame.this.getSelectedWindow();
			}
		};
		ZoomMenuItems.addTo(viewMenu, resource, selectedWindow);
		ZoomMenuItems.installAlternativeKeys(getRootPane(), selectedWindow);
		viewMenu.addSeparator();
		viewMenu.add(lafMenu);

		// toolsMenu.add(learningItem);
		// toolsMenu.add(tanItem);
		// toolsMenu.add(banItem);
		// toolsMenu.add(iLearningItem);
		// toolsMenu.add(metaphorItem);
		// toolsMenu.add(medicalMetaphorItem);
		// toolsMenu.add(unbMinerItem);

		// samplingMenu.add(logicItem);
		// samplingMenu.add(lwItem);
		// samplingMenu.add(gibbsItem);

		if (windowTabs != null) {
			addArrangements(windowMenu);
		} else {
			windowMenu.add(cascadeItem);
			windowMenu.add(tileItem);
			windowMenu.add(tileHorizontallyItem);
		}
		helpMenu.add(helpItem);
		// the UnBBayes Assistant (issue #489): development builds only, until it is ready for a release
		if (unbbayes.gui.assistant.AssistantWindow.isOffered()) {
			helpMenu.add(unbbayes.gui.assistant.AssistantWindow.menuItem(this));
		}
		helpMenu.add(aboutItem);

		menu.add(fileMenu);
		// Edit: undo/redo, cut/copy/paste, delete, select all (issue #5)
		editMenu = new EditMenu(resource, new EditMenu.WindowSupplier() {
			public JInternalFrame getSelectedWindow() {
				return UnBBayesFrame.this.getSelectedWindow();
			}
		});
		menu.add(editMenu);
		menu.add(viewMenu);
		menu.add(toolsMenu);
		menu.add(samplingMenu);
		menu.add(windowMenu);
		menu.add(helpMenu);

		this.setJMenuBar(menu);

	}

	/**
	 * This method is called inside the constructor in order to initialize the
	 * map, which is to be stored at {@link #getModuleCategoryToComponentsMap()}
	 * . It uses the default menus ("new", "sampling", "tool" and "plugins")
	 * 
	 * @see #getModuleCategoryToComponentsMap()
	 * @see #setModuleCategoryToComponentsMap(Map).
	 * @return the builded map. The caller must use this map to set
	 *         {@link #setModuleCategoryToComponentsMap(Map)}
	 */
	protected Map<String, List<JComponent>> buildModuleCategoryToComponentsMap() {
		Map<String, List<JComponent>> newMap = new HashMap<String, List<JComponent>>();

		// filling components for "new" (e.g. "new bn", "new msbn")
		List<JComponent> componentList = new ArrayList<JComponent>();
		componentList.add(this.getNewMenu());
		componentList.add(this.getJtbNew());
		newMap.put(PluginCore.PARAMETER_CATEGORY_VALUE_BN, componentList);

		// filling components for "new" (e.g. "new bn", "new msbn")
		componentList = new ArrayList<JComponent>();
		componentList.add(this.getSamplingMenu());
		newMap.put(PluginCore.PARAMETER_CATEGORY_VALUE_SAMPLING, componentList);

		// filling components for "tools"
		componentList = new ArrayList<JComponent>();
		componentList.add(this.getToolsMenu());
		componentList.add(this.getToolsSplitButton());
		newMap.put(PluginCore.PARAMETER_CATEGORY_VALUE_TOOL, componentList);

		return newMap;
	}

	/**
	 * This method is used whithin {@link #loadPlugins()} in order to
	 * instantiate the "Plugin" tool bars. It does not actually fill the tool
	 * bar, since the plugins must be loaded after the creation of the toolbar.
	 * It is only a initializer. The contents are created at
	 * {@link #fillCorePluginMenuAndButtons(PluginManager, ExtensionPoint)}
	 */
	protected void createPluginToolBars() {
		if (pluginToolBar != null) {
			topPanel.remove(pluginToolBar);
		}
		pluginToolBar = new JToolBar();
		pluginToolBar.setSize(pluginToolBar.getWidth(), jtbFile.getHeight());
		pluginToolBar.setToolTipText(resource.getString("pluginMenu"));

		// instantiate new Split button
		this.setPluginSplitButton(new SplitToggleButton());
		pluginToolBar.add(this.getPluginSplitButton());
		this.getPluginSplitButton().setToolTipText(
				resource.getString("pluginMenu"));

		topPanel.add(mainToolBar != null ? MainToolBar.inPlace(pluginToolBar) : pluginToolBar);
	}

	/**
	 * This method is used whithin {@link #loadPlugins()} in order to create the
	 * "Plugin" menu. It does not actually fill the menu with plugins, since the
	 * plugins must be loaded after the creation of the menu. It is only a
	 * initializer. The contents are created at
	 * {@link #fillCorePluginMenuAndButtons(PluginManager, ExtensionPoint)}
	 */
	protected void createPluginMenu() {
		if (pluginMenu != null) {
			menu.remove(pluginMenu);
		}
		// create menu
		pluginMenu = new JMenu(resource.getString("pluginMenu"));
		pluginMenu.setMnemonic(resource.getString("pluginMenu").charAt(0));

		reloadPluginsMenuItem = new JMenuItem(
				resource.getString("reloadPlugin"));
		reloadPluginsMenuItem.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				reloadPlugins();
			}
		});
		reloadPluginsMenuItem.setToolTipText(resource
				.getString("reloadPluginToolTip"));

		if (WindowStyle.current() == WindowStyle.NEW) {
			managePluginsMenuItem = new JMenuItem(resource.getString("managePlugins"));
			managePluginsMenuItem.setName("managePlugins");
			managePluginsMenuItem.addActionListener(e -> pluginManager.accept(false));
			pluginMenu.add(managePluginsMenuItem);
		}
		pluginMenu.add(reloadPluginsMenuItem);

		pluginMenuSeparator = new JPopupMenu.Separator();
		pluginMenu.add(pluginMenuSeparator);

		// The Plug-ins menu goes just before Help, which stays the last menu (#242).
		addMenuBeforeHelp(menu, pluginMenu, helpMenu);

		// filling components for "plugins" (default)
		List<JComponent> componentList = new ArrayList<JComponent>();
		componentList.add(pluginMenu);
		this.getModuleCategoryToComponentsMap().put(
				PluginCore.PARAMETER_CATEGORY_VALUE_PLUGIN, componentList);
	}

	/**
	 * This method is called when we press the "reload plugin" menu. By
	 * overwriting this method, you can customize the plugin's reload action.
	 * This method basically resets the components obtained from
	 * {@link #getMapOfComponentsToBeRemovedAtPluginReload()}, resets the menu
	 * bar, refills the {@link #getModuleCategoryToComponentsMap()}, reloads
	 * plugins, updates the menu's visibility (if no plugin is present, some
	 * menus and toolbars are hidden), and finally notifies reload action to
	 * {@link UnBBayesPluginContextHolder#notifyReload(Object)} using this
	 * UnBBayesFrame as parameter.
	 */
	protected void reloadPlugins() {
		// reset components
		this.createMenu(); // reset menu
		this.removePluginButtonsFromOtherComponents(this
				.getMapOfComponentsToBeRemovedAtPluginReload()); // remove
																	// buttons
																	// from
																	// other
																	// JTBs
		this.setModuleCategoryToComponentsMap(this
				.buildModuleCategoryToComponentsMap()); // fills up the
														// moduleCategoryToJMenuMap
		this.loadPlugins(); // reload plugins
		this.updatePluginMenuVisibility(); // show menus if it is not empty
											// again
		this.nameToolbarButtons();

		// reloads every plugin managed by UnBBayesPluginContextHolder by
		// notifying it
		this.getUnbbayesPluginContextHolder().notifyReload(this);
		this.repaint();
	}

	/**
	 * Obtains the classes of modules' builders (UnBBayesModuleBuilder) which
	 * are part of core implementation of unbbayes. Core implementation modules
	 * are instances of UnBBayesModule that was not loaded by plugin mechanism.
	 * 
	 * @return a map of basic modules' classes' builders (or the classes
	 *         itself): e.g. PN. The keys are the main ID of the plugin/module
	 */
	public Map<String, Class<?>> getCoreUnBBayesModulesClasses() {
		Map<String, Class<?>> ret = new HashMap<String, Class<?>>();

		// adding PN module
		try {
			ret.put(resource.getString("PNModuleName"),
					NetworkWindowBuilder.class);
		} catch (Exception e) {
			throw new RuntimeException(
					resource.getString("moduleLoadingError")
							+ resource.getString("PNModuleName"));
		}

		return ret;
	}

	/**
	 * Creates the plugin manager, loads UnBBayes' core plugins using JPF, fills
	 * the menu items and tool bar's buttons and their listeners.
	 */
	public void loadPlugins() {

		// initialize loaded plugins
		this.setPluginList(this.getCoreUnBBayesModulesClasses());

		// initialize plugins' menu and tool bars
		this.createPluginMenu();
		this.createPluginToolBars();

		// create plugin manager and load (publish) plugins
		try {
			this.getUnbbayesPluginContextHolder().publishPlugins();
		} catch (IOException e) {
			// could not load plugins, but we shall continue
			Debug.println(getClass(), "Could not load plugins", e);
			this.getPluginToolBar().setVisible(false);
			// this.getPluginMenu().setVisible(false);
			return;
		}

		// loads the "core" plugin, which is a stub that we use to declare
		// extension points for core
		PluginDescriptor core = this
				.getUnbbayesPluginContextHolder()
				.getPluginManager()
				.getRegistry()
				.getPluginDescriptor(
						this.getUnbbayesPluginContextHolder().getPluginCoreID());

		// load the extension point for new modules (functionalities).
		ExtensionPoint point = this
				.getUnbbayesPluginContextHolder()
				.getPluginManager()
				.getRegistry()
				.getExtensionPoint(core.getId(),
						this.getPluginModuleExtensionPoint());

		// create menu/buttons that activates a plugin and stores plugin classes
		// to a list
		this.getPluginMap().putAll(
				this.fillCorePluginMenuAndButtons(this
						.getUnbbayesPluginContextHolder().getPluginManager(),
						point));

		// start the plug-ins, so that the notice below also names one that is installed but does not start (#2866)
		try {
			this.getUnbbayesPluginContextHolder().activateConnectedPlugins();
		} catch (IOException e) {
			Debug.println(getClass(), "Could not check the plugins", e);
		}

		// #2377: plug-ins that cannot be used, in one window, once per session (also after a reload)
		showPluginProblems();
	}

	/**
	 * Fills up the menu and tool tip buttons using {@link #getPluginManager()}.
	 * 
	 * @param pluginManager
	 *            : manager to use
	 * @param point
	 *            : extension point to be read in order to fill menu and
	 *            buttons.
	 * @return a map of connected and activated extensions. The keys are the
	 *         module's IDs.
	 */
	protected Map<String, Class<?>> fillCorePluginMenuAndButtons(
			PluginManager pluginManager, ExtensionPoint point) {

		Map<String, Class<?>> ret = new HashMap<String, Class<?>>();

		for (Extension ext : point.getConnectedExtensions()) {
			try {
				PluginDescriptor descr = ext.getDeclaringPluginDescriptor();

				pluginManager.activatePlugin(descr.getId());

				// extracting parameters
				Parameter nameParam = ext
						.getParameter(PluginCore.PARAMETER_NAME);
				Parameter classParam = ext
						.getParameter(PluginCore.PARAMETER_CLASS);
				Parameter descriptionParam = ext
						.getParameter(PluginCore.PARAMETER_DESCRIPTION);
				Parameter iconParam = ext
						.getParameter(PluginCore.PARAMETER_ICON);
				Parameter builderParam = ext
						.getParameter(PluginCore.PARAMETER_BUILDER);
				Parameter categoryParam = ext
						.getParameter(PluginCore.PARAMETER_CATEGORY);

				// extracting plugin class or builder clas
				ClassLoader classLoader = pluginManager
						.getPluginClassLoader(descr);
				Class<?> pluginOrBuilderCls = null; // class for the plugin or its
													// builder
													// (UnBBayesModuleBuilder)
				if (builderParam != null) {
					pluginOrBuilderCls = classLoader.loadClass(builderParam
							.valueAsString());
				} else {
					pluginOrBuilderCls = classLoader.loadClass(classParam
							.valueAsString());
				}

				// filling tool bar's button
				ImageIcon icon = null;
				if (iconParam != null) {
					URL iconUrl = pluginManager.getPluginClassLoader(
							ext.getDeclaringPluginDescriptor()).getResource(
							iconParam.valueAsString());
					// an .svg icon is drawn at toolbar size like the core's own (issue #334)
					icon = SvgIcons.fromUrl(iconUrl);
				}

				// use default icon if the icon is not found or invalid
				if (icon == null) {
					icon = IconController.getInstance().getNewIcon();
				}

				// the tool tip and the menu name in UnBBayes' language, from the plug-in's optional
				// <plugin id>.PluginResources bundle; plugin.xml's text otherwise (#552)
				Locale language = unbbayes.util.ResourceController.newInstance().getDefaultLocale();
				String description = PluginTexts.text(classLoader, descr.getId(), ext.getId(),
						PluginTexts.DESCRIPTION, descriptionParam.valueAsString(), language);

				// instantiate the button
				JButton button = new JButton(icon);
				button.setToolTipText(description);

				// extracting the module's name
				String moduleName = "";
				if (nameParam != null) {
					moduleName = nameParam.valueAsString();
				} else {
					moduleName = getUnBBayesModuleNameByPluginClass(pluginOrBuilderCls);
					if (moduleName == null) {
						// no name was extracted... Use default...
						moduleName = "UnBBayesModule";
					}
				}

				moduleName = PluginTexts.text(classLoader, descr.getId(), ext.getId(), PluginTexts.NAME,
						moduleName, language);

				// filling menu item
				JMenuItem menuItem = new JMenuItem(moduleName, icon);
				menuItem.setToolTipText(description);

				// creating action listener
				ActionListener listener = new ActionListenerSupportingConstructorParam(
						pluginOrBuilderCls) {
					public void actionPerformed(ActionEvent e) {
						setCursor(new Cursor(Cursor.WAIT_CURSOR));
						UnBBayesModule module = null;
						try {
							module = getUnBBayesModuleByPluginClass((Class<?>) this
									.getParam());
							addWindow(module);
						} catch (Throwable t) {
							setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
							throw new RuntimeException(t);
						}
						setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
					}
				};

				// adding action listener
				button.addActionListener(listener);
				menuItem.addActionListener(listener);

				// adding menu item into menu, depending on the category of the
				// module
				List<JComponent> mappedElements = this
						.getModuleCategoryToComponentsMap().get(
								categoryParam.valueAsString());
				if (mappedElements == null || mappedElements.isEmpty()) {
					// if the mapping was empty because
					// categoryParam.valueAsString() was not found, then use
					// default
					if (categoryParam.valueAsString() == null
							|| (categoryParam.valueAsString().length() == 0)) {
						mappedElements = new ArrayList<JComponent>();
						mappedElements.add(this.getPluginMenu()); // use default
																	// plugin
																	// menu
					} else {
						// the module category was not mapped before. Create and
						// Map it.
						mappedElements = new ArrayList<JComponent>();
						JMenu newMenu = new JMenu(categoryParam.valueAsString()); // create
																					// new
																					// menu
																					// using
																					// name
						mappedElements.add(newMenu);
						// A plug-in category gets its own menu, placed before Help so that Help
						// stays the last menu (#242).
						addMenuBeforeHelp(this.getMenu(), newMenu, helpMenu);
					}
				}

				// flag that tells us if we should add a menu item into the
				// default plugin menu.
				boolean addToPluginMenuFlag = true;

				// flag that tell us if we should add a button into default
				// plugin split button
				boolean addToSplitButton = true;

				// add menuItem into mapped JComponent
				for (JComponent comp : mappedElements) {
					if (comp instanceof JMenu) {
						((JMenu) comp).add(menuItem);
						addToPluginMenuFlag = false;
						// OBS. a menu item can be added into only one menu
					} else if (comp instanceof SplitToggleButton) {
						SplitToggleButton spButton = ((SplitToggleButton) comp);
						// creating a menu item for a split button
						JMenuItem splitButtonMenuItem = new JMenuItem(
								moduleName, icon);
						splitButtonMenuItem.setToolTipText(descriptionParam
								.valueAsString());
						splitButtonMenuItem
								.addActionListener(new SplitButtonMenuActionListener(
										spButton, button));

						// adding the plugin button into split button instead of
						// the tool bar itself
						spButton.add(button, splitButtonMenuItem);// the last
																	// loaded
																	// plugin
																	// will be
																	// at top
						spButton.repaint();
						addToSplitButton = false;

						// by storing the component and the container, we can
						// remove them at "reload" operation
						this.getMapOfComponentsToBeRemovedAtPluginReload().put(
								splitButtonMenuItem, spButton);
					} else {
						// if we are not adding to a JMenu, add a button instead
						// of menu item
						comp.add(button);
						addToSplitButton = false;

						// by storing the components and its container, we can
						// remove them at "reload" operation
						this.getMapOfComponentsToBeRemovedAtPluginReload().put(
								button, comp);
					}
				}

				// also, fill plugin menu if flag is on
				if (addToPluginMenuFlag) {
					this.getPluginMenu().add(menuItem);
				}
				// fill split button if flag is on
				if (addToSplitButton) {
					// creating a menu item for split button, only if the flag
					// is on
					JMenuItem splitButtonMenuItem = new JMenuItem(moduleName,
							icon);
					splitButtonMenuItem.setToolTipText(descriptionParam
							.valueAsString());
					splitButtonMenuItem
							.addActionListener(new SplitButtonMenuActionListener(
									this.getPluginSplitButton(), button));

					// adding the plugin button into split button instead of the
					// tool bar itself
					this.getPluginSplitButton()
							.add(button, splitButtonMenuItem); // the last
																// loaded plugin
																// will be at
																// top
					this.getPluginSplitButton().repaint();
				}

				// filling the return
				ret.put(moduleName, pluginOrBuilderCls);
			} catch (Throwable e) {
				Debug.println(getClass(), "Could not fill plugin menu and buttons for " + ext, e);
				continue;
			}
		}

		return ret;
	}

	/**
	 * Extracts the module's name from its class (the class can be a builder or
	 * the module itself). Usually, we use
	 * {@link UnBBayesModule#getModuleName()} or
	 * {@link UnBBayesModuleBuilder#getName()} to do so.
	 * 
	 * @param pluginOrBuilderCls
	 *            a class of {@link UnBBayesModule} or
	 *            {@link UnBBayesModuleBuilder}
	 * @return name or null if not found
	 */
	protected String getUnBBayesModuleNameByPluginClass(Class<?> pluginOrBuilderCls) {
		try {
			if (UnBBayesModuleBuilder.class
					.isAssignableFrom(pluginOrBuilderCls)) {
				UnBBayesModuleBuilder builder = (UnBBayesModuleBuilder) pluginOrBuilderCls
						.newInstance();
				return builder.getName();
			} else {
				return ((UnBBayesModule) pluginOrBuilderCls.newInstance())
						.getName();
			}
		} catch (Throwable e) {
			Debug.println(getClass(), "Could not retrieve UnbBayes module for plugin: " + pluginOrBuilderCls, e);
		}
		return null;
	}

	/**
	 * Use the parameter "clazz" in order to instantiate a new UnBBayesModule
	 * (in this case, "clazz" must provide a default constructor) or as a
	 * UnBBayesModuleBuilder (which by
	 * {@link UnBBayesModuleBuilder#buildUnBBayesModule()} we get the proper
	 * UnBBayesModule).
	 * 
	 * @param clazz
	 *            : class extending {@link UnBBayesModule} or implementing
	 *            {@link UnBBayesModuleBuilder}
	 * @throws IllegalAccessException
	 * @throws InstantiationException
	 * @see #addWindow(JInternalFrame)
	 */
	public UnBBayesModule getUnBBayesModuleByPluginClass(Class<?> clazz)
			throws InstantiationException, IllegalAccessException {
		UnBBayesModule ret = null;
		if (clazz == null) {
			return ret;
		}
		if (UnBBayesModuleBuilder.class.isAssignableFrom(clazz)) {
			UnBBayesModuleBuilder builder = (UnBBayesModuleBuilder) clazz
					.newInstance();
			ret = builder.buildUnBBayesModule();
		} else {
			ret = (UnBBayesModule) clazz.newInstance();
		}

		return ret;
	}

	/**
	 * Call the method for creating the needed buttons and then create the tool
	 * bars and add the buttons to them and finally to the topPanel. TODO fix
	 * the help toolbar
	 */
	public void createToolBars() {

		createButtons();

		// create tool bars
		jtbNew = new JToolBar();
		jtbFile = new JToolBar();
		jtbView = new JToolBar();
		jtbTools = new JToolBar();
		jtbWindow = new JToolBar();
		jtbHelp = new JToolBar();

		// instantiate tool's Split button
		this.setToolsSplitButton(new SplitToggleButton());
		jtbTools.add(this.getToolsSplitButton());
		this.getToolsSplitButton().setToolTipText(
				resource.getString("toolsMenu"));

		if (windowTabs != null) {
			createMainToolBar();
			return;
		}

		followSaveWithWindows();

		// add their buttons
		jtbNew.add(newNet);
		// jtbNew.add(newMsbn);
		// jtbNew.add(newMebn);
		// jtbNew.add(newOobn);
		jtbFile.add(openNet);
		jtbFile.add(saveNet);
		// jtbTools.add(learn);
		jtbView.add(metal);
		jtbView.add(motif);
		jtbView.add(homeSystem);
		jtbWindow.add(cascade);
		jtbWindow.add(tile);
		jtbWindow.add(tileHorizontally);
		jtbHelp.add(help);
		// the assistant, beside help, so it is easy to find (issue #711); like its menu item, only
		// where the assistant is offered (development builds, or -Dunbbayes.assistant=true; #682)
		if (unbbayes.gui.assistant.AssistantWindow.isOffered()) {
			jtbHelp.add(unbbayes.gui.assistant.AssistantWindow.toolbarButton(this));
		}

		// add the tool bars to the topPanel
		topPanel.add(jtbNew);
		topPanel.add(jtbFile);
		topPanel.add(jtbView);
		topPanel.add(jtbTools);
		topPanel.add(jtbWindow);
		topPanel.add(jtbHelp);

	}

	/**
	 * The one tool bar of Core 5.0 (#2983). Plug-ins still add their buttons to {@link #getJtbNew()}, {@link #getJtbTools()}
	 * and {@link #getPluginToolBar()}, which stand at its right end.
	 */
	private void createMainToolBar() {
		mainToolBar = new MainToolBar(resource, () -> editMenu, this::canSaveWindowInFront, topPanel);
		mainToolBar.setWordsFrom(EditorColumns.LIST_FOLDS); // with the list, the words go (#2994)
		mainToolBar.onNew(alNewBN);
		mainToolBar.onOpen(alOpen);
		mainToolBar.onSave(alSave);
		mainToolBar.setSaveOff(this::saveOffReason);
		mainToolBar.addThemes(alMetal, alMotif, alHomeSystem);
		mainToolBar.addGuide(alHelp);
		if (unbbayes.gui.assistant.AssistantWindow.isOffered()) {
			mainToolBar.addAtTheEnd(unbbayes.gui.assistant.AssistantWindow.toolbarButton(this));
		}
		topPanel.add(MainToolBar.inPlace(jtbNew));
		topPanel.add(MainToolBar.inPlace(jtbTools));
	}

	/**
	 * This method will use map in order to remove all keys from its mapped
	 * object. In other words, if a button was once added into a jcomponent
	 * within map, the button will be removed from the component and the map.
	 * 
	 * @param map
	 */
	protected void removePluginButtonsFromOtherComponents(
			Map<JComponent, JComponent> map) {

		// stores removed keys
		List<JComponent> removedKeys = new ArrayList<JComponent>();

		// remove all module buttons once added to components
		for (JComponent key : map.keySet()) {
			JComponent comp = map.get(key);
			comp.remove(key);
			removedKeys.add(key);
		}

		// remove keys from the map
		for (JComponent key : removedKeys) {
			map.remove(key);
		}
	}

	/**
	 * Create the needed buttons and add their respectinve tool tip.
	 */
	public void createButtons() {

		// create the buttons
		newNet = new JButton(iconController.getNewBNIcon());
		// newMsbn = new JButton(iconController.getNewMSBNIcon());
		// newMebn = new JButton(iconController.getNewMEBNIcon());
		// newOobn = new JButton(iconController.getNewOOBNIcon());
		openNet = new JButton(iconController.getOpenIcon());
		saveNet = new JButton(iconController.getSaveIcon());
		// learn = new JButton(iconController.getLearningIcon());
		metal = new JButton(iconController.getMetalIcon());
		motif = new JButton(iconController.getMotifIcon());
		homeSystem = new JButton(iconController.getHomeIcon());
		tile = new JButton(iconController.getTileIcon());
		cascade = new JButton(iconController.getCascadeIcon());
		help = new JButton(iconController.getHelpIcon());
		
		tileHorizontally = new JButton(iconController.getTileHorizontallyIcon());

		// add their tool tip
		help.setToolTipText(resource.getString("helpToolTip"));
		newNet.setToolTipText(resource.getString("newToolTip"));
		// newMsbn.setToolTipText(resource.getString("newMsbnToolTip"));
		// newMebn.setToolTipText(resource.getString("newMebnToolTip"));
		openNet.setToolTipText(resource.getString("openToolTip"));
		saveNet.setToolTipText(resource.getString("saveToolTip"));
		// learn.setToolTipText(resource.getString("learningToolTip"));
		metal.setToolTipText(resource.getString("lightThemeToolTip"));
		motif.setToolTipText(resource.getString("darkThemeToolTip"));
		homeSystem.setToolTipText(resource.getString("homeSystemToolTip"));
		tile.setToolTipText(resource.getString("tileToolTip"));
		cascade.setToolTipText(resource.getString("cascadeToolTip"));
		
		tileHorizontally.setToolTipText(resource.getString("tileHorizontallyToolTip"));
	}

	/**
	 * Method responsible for assigning ActionListeners to all buttons
	 * available.
	 */
	public void assignActionListeners() {

		newNet.addActionListener(alNewBN);
		// newMsbn.addActionListener(alNewMSBN);
		// newMebn.addActionListener(alNewMEBN);
		// newOobn.addActionListener(alNewOOBN);
		openNet.addActionListener(alOpen);
		saveNet.addActionListener(alSave);
		metal.addActionListener(alMetal);
		motif.addActionListener(alMotif);
		homeSystem.addActionListener(alHomeSystem);
		// learn.addActionListener(alLearn);
		tile.addActionListener(alTile);
		tileHorizontally.addActionListener(alTileHorizontally);
		cascade.addActionListener(alCascade);
		help.addActionListener(alHelp);

	}

	/**
	 * Refuses to close UnBBayes while a network window compiles (issue #125): the
	 * compilation cannot be stopped half way. Tells the user why, once the caller is done.
	 * @return true if a network window compiles, so the caller must not close UnBBayes
	 */
	private boolean refuseToCloseWhileCompiling() {
		for (JInternalFrame frame : desktop.getAllFrames()) {
			if (frame instanceof NetworkWindow && ((NetworkWindow) frame).isCompiling()) {
				Debug.println(getClass(), "Refused to close UnBBayes while " + frame.getTitle() + " compiles");
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						NetworkWindow.showCloseWhileCompilingMessage(UnBBayesFrame.this,
								resource.getString("closeMainWhileCompilingMessage"));
					}
				});
				return true;
			}
		}
		return false;
	}

	public static UnBBayesFrame getIUnBBayes() {
		return UnBBayesFrame.singleton;
	}

	public class ListenerCloserFrame implements WindowListener {
		/**
		 * Invoked the first time a window is made visible.
		 */
		public void windowOpened(WindowEvent e) {

		}

		/**
		 * Invoked when the user attempts to close the window from the window's
		 * system menu.
		 */
		public void windowClosing(WindowEvent e) {
			if (!confirmQuit()) {
				// keep the window: the close operation runs after this listener, so do
				// nothing this time and restore it afterwards
				final int closeOperation = getDefaultCloseOperation();
				setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						setDefaultCloseOperation(closeOperation);
					}
				});
				return;
			}
			try {
				controller.saveConfigurations();
			} catch (IOException e1) {
				// invisible for the user.
				Debug.println(getClass(), "Could not save configuration.", e1);
			}
		}

		/**
		 * Invoked when a window has been closed as the result of calling
		 * dispose on the window.
		 */
		public void windowClosed(WindowEvent e) {

		}

		/**
		 * Invoked when a window is changed from a normal to a minimized state.
		 * For many platforms, a minimized window is displayed as the icon
		 * specified in the window's iconImage property.
		 * 
		 * @see java.awt.Frame#setIconImage
		 */
		public void windowIconified(WindowEvent e) {

		}

		/**
		 * Invoked when a window is changed from a minimized to a normal state.
		 */
		public void windowDeiconified(WindowEvent e) {

		}

		/**
		 * Invoked when the Window is set to be the active Window. Only a Frame
		 * or a Dialog can be the active Window. The native windowing system may
		 * denote the active Window or its children with special decorations,
		 * such as a highlighted title bar. The active Window is always either
		 * the focused Window, or the first Frame or Dialog that is an owner of
		 * the focused Window.
		 */
		public void windowActivated(WindowEvent e) {

		}

		/**
		 * Invoked when a Window is no longer the active Window. Only a Frame or
		 * a Dialog can be the active Window. The native windowing system may
		 * denote the active Window or its children with special decorations,
		 * such as a highlighted title bar. The active Window is always either
		 * the focused Window, or the first Frame or Dialog that is an owner of
		 * the focused Window.
		 */
		public void windowDeactivated(WindowEvent e) {

		}
	}

	/**
	 * @return the pluginToolBar
	 */
	public JToolBar getPluginToolBar() {
		return pluginToolBar;
	}

	/**
	 * @param pluginToolBar
	 *            the pluginToolBar to set
	 */
	public void setPluginToolBar(JToolBar pluginToolBar) {
		this.pluginToolBar = pluginToolBar;
	}

	/**
	 * @return the pluginMenu
	 */
	public JMenu getPluginMenu() {
		return pluginMenu;
	}

	/**
	 * @param pluginMenu
	 *            the pluginMenu to set
	 */
	public void setPluginMenu(JMenu pluginMenu) {
		this.pluginMenu = pluginMenu;
	}

	// /**
	// *
	// * The directory where UnBBayes will search for plugins.
	// * @param pluginDirectory the pluginDirectory to set
	// */
	// public void setPluginDirectory(String pluginDirectory) {
	// this.pluginDirectory = pluginDirectory;
	// }

	/**
	 * The main extension point of the core plugin (Module).
	 * 
	 * @return the pluginModuleExtensionPoint
	 */
	public String getPluginModuleExtensionPoint() {
		return pluginModuleExtensionPoint;
	}

	/**
	 * The main extension point of the core plugin (Module).
	 * 
	 * @param pluginModuleExtensionPoint
	 *            the module's extension ID to set
	 */
	public void setPluginModuleExtensionPoint(String pluginModuleExtensionPoint) {
		this.pluginModuleExtensionPoint = pluginModuleExtensionPoint;
	}

	/**
	 * Inner class for action listener, supporting constructor's param.
	 * 
	 * @author Shou Matsumoto
	 * 
	 */
	protected abstract class ActionListenerSupportingConstructorParam implements
			ActionListener {
		private Object param;

		public ActionListenerSupportingConstructorParam(Object param) {
			this.param = param;
		}

		/**
		 * @return the param
		 */
		public Object getParam() {
			return param;
		}

		/**
		 * @param param
		 *            the param to set
		 */
		public void setParam(Object param) {
			this.param = param;
		}
	}

	/**
	 * Connected, loaded and activated extensions. This map associates an ID to
	 * a {@link UnBBayesModule} or {@link UnBBayesModuleBuilder}
	 * 
	 * @return the pluginMap
	 */
	public Map<String, Class<?>> getPluginMap() {
		if (this.pluginMap == null) {
			this.pluginMap = new HashMap<String, Class<?>>();
		}
		return pluginMap;
	}

	/**
	 * Connected, loaded and activated extensions. This map associates an ID to
	 * a {@link UnBBayesModule} or {@link UnBBayesModuleBuilder}
	 * 
	 * @param pluginMap
	 *            the pluginMap to set
	 */
	public void setPluginList(Map<String, Class<?>> pluginMap) {
		this.pluginMap = pluginMap;
	}

	/**
	 * Adds a menu to a menu bar just before the Help menu, so that Help stays the last menu, as
	 * most applications do (issue #242). If the Help menu is not in the bar (or is null), the
	 * menu is added at the end.
	 *
	 * @param bar the menu bar to add to
	 * @param newMenu the menu to add
	 * @param help the Help menu, or null
	 */
	static void addMenuBeforeHelp(JMenuBar bar, JMenu newMenu, JMenu help) {
		// Look for the Help menu by identity: its title depends on the language.
		for (int i = 0; help != null && i < bar.getMenuCount(); i++) {
			if (bar.getMenu(i) == help) {
				bar.add(newMenu, i);
				return;
			}
		}
		bar.add(newMenu);
	}

	/**
	 * @return the menu
	 */
	public JMenuBar getMenu() {
		return menu;
	}

	/**
	 * @param menu
	 *            the menu to set
	 */
	public void setMenu(JMenuBar menu) {
		this.menu = menu;
	}

	/**
	 * @return the reloadPluginsMenuItem
	 */
	public JMenuItem getReloadPluginsItem() {
		return reloadPluginsMenuItem;
	}

	/**
	 * @param reloadPluginsMenuItem
	 *            the reloadPluginsMenuItem to set
	 */
	public void setReloadPluginsItem(JMenuItem reloadPluginsItem) {
		this.reloadPluginsMenuItem = reloadPluginsItem;
	}

	/**
	 * Obtains all modules that can treat a specific file (it looks mainly at
	 * file extension) at loading time. We do not need this method at saving
	 * time since {@link IPersistenceAwareWindow#getIO()} can do the job by
	 * using {@link BaseIO#save(File, unbbayes.prs.Graph)}.
	 * 
	 * @param file
	 *            : file to be loaded.
	 * @param plugins
	 *            : a map of classes extending UnBBayesModule. The keys are the
	 *            plugin/module IDs.
	 * @return a map of instantiated UnBBayesModule, with setVisible(false). The
	 *         keys are the plugin/module IDs.
	 */
	public Map<String, UnBBayesModule> getUnBBayesModulesByFile(File file,
			Map<String, Class<?>> plugins) {

		Map<String, UnBBayesModule> ret = new HashMap<String, UnBBayesModule>();

		if (plugins != null) {
			for (String id : plugins.keySet()) {
				try {
					UnBBayesModule module = this
							.getUnBBayesModuleByPluginClass(plugins.get(id));
					module.setVisible(false);
					if (module.getIO() != null
							&& module.getIO().supports(file, true)) {
						ret.put(id, module);
					}
				} catch (Exception e) {
					Debug.println(getClass(), "Could not get module for plugin: " + id, e);
				}
			}
		}

		return ret;
	}

	/**
	 * Builds the File &gt; Open filter of a module.
	 * <p>
	 * A module whose I/O claims no file type (a wizard started from a menu, such as the Learning
	 * plug-in's Virtual Evidence Learning, issue #565) gets no filter: an empty one would show as a
	 * blank entry in the chooser's file-type list.
	 *
	 * @param mod : the module; may be null.
	 * @return the filter for the module's loadable file types, or null when it has none.
	 */
	static SimpleFileFilter fileFilterFor(UnBBayesModule mod) {
		if (mod == null) {
			return null;
		}
		String[] extensions = mod.getSupportedFileExtensions(true);
		if (extensions == null || extensions.length == 0) {
			return null;
		}
		return new SimpleFileFilter(extensions, mod.getSupportedFilesDescription(true));
	}

	/**
	 * Obtains all file extensions (with no dots) that a list of plugins can
	 * handle.
	 * 
	 * @param plugins
	 *            : a list of classes extending UnBBayesModule or its builder
	 *            (UnBBayesModuleBuilder)
	 * @return array of string containing all file extensions supported
	 *         currently by the modules.
	 * @see BaseIO#getSupportedFileExtensions(boolean)
	 */
	public String[] getAllSupportedFileExtensions(Collection<Class<?>> plugins) {
		Set<String> ret = new HashSet<String>();

		if (plugins != null) {
			for (Class<?> clazz : plugins) {
				try {
					UnBBayesModule module = this
							.getUnBBayesModuleByPluginClass(clazz);
					module.setVisible(false);
					String[] extensions = module
							.getSupportedFileExtensions(true);
					if (extensions != null) {
						for (String ext : extensions) {
							if (ext != null && (ext.trim().length() > 0)) {
								ret.add(ext);
							}
						}
					}
					module.dispose();
				} catch (Exception e) {
					Debug.println(getClass(), "Could not get module for plugin: " + clazz, e);
				}
			}
		}

		return ret.toArray(new String[ret.size()]);
	}

	/**
	 * A listener for opening an existing file using plugins/modules. Can be
	 * used in 2 ways: 1 - a file is not specified (in this case a file chooser
	 * will be shown to user); 2 - a file is specified (in this case the
	 * listener will just open the file)
	 * 
	 * @author Shou Matsumoto
	 * 
	 */
	public class OpenFileUsingModulesActionListener implements ActionListener {
		private File file = null;
		/** Whether this is <i>File &gt; Open as</i>, which asks for the reader even if it is known. */
		private boolean asks;
		/** What {@link #file} is an example of; null for the user's own files. */
		private ExampleLibrary.Example example = null;

		/** Creates a listener that opens an example as a copy (#2905). */
		OpenFileUsingModulesActionListener(File file, ExampleLibrary.Example example) {
			this.file = file;
			this.example = example;
		}

		/**
		 * Create a listener in order to open a file treating modules'
		 * conflicts.
		 * 
		 * @param file
		 *            : if set to null, a file chooser will be opened to select
		 *            a new file.
		 */
		public OpenFileUsingModulesActionListener(File file) {
			this.file = file;
		}

		/**
		 * Shows a file chooser to the user, using filters provided by
		 * plugins/modules.
		 * 
		 * @return the selected file. Null if no file was selected.
		 * @see JFileChooser#showOpenDialog(java.awt.Component)
		 */
		public File showFileChooser() {
			chooser = new JFileChooser(
					fileHistoryController.getCurrentDirectory());
			chooser.setDialogTitle(resource.getString("openTitle"));
			chooser.setMultiSelectionEnabled(false);
			chooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);

			chooser.setFileView(new FileIcon(UnBBayesFrame.this));

			// fills the file filter for each plugin/module
			for (Class<?> clazz : getPluginMap().values()) {
				UnBBayesModule mod = null;
				try {
					mod = getUnBBayesModuleByPluginClass(clazz);
					if (mod == null) {
						continue;
					}
				} catch (Exception e) {
					Debug.println(getClass(), "Could not get module for plugin: " + clazz, e);
					continue;
				}

				SimpleFileFilter filter = fileFilterFor(mod);
				if (filter != null) {
					chooser.addChoosableFileFilter(filter);
				}

				mod.dispose();
			}

			// filter for all supported files
			SimpleFileFilter allSupportedNetFilter = new SimpleFileFilter(
					getAllSupportedFileExtensions(getPluginMap().values()),
					resource.getString("allNetFileFilter"));
			chooser.addChoosableFileFilter(allSupportedNetFilter);
			chooser.setFileFilter(allSupportedNetFilter);	// make sure this is selected by default

			int option = chooser.showOpenDialog(UnBBayesFrame.this);
			if (option == JFileChooser.APPROVE_OPTION) {
				fileHistoryController.setCurrentDirectory(chooser
						.getCurrentDirectory());
				chooser.setVisible(false);
				chooser.setEnabled(false);
				return chooser.getSelectedFile();
			}

			chooser.setVisible(false);
			chooser.setEnabled(false);
			return null;
		}

		/**
		 * If a file is specified, opens it using an appropriate UnBBayesModule.
		 * I not, a file chooser will be displayed to user and that file will be
		 * opened using an appropriate UnBBayesModule.
		 */
		public void actionPerformed(ActionEvent ae) {
			setCursor(new Cursor(Cursor.WAIT_CURSOR));

			// use a default file or choose one if no default file was provided
			File currentFile = this.file;
			if (currentFile == null) {
				currentFile = this.showFileChooser();
			}

			if (currentFile != null) {
				// create a instance of File
				UnBBayesFrame.this.repaint();

				// load module that can handle the file. Map from id to module.
				Map<String, UnBBayesModule> moduleMap = getUnBBayesModulesByFile(
						currentFile, getPluginMap());

				// choose the best module to load the file
				UnBBayesModule selectedModule = null;
				if (moduleMap.size() == 1) {
					// if there is only one module handling the file, choose it
					selectedModule = moduleMap.values().iterator().next();
				} else if (moduleMap.size() > 1) {
					// if there are more than one module to handle the file, the
					// user shall choose one
					String[] possibleValues = moduleMap.keySet().toArray(
							new String[moduleMap.keySet().size()]);
					Object selectedValue = JOptionPane.showInputDialog(
							UnBBayesFrame.this,
							resource.getString("moduleConflictMessage"),
							resource.getString("moduleConflict"),
							JOptionPane.INFORMATION_MESSAGE, null,
							possibleValues, possibleValues[0]);
					if (selectedValue != null) {
						selectedModule = moduleMap
								.get(selectedValue.toString());
					} else {
						// user appears to have cancelled
						setCursor(new Cursor(Cursor.DEFAULT_CURSOR));

						return;
					}
				}

				// if we reached this code and no module was selected, report
				// error and stop
				if (selectedModule == null) {
					JOptionPane.showMessageDialog(UnBBayesFrame.this,
							resource.getString("unsupportedGraphFormat"),
							resource.getString("loadNetException"),
							JOptionPane.ERROR_MESSAGE);
					setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
					return;
				}

				try {
					// loading network
					if (asks) {
						unbbayes.io.ReaderChoices.askAgain(currentFile);
					}
					UnBBayesModule mod = example == null ? controller.loadNet(currentFile, selectedModule)
							: loadCopy(currentFile, selectedModule, example.getName());

					if (mod != null) {
						if (example == null) {
							mod.setFile(currentFile);
						} else {
							mod.putClientProperty(OpenedExample.PROPERTY, new OpenedExample(example.getFile(), example.getEvidence()));
						}
						addWindow(mod);
						showLoadWarnings(mod, currentFile);
						if (example != null) {
							showAnswers(mod);
						}
					}
				} catch (Throwable e) {
					e.printStackTrace();
					// debug might be associated with a file log, so also print to it
					Debug.println(getClass(), "Could not load Bayesian Network", e);
					JOptionPane.showMessageDialog(UnBBayesFrame.this,
							e.getMessage(),
							resource.getString("loadNetException"),
							JOptionPane.ERROR_MESSAGE);
				}

			}
			setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
		}
	}

	/**
	 * @return the unbbayesPluginContextHolder
	 */
	public UnBBayesPluginContextHolder getUnbbayesPluginContextHolder() {
		return unbbayesPluginContextHolder;
	}

	/**
	 * @param unbbayesPluginContextHolder
	 *            the unbbayesPluginContextHolder to set
	 */
	public void setUnbbayesPluginContextHolder(
			UnBBayesPluginContextHolder unbbayesPluginContextHolder) {
		this.unbbayesPluginContextHolder = unbbayesPluginContextHolder;
	}

	/**
	 * This is the split button containing buttons to start plugin-based
	 * modules. This is usually inserted inside {@link #getPluginToolBar()}
	 * 
	 * @return the pluginSplitButton
	 */
	public SplitToggleButton getPluginSplitButton() {
		return pluginSplitButton;
	}

	/**
	 * This is the split button containing buttons to start plugin-based
	 * modules. This is usually inserted inside {@link #getPluginToolBar()}
	 * 
	 * @param pluginSplitButton
	 *            the pluginSplitButton to set
	 */
	public void setPluginSplitButton(SplitToggleButton pluginSplitButton) {
		this.pluginSplitButton = pluginSplitButton;
	}

	/**
	 * This is just an action listener for menu items inserted within the
	 * {@link UnBBayesFrame#getPluginSplitButton()} or
	 * {@link UnBBayesFrame#getToolsSplitButton()}.
	 * 
	 * @author Shou Matsumoto
	 * 
	 */
	protected class SplitButtonMenuActionListener implements ActionListener {

		// the button to be set as the split button's main button, after this
		// action listener is called
		private JButton mainButton;

		// the split button to use this action listener
		private SplitToggleButton splitButton;

		/**
		 * Constructor setting the button to be set as main button at
		 * {@link #actionPerformed(ActionEvent)}
		 * 
		 * @param mainButton
		 *            : the button to be set as the split button's main button,
		 *            after this action listener is called
		 */
		public SplitButtonMenuActionListener(SplitToggleButton splitButton,
				JButton mainButton) {
			this.mainButton = mainButton;
			this.splitButton = splitButton;
		}

		/*
		 * (non-Javadoc)
		 * 
		 * @see
		 * java.awt.event.ActionListener#actionPerformed(java.awt.event.ActionEvent
		 * )
		 */
		public void actionPerformed(ActionEvent e) {
			this.splitButton.setMainButton(this.mainButton);
			this.splitButton.getMenu().setVisible(false);
			this.splitButton.updateUI();
			this.splitButton.repaint();

			// press the button
			this.splitButton.getMainButton().doClick();
		}

	}

	/**
	 * This is a sub menu where functionalities like "new BN" or "new MSBN"
	 * resides.
	 * 
	 * @return newMenu
	 */
	public JMenu getNewMenu() {
		return newMenu;
	}

	/**
	 * This is a menu where tools (e.g. learning modules) resides.
	 * 
	 * @return toolsMenu
	 */
	public JMenu getToolsMenu() {
		return toolsMenu;
	}

	/**
	 * This is a sub menu where sampling modules resides.
	 * 
	 * @return samplingMenu
	 */
	public JMenu getSamplingMenu() {
		return samplingMenu;
	}

	/**
	 * @return the jtbFile
	 */
	public JToolBar getJtbFile() {
		return jtbFile;
	}

	/**
	 * It maps a module category into a menu
	 * 
	 * @return the moduleCategoryToComponentsMap
	 */
	public Map<String, List<JComponent>> getModuleCategoryToComponentsMap() {
		return moduleCategoryToComponentsMap;
	}

	/**
	 * It maps a module category into a menu
	 * 
	 * @param moduleCategoryToComponentsMap
	 *            the moduleCategoryToJMenuMap to set
	 */
	public void setModuleCategoryToComponentsMap(
			Map<String, List<JComponent>> moduleCategoryToComponentsMap) {
		this.moduleCategoryToComponentsMap = moduleCategoryToComponentsMap;
	}

	/**
	 * This separator separates the "reload plugin" option from other plugins
	 * 
	 * @return the pluginMenuSeparator
	 */
	public Separator getPluginMenuSeparator() {
		return pluginMenuSeparator;
	}

	/**
	 * This separator separates the "reload plugin" option from other plugins
	 * 
	 * @param pluginMenuSeparator
	 *            the pluginMenuSeparator to set
	 */
	public void setPluginMenuSeparator(Separator pluginMenuSeparator) {
		this.pluginMenuSeparator = pluginMenuSeparator;
	}

	/**
	 * It stores all modules' components which was not added into the default
	 * plugin split button. They need special attention, since they are usually
	 * situated at other JTB, and must be removed at plugin reload. The buttons
	 * are mapped to the component where they were added.
	 * 
	 * @return the mapOfComponentsToBeRemovedAtPluginReload
	 */
	public Map<JComponent, JComponent> getMapOfComponentsToBeRemovedAtPluginReload() {
		return mapOfComponentsToBeRemovedAtPluginReload;
	}

	/**
	 * It stores all modules' components which was not added into the default
	 * plugin split button. They need special attention, since they are usually
	 * situated at other JTB, and must be removed at plugin reload. The buttons
	 * are mapped to the component where they were added.
	 * 
	 * @param mapOfComponentsToBeRemovedAtPluginReload
	 *            the mapOfComponentsToBeRemovedAtPluginReload to set
	 * @see #getJtbFile()
	 */
	public void setMapOfComponentsToBeRemovedAtPluginReload(
			Map<JComponent, JComponent> listOfBNModulesAtFileJTB) {
		this.mapOfComponentsToBeRemovedAtPluginReload = listOfBNModulesAtFileJTB;
	}

	/**
	 * @return the jtbNew
	 */
	public JToolBar getJtbNew() {
		return jtbNew;
	}

	/**
	 * @param jtbNew
	 *            the jtbNew to set
	 */
	public void setJtbNew(JToolBar jtbNew) {
		this.jtbNew = jtbNew;
	}

	/**
	 * @return the controller
	 */
	public MainController getController() {
		return controller;
	}

	/**
	 * @param controller
	 *            the controller to set
	 */
	public void setController(MainController controller) {
		this.controller = controller;
	}

	/**
	 * @return the desktop
	 */
	public MDIDesktopPane getDesktop() {
		return desktop;
	}

	/**
	 * @param desktop
	 *            the desktop to set
	 */
	public void setDesktop(MDIDesktopPane desktop) {
		this.desktop = desktop;
	}

	/**
	 * @return the jtbTools
	 */
	public JToolBar getJtbTools() {
		return jtbTools;
	}

	/**
	 * @param jtbTools
	 *            the jtbTools to set
	 */
	public void setJtbTools(JToolBar jtbTools) {
		this.jtbTools = jtbTools;
	}

	/**
	 * @return the toolsSplitButton
	 */
	public SplitToggleButton getToolsSplitButton() {
		return toolsSplitButton;
	}

	/**
	 * @param toolsSplitButton
	 *            the toolsSplitButton to set
	 */
	public void setToolsSplitButton(SplitToggleButton toolsSplitButton) {
		this.toolsSplitButton = toolsSplitButton;
	}

	/** @return {@code wanted}, which grows with the size of the text, but never more than the screen has free */
	static Dimension smallestSize(Dimension wanted, Dimension free) {
		return new Dimension(Math.min(wanted.width, free.width), Math.min(wanted.height, free.height));
	}

}
