package unbbayes.gui.assistant;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.prefs.Preferences;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JMenuItem;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

import unbbayes.actions.ActionRegistry;
import unbbayes.assistant.AssistantSettings;
import unbbayes.assistant.Transport;
import unbbayes.assistant.Workspace;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;

/**
 * Shows the {@link AssistantPanel} for the main window (issue #489), opened from Help &gt;
 * UnBBayes Assistant. It works on whichever network window is selected when a message is sent.
 * <p>
 * The assistant is either <b>docked</b>, a side panel on the right of the main window, in a
 * split pane the user can resize (the default, issue #711), or <b>floating</b>, a non-modal
 * window of its own. The header's Dock/Float button switches, and the choice is remembered.
 * </p>
 */
public class AssistantWindow {

	/** The width of the side panel when first docked. */
	static final int DOCKED_WIDTH = 440;
	/** The preference key for docked (true) or floating (false). */
	static final String DOCKED_KEY = "assistant.docked";

	private static AssistantWindow instance;
	/** Where the dock choice is kept; tests use their own node. */
	static Preferences preferences = Preferences.userNodeForPackage(AssistantWindow.class);

	private final UnBBayesFrame frame;
	private final AssistantPanel.Targets targets;
	private final AssistantPanel panel;
	private JDialog dialog;
	private JSplitPane split;
	private boolean docked;

	AssistantWindow(UnBBayesFrame frame) {
		this(frame, AssistantSettings.defaultFolder(), Transport.DEFAULT, Locale.getDefault());
	}

	/**
	 * @param frame          the main window
	 * @param settingsFolder where the assistant's settings are kept
	 * @param transport      HTTP; a scripted one in screenshots and tests
	 * @param locale         the interface language
	 */
	AssistantWindow(final UnBBayesFrame frame, File settingsFolder, Transport transport, Locale locale) {
		this.frame = frame;
		final ActionRegistry registry = ActionRegistry.standard();
		targets = new AssistantPanel.Targets() {
			public AssistantPanel.Target current() {
				return selected(frame, registry);
			}

			public AssistantPanel.Target create() {
				frame.getController().newPN(); // adds and selects a new network window
				return selected(frame, registry);
			}

			/** The editor can always open a new network window (#1274). */
			public boolean canCreate() {
				return true;
			}

			public boolean open() {
				frame.new OpenFileUsingModulesActionListener(null).actionPerformed(null);
				return true;
			}

			/**
			 * Opens the lesson's network in a new window, as a copy without a file (#3354): Save asks where to put it,
			 * so starting the lesson again never touches the user's work.
			 */
			public AssistantPanel.Target openLesson(String resource) {
				java.nio.file.Path folder = null;
				try {
					folder = java.nio.file.Files.createTempDirectory("unbbayes-lesson");
					java.io.File file = lessonFile(resource, folder);
					if (file == null) {
						return null;
					}
					unbbayes.util.extension.UnBBayesModule window = frame.loadCopy(file,
							new NetworkWindow(new unbbayes.prs.bn.ProbabilisticNetwork("lesson")),
							resource.replaceFirst("\\.[^.]*$", ""));
					if (window == null) {
						return null;
					}
					frame.addWindow(window);
					window.setVisible(true);
					window.setSelected(true);
					return selected(frame, registry);
				} catch (java.io.IOException | java.beans.PropertyVetoException e) {
					return null;
				} finally {
					if (folder != null) {
						new java.io.File(folder.toFile(), resource).delete();
						folder.toFile().delete();
					}
				}
			}
		};
		panel = new AssistantPanel(targets, settingsFolder, transport, locale);
		panel.setMinimumSize(new Dimension(320, 300));
		panel.setDock(new AssistantPanel.Dock() {
			public boolean isDocked() {
				return docked;
			}

			public void toggle() {
				place(!docked);
				preferences.putBoolean(DOCKED_KEY, docked);
			}

			public void close() {
				hide();
			}
		});
	}

