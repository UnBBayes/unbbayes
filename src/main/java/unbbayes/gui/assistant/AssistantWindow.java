package unbbayes.gui.assistant;

import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Rectangle;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JDialog;
import javax.swing.JInternalFrame;
import javax.swing.JMenuItem;
import javax.swing.WindowConstants;

import unbbayes.actions.ActionRegistry;
import unbbayes.assistant.AssistantSettings;
import unbbayes.assistant.Transport;
import unbbayes.assistant.Workspace;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;

/**
 * The window that holds the {@link AssistantPanel} (issue #489): a non-modal window beside the
 * main one, opened from Help &gt; UnBBayes Assistant. It works on whichever network window is
 * selected when a message is sent.
 */
public class AssistantWindow extends JDialog {

	private static final long serialVersionUID = 1L;

	private static AssistantWindow instance;

	private AssistantWindow(final UnBBayesFrame frame) {
		super(frame, text().getString("title"), false);
		final ActionRegistry registry = ActionRegistry.standard();
		AssistantPanel panel = new AssistantPanel(new AssistantPanel.Targets() {
			public AssistantPanel.Target current() {
				JInternalFrame selected = frame.getSelectedWindow();
				if (!(selected instanceof NetworkWindow) || !EditorWorkspace.supports((NetworkWindow) selected)) {
					return null;
				}
				return target(new EditorWorkspace((NetworkWindow) selected, registry));
			}
		}, AssistantSettings.defaultFolder(), Transport.DEFAULT, Locale.getDefault());
		setContentPane(panel);
		setDefaultCloseOperation(WindowConstants.HIDE_ON_CLOSE);
		setMinimumSize(new Dimension(380, 420));
		setSize(460, Math.max(560, frame.getHeight() - 80));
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

			public boolean isEditable() {
				return workspace.isEditable();
			}
		};
	}

	private static ResourceBundle text() {
		return ResourceBundle.getBundle("unbbayes.gui.assistant.resources.AssistantResources");
	}

	/** Shows the assistant beside {@code frame}, creating it the first time. */
	public static void open(UnBBayesFrame frame) {
		if (instance == null || instance.getOwner() != frame) {
			instance = new AssistantWindow(frame);
			Rectangle bounds = frame.getBounds();
			instance.setLocation(Math.max(0, bounds.x + bounds.width - instance.getWidth() - 20), bounds.y + 60);
		}
		instance.setVisible(true);
		instance.toFront();
	}

	/** The Help menu item that opens the assistant. */
	public static JMenuItem menuItem(final UnBBayesFrame frame) {
		JMenuItem item = new JMenuItem(text().getString("menuItem"));
		item.addActionListener(e -> open(frame));
		return item;
	}

	/** For tests: whether {@code owner} is this window's frame. */
	boolean isOwnedBy(Frame owner) {
		return getOwner() == owner;
	}
}