	/**
	 * A lesson's network, copied from the lessons folder on the class path into {@code folder}, for the editor to read.
	 *
	 * @param resource a file name in {@link unbbayes.assistant.Lesson#FOLDER}
	 * @param folder   an empty folder
	 * @return the copy, or null if there is no such file
	 */
	static java.io.File lessonFile(String resource, java.nio.file.Path folder) throws java.io.IOException {
		if (!resource.matches("[A-Za-z0-9_.-]+")) {
			return null;
		}
		try (java.io.InputStream in = AssistantWindow.class
				.getResourceAsStream(unbbayes.assistant.Lesson.FOLDER + resource)) {
			if (in == null) {
				return null;
			}
			java.nio.file.Path file = folder.resolve(resource);
			java.nio.file.Files.copy(in, file);
			return file.toFile();
		}
	}

	/** The selected editor window as a target, or null if it is not a supported network. */
	private static AssistantPanel.Target selected(UnBBayesFrame frame, ActionRegistry registry) {
		JInternalFrame selected = frame.getSelectedWindow();
		if (!(selected instanceof NetworkWindow) || !EditorWorkspace.supports((NetworkWindow) selected)) {
			return null;
		}
		return target(new EditorWorkspace((NetworkWindow) selected, registry));
	}

	/** The editor window as an assistant target. */
	static AssistantPanel.Target target(final EditorWorkspace workspace) {
		return new AssistantPanel.Target() {
			public Object getKey() {
				return workspace.getWindow();
			}

			public String getName() {
				return workspace.getWindow().getNet().getName();
			}

			public Workspace getWorkspace() {
				return workspace;
			}

		};
	}

	private static ResourceBundle text() {
		return ResourceBundle.getBundle("unbbayes.gui.assistant.resources.AssistantResources");
	}

	/** Shows the assistant for {@code frame}, docked or floating as last chosen. */
	public static void open(UnBBayesFrame frame) {
		if (instance == null || instance.frame != frame) {
			if (instance != null) {
				instance.hide();
			}
			instance = new AssistantWindow(frame);
		}
		instance.place(preferences.getBoolean(DOCKED_KEY, true));
	}

	/**
	 * System property that shows ({@code true}) or hides ({@code false}) Help &gt; UnBBayes
	 * Assistant, whatever the version: {@code -Dunbbayes.assistant=true}.
	 */
	public static final String ENABLED_PROPERTY = "unbbayes.assistant";

	/**
	 * The pre-release versions that show the assistant: a version ending in {@code -alpha} or
	 * {@code -beta}, optionally followed by a dot and a number ({@code -alpha1}, {@code -beta.2}).
	 */
	static final String PRE_RELEASE = ".*-(alpha|beta)[.]?\\d*";

	/**
	 * Whether the Help menu offers the assistant. It is left out of releases until it works well
	 * enough (Rommel's decision of 2026-12-05, issues #488 and #489): development builds, whose
	 * version ends in {@code -SNAPSHOT}, alpha builds, such as {@code 4.46.66-alpha1}
	 * (#918), and beta builds, such as {@code 4.49.0-beta1} (#1056), show it; other releases
	 * (final and release candidates) don't, unless {@link #ENABLED_PROPERTY} turns it on.
	 */
	public static boolean isOffered() {
		return isOffered(unbbayes.util.ApplicationPropertyHolder.getProperty().getProperty("version"),
				System.getProperty(ENABLED_PROPERTY));
	}

	/**
	 * The rule of {@link #isOffered()}, for tests.
	 *
	 * @param version the core's version, from application.properties (may be null)
	 * @param property the value of {@link #ENABLED_PROPERTY}; null or blank when not set
	 * @return the property's value when it is set, otherwise whether {@code version} is a snapshot
	 *         , an alpha or a beta
	 */
	static boolean isOffered(String version, String property) {
		if (property != null && !property.trim().isEmpty()) {
			return Boolean.parseBoolean(property.trim());
		}
		if (version == null) {
			return false;
		}
		String v = version.trim();
		// "-alpha", "-alpha1", "-alpha.2": the assistant is what an alpha is for (#918).
		// "-beta", "-beta1", "-beta.2": a beta is the assistant's next public step (#1056).
		// The whole suffix must match, so "-alphabet" or "-betamax" don't count.
		return v.endsWith("-SNAPSHOT") || v.matches(PRE_RELEASE);
	}

	/** The Help menu item that opens the assistant. */
	public static JMenuItem menuItem(final UnBBayesFrame frame) {
		JMenuItem item = new JMenuItem(text().getString("menuItem"));
		item.addActionListener(e -> open(frame));
		return item;
	}

	/**
	 * The toolbar button that opens the assistant, placed beside Help (issue #711). It shows the
	 * sparkle icon, or the word "Assistant" if the icon cannot be loaded.
	 */
	public static JButton toolbarButton(final UnBBayesFrame frame) {
		javax.swing.ImageIcon icon = unbbayes.controller.IconController.getInstance().getAssistantIcon();
		JButton ret = icon == null ? new JButton(text().getString("toolbarText")) : new JButton(icon);
		ret.setToolTipText(text().getString("toolbarTip"));
		ret.getAccessibleContext().setAccessibleName(text().getString("toolbarText"));
		ret.addActionListener(e -> open(frame));
		return ret;
	}

	/** Shows the panel docked or floating, taking it out of where it was. */
	void place(boolean dock) {
		hide();
		docked = dock;
		if (dock) {
			dock();
		} else {
			floating();
		}
		panel.updateDockButton();
	}

	/** Puts the panel on the right of the main window's desktop, in a split pane. */
	private void dock() {
		Container content = frame.getContentPane();
		BorderLayout layout = (BorderLayout) content.getLayout();
		Component center = layout.getLayoutComponent(BorderLayout.CENTER);
		content.remove(center);
		split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, center, panel);
		split.setResizeWeight(1); // the desktop takes the extra space when the frame grows
		split.setContinuousLayout(true);
		split.setBorder(null);
		content.add(split, BorderLayout.CENTER);
		content.revalidate();
		final int width = content.getWidth();
		SwingUtilities.invokeLater(() -> split.setDividerLocation(Math.max(200, width - DOCKED_WIDTH)));
	}

	/** Shows the panel in a window of its own beside the main one. */
	private void floating() {
		dialog = new JDialog(frame, text().getString("title"), false);
		dialog.setContentPane(panel);
		dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		dialog.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosed(WindowEvent e) {
				if (dialog == e.getWindow()) {
					dialog = null;
				}
			}
		});
		dialog.setMinimumSize(new Dimension(380, 420));
		dialog.setSize(460, Math.max(560, frame.getHeight() - 80));
		Rectangle bounds = frame.getBounds();
		dialog.setLocation(Math.max(0, bounds.x + bounds.width - dialog.getWidth() - 20), bounds.y + 60);
		dialog.setVisible(true);
		dialog.toFront();
	}

	/** Takes the panel out of the split pane or the window; the conversation is kept. */
	void hide() {
		if (split != null) {
			Container content = frame.getContentPane();
			Component center = split.getLeftComponent();
			split.remove(panel);
			content.remove(split);
			content.add(center, BorderLayout.CENTER);
			content.revalidate();
			content.repaint();
			split = null;
		}
		if (dialog != null) {
			JDialog old = dialog;
			dialog = null;
			old.setContentPane(new javax.swing.JPanel());
			old.dispose();
		}
	}

	/** For tests: the selected network, and new or opened ones. */
	AssistantPanel.Targets targets() {
		return targets;
	}

	/** For tests: the panel. */
	AssistantPanel getPanel() {
		return panel;
	}

	/** For tests: true if docked and showing in the main window. */
	boolean isDocked() {
		return docked && split != null;
	}

	/** For tests: the floating window, or null. */
	JDialog getDialog() {
		return dialog;
	}

	/** For tests: whether {@code owner} is this window's frame. */
	boolean isOwnedBy(Frame owner) {
		return frame == owner;
	}

	/** For tests: the assistant shown for the last frame, or null. */
	static AssistantWindow current() {
		return instance;
	}
}
