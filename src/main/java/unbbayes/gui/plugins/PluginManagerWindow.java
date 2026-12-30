package unbbayes.gui.plugins;

import java.awt.Color;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JOptionPane;

import org.java.plugin.registry.PluginDescriptor;

import unbbayes.gui.plugins.PluginListPanel.View;
import unbbayes.gui.plugins.PluginWords.Question;
import unbbayes.gui.util.DocsBrowser;
import unbbayes.util.ApplicationDirectory;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.install.KeptFiles;
import unbbayes.util.extension.install.PluginCopy;
import unbbayes.util.extension.install.PluginEntry;
import unbbayes.util.extension.install.PluginShelf;
import unbbayes.util.extension.install.StartMemory;
import unbbayes.util.extension.manager.RefusedPlugin;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * The plug-in manager of UnBBayes 5 (#4069), <i>Plugins &gt; Manage plug-ins…</i>: a card over the main window, which is darker meanwhile.
 * It is drawn in docs/design/plugin-manager.md.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class PluginManagerWindow extends JDialog {

	private static final long serialVersionUID = 1L;

	/** Around the card, at least. */
	private static final int MARGIN = 28;

	private final JFrame owner;
	private final transient PluginShelf shelf;
	private final transient PluginWords words;
	private final transient Consumer<Runnable> quit;
	private final transient List<String> again = Restarter.getCommand();
	private final Component before;
	private final JComponent shade = new JComponent() {
		private static final long serialVersionUID = 1L;

		@Override
		protected void paintComponent(Graphics g) {
			g.setColor(new Color(0, 0, 0, 97));
			g.fillRect(0, 0, getWidth(), getHeight());
		}
	};
	private final transient ComponentAdapter follow = new ComponentAdapter() {
		@Override
		public void componentMoved(ComponentEvent e) {
			placeOverOwner();
		}

		@Override
		public void componentResized(ComponentEvent e) {
			placeOverOwner();
		}
	};

	/**
	 * Shows it, and returns when it is closed.
	 * @param isMore whether it starts with the plug-ins that can be added, and not with the installed ones
	 * @param quit asks about unsaved work, and if the user doesn't cancel, runs what it gets and ends the program
	 */
	public static void open(JFrame owner, UnBBayesPluginContextHolder holder, boolean isMore, Consumer<Runnable> quit) {
		PluginShelf shelf;
		try {
			shelf = openShelf(holder);
		} catch (IOException e) {
			Debug.println(PluginManagerWindow.class, "Can't read the plug-ins", e);
			JOptionPane.showMessageDialog(owner, e.getLocalizedMessage(), new PluginWords(getLanguage()).get("title"), JOptionPane.ERROR_MESSAGE);
			return;
		}
		PluginManagerWindow window = new PluginManagerWindow(owner, shelf, getLanguage(), isMore ? View.MORE : View.INSTALLED, quit);
		shelf.setNotStarted(holder.getNotStarted(), holder.getNotStartedNeeding());
		shelf.check();
		window.setVisible(true);
	}

	/** @return <i>6 plug-ins were changed.</i>, in the program's language */
	public static String saysChanged(int number) {
		return new PluginWords(getLanguage()).count("wereChanged", number) + ".";
	}

	/** @return the word for the link that opens the manager on what was changed */
	public static String saysShow() {
		return new PluginWords(getLanguage()).get("showChanged");
	}

	/** @return whether the plug-in manager asked for the restart that led to this start, so {@link #atStart} opens the window again */
	public static boolean isRestarted(UnBBayesPluginContextHolder holder) {
		try {
			PluginDescriptor core = holder.getPluginManager().getRegistry().getPluginDescriptor(holder.getPluginCoreID());
			return StartMemory.read(holder.getOwnPluginsDirectory(core.getVersion())).isRestarted();
		} catch (RuntimeException e) {
			Debug.println(PluginManagerWindow.class, "Can't tell whether the manager asked for this start", e);
			return false;
		}
	}

	/**
	 * Shows the message at the start of UnBBayes (#4072) if it has something new to say, and the manager if the user asks for it there. It returns at
	 * once: the message opens when the published list has arrived, or can't. After <i>Restart UnBBayes</i> the window opens again and no message
	 * comes (#4553, D9).
	 * @param quit as for {@link #open}
	 * @param count hears the number for the menu: what the message names, and the box
	 * @param made hears how many changes this start made, if the manager doesn't open by itself, and 0 when the message opens the manager (#4558)
	 * @param refused the loader's refusals that no window has shown yet
	 * @param problems the loader's problems that no window has shown yet
	 * @param loader shows those of the two that the message doesn't cover, when the message itself isn't shown; both can be empty
	 */
	public static void atStart(JFrame owner, UnBBayesPluginContextHolder holder, Consumer<Runnable> quit, IntConsumer count, IntConsumer made, List<RefusedPlugin> refused,
			List<String> problems, BiConsumer<List<RefusedPlugin>, List<String>> loader) {
		PluginShelf shelf;
		try {
			shelf = openShelf(holder);
		} catch (IOException e) {
			Debug.println(PluginManagerWindow.class, "Can't read the plug-ins", e);
			loader.accept(refused, problems);
			return;
		}
		shelf.setNotStarted(holder.getNotStarted(), holder.getNotStartedNeeding());
		atStart(owner, shelf, quit, count, made, refused, problems, loader,
				(plan, canStartAgain) -> StartNotice.ask(owner, shelf, plan, getLanguage(), canStartAgain));
	}

	/**
	 * The rest of {@link #atStart(JFrame, UnBBayesPluginContextHolder, Consumer, IntConsumer, IntConsumer, List, List, BiConsumer)}, with the shelf.
	 * @param ask shows the message and returns what was clicked; the second argument is whether UnBBayes can start itself again
	 */
	static void atStart(JFrame owner, PluginShelf shelf, Consumer<Runnable> quit, IntConsumer count, IntConsumer made, List<RefusedPlugin> refused,
			List<String> problems, BiConsumer<List<RefusedPlugin>, List<String>> loader, BiFunction<StartNotice.Plan, Boolean, StartNotice.Choice> ask) {
		StartMemory memory = StartMemory.read(shelf.getFolder());
		StartNotice.Plan plan = StartNotice.plan(shelf, memory, refused, problems);
		count.accept(plan.count());
		if (memory.isRestarted()) {
			memory.setRestarted(false);
			memory.tell(plan.named, plan.more); // the window says it
			loader.accept(plan.refused, plan.problems);
			PluginManagerWindow window = new PluginManagerWindow(owner, shelf, getLanguage(), View.INSTALLED, quit);
			shelf.check();
			window.setVisible(true); // closes the shelf
			return;
		}
		made.accept(shelf.getMade()); // the rows and the box say it when the manager is opened; until then the start page does
		if (!plan.isNews) {
			memory.tell(plan.named, plan.more); // what is resolved is forgotten, so that it is news if it comes back
			shelf.close();
			loader.accept(plan.refused, plan.problems);
			return;
		}
		Runnable show = () -> {
			StartNotice.Choice choice;
			List<String> again;
			try {
				for (Window each : owner == null ? new Window[0] : owner.getOwnedWindows()) {
					if (each instanceof PluginManagerWindow && each.isShowing()) { // the list came late, and the user is there already
						shelf.close();
						loader.accept(plan.refused, plan.problems); // what the message would have added
						return;
					}
				}
				// the published list says which plug-ins belong to one ZIP, so what there is to say is worked out again (#4729)
				StartNotice.Plan now = StartNotice.plan(shelf, memory, refused, problems);
				count.accept(now.count());
				memory.tell(now.named, now.more);
				if (!now.isNews) {
					shelf.close();
					loader.accept(now.refused, now.problems);
					return;
				}
				again = Restarter.getCommand();
				choice = ask.apply(now, again != null);
			} catch (RuntimeException e) { // the user still hears what was left out (#4729)
				Debug.println(PluginManagerWindow.class, "Can't build the message at the start", e);
				shelf.close();
				loader.accept(refused, problems);
				return;
			}
			if (choice == StartNotice.Choice.LATER) {
				shelf.close();
				return;
			}
			if (choice == StartNotice.Choice.RESTART || choice == StartNotice.Choice.PUT_ASIDE) {
				shelf.close();
				restart(owner, shelf, new PluginWords(getLanguage()), again, quit,
						choice == StartNotice.Choice.PUT_ASIDE ? shelf::putAside : null);
				return;
			}
			made.accept(0); // the window says it
			PluginManagerWindow window = new PluginManagerWindow(owner, shelf, getLanguage(), View.INSTALLED, quit);
			if (choice == StartNotice.Choice.UPDATE_ALL) {
				shelf.getAll();
			}
			window.setVisible(true); // closes the shelf
		};
		boolean[] shown = new boolean[1];
		shelf.setListener(() -> {
			if (!shown[0] && StartNotice.isReady(shelf)) {
				shown[0] = true;
				EventQueue.invokeLater(show); // outside of the shelf's own call
			}
		});
		shelf.check();
	}

	/**
	 * Asks about unsaved work and restarts UnBBayes. Unless the user cancels, the next start opens the manager again (D9).
	 * @param again the command that starts UnBBayes; null if it can't start itself, and the button only said Quit
	 * @param before what has to happen first; null if nothing
	 */
	private static void restart(JFrame owner, PluginShelf shelf, PluginWords words, List<String> again, Consumer<Runnable> quit,
			PluginManagerPanel.Step before) {
		EventQueue.invokeLater(() -> quit.accept(() -> {
			if (before != null) {
				try {
					before.run();
				} catch (IOException e) { // the next start shows the same box again
					Debug.println(PluginManagerWindow.class, "Can't put aside what waited", e);
					say(owner, words, words.get("notWritable", shelf.getFolder()));
				}
			}
			StartMemory memory = StartMemory.read(shelf.getFolder());
			memory.setRestarted(true);
			memory.write();
			if (again != null && !Restarter.start(again)) {
				say(owner, words, words.get("startAgain"));
			}
		}));
	}

	private void forgetChanges() {
		StartMemory memory = StartMemory.read(shelf.getFolder());
		if (!memory.getChanged().isEmpty()) {
			memory.getChanged().clear();
			memory.write();
		}
	}

	private static void say(Component over, PluginWords words, String text) {
		JOptionPane.showMessageDialog(over, text, words.get("title"), JOptionPane.PLAIN_MESSAGE);
	}

	private static PluginShelf openShelf(UnBBayesPluginContextHolder holder) throws IOException {
		PluginDescriptor core = holder.getPluginManager().getRegistry().getPluginDescriptor(holder.getPluginCoreID());
		File folder = holder.getOwnPluginsDirectory(core.getVersion());
		PluginShelf shelf = PluginShelf.open(folder, readOthers(holder, folder), core.getVersion(), ScreenshotReader::read, EventQueue::invokeLater);
		shelf.setChanged(StartMemory.read(folder).getChanged());
		return shelf;
	}

	/** @return what is in the other folders that UnBBayes loads: its own, and the one that it shares with UnBBayes 4 */
	private static List<PluginCopy> readOthers(UnBBayesPluginContextHolder holder, File folder) throws IOException {
		List<PluginCopy> others = new ArrayList<PluginCopy>(PluginCopy.readOtherFolder(ApplicationDirectory.resolve(holder.getPluginsDirectoryName())));
		File shared = holder.getUserPluginsDirectory();
		if (shared != null && !shared.getAbsoluteFile().equals(folder.getAbsoluteFile())) {
			others.addAll(PluginCopy.readSharedFolder(shared));
		}
		return others;
	}

	private static Locale getLanguage() {
		return ResourceController.newInstance().getDefaultLocale();
	}

	PluginManagerWindow(JFrame owner, PluginShelf shelf, Locale language, View view, Consumer<Runnable> quit) {
		super(owner, new PluginWords(language).get("title"), ModalityType.APPLICATION_MODAL);
		this.owner = owner;
		this.shelf = shelf;
		this.words = new PluginWords(language);
		this.quit = quit;
		this.before = owner.getGlassPane();
		setUndecorated(true);
		PluginManagerPanel panel = new PluginManagerPanel(shelf, language, new Around());
		panel.show(view);
		setContentPane(panel);
		if (getGraphicsConfiguration().isTranslucencyCapable()) {
			setBackground(new Color(0, 0, 0, 0)); // the corners are round
		}
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowOpened(WindowEvent e) {
				panel.getSearch().requestFocusInWindow();
			}
		});
		placeOverOwner();
	}

	/** In the middle of the main window, as large as in the design if there is room. */
	private void placeOverOwner() {
		Dimension room = owner.getRootPane().getSize();
		int width = Math.min(PluginSizes.px(960), room.width - 2 * MARGIN);
		int height = Math.min(PluginSizes.px(788), room.height - 2 * MARGIN);
		Point corner = owner.getRootPane().isShowing() ? owner.getRootPane().getLocationOnScreen() : new Point();
		width = Math.max(width, 360); // a tiny main window: the card is larger than it
		height = Math.max(height, 320);
		setBounds(corner.x + (room.width - width) / 2, corner.y + (room.height - height) / 2, width, height);
		validate();
	}

	@Override
	public void setVisible(boolean visible) {
		if (visible) {
			owner.setGlassPane(shade);
			shade.setVisible(true);
			owner.addComponentListener(follow);
		}
		try {
			super.setVisible(visible); // returns when it is closed
		} finally {
			end();
		}
	}

	/** Gives the main window back. */
	private void end() {
		if (owner.getGlassPane() == shade) {
			owner.setGlassPane(before);
			owner.removeComponentListener(follow);
			forgetChanges(); // the rows are back to normal the next time
			shelf.close();
		}
	}

	/** What the buttons of the panel need from its window. */
	private final class Around implements PluginManagerPanel.Host {

		@Override
		public boolean ask(Question question) {
			String cancel = words.get("cancel");
			Object[] choices = { question.yes, cancel };
			return JOptionPane.showOptionDialog(PluginManagerWindow.this, getText(question), words.get("title"), JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null,
					choices, cancel) == 0;
		}

		@Override
		public void close() {
			dispose();
		}

		@Override
		public void restart(PluginManagerPanel.Step before) {
			dispose();
			PluginManagerWindow.restart(owner, shelf, words, again, quit, before);
		}

		@Override
		public void browse(URI page) {
			DocsBrowser.open(PluginManagerWindow.this, page, DocsBrowser.DESKTOP, DocsBrowser.DIALOG);
		}

		@Override
		public boolean canStartAgain() {
			return again != null;
		}

		@Override
		public void openFolder(File folder) {
			try {
				if (folder.isDirectory() || folder.mkdirs()) {
					Desktop.getDesktop().open(folder);
					return;
				}
			} catch (IOException | RuntimeException e) {
				Debug.println(PluginManagerWindow.class, "Can't show " + folder, e);
			}
			JOptionPane.showMessageDialog(PluginManagerWindow.this, words.get(notOpenedKey(folder, shelf.getFolder(), KeptFiles.getFolder()), folder), words.get("title"), JOptionPane.PLAIN_MESSAGE);
		}
	}

	/**
	 * @param plugins the folder for the user's plug-ins
	 * @param kept the folder that the kept files of all plug-ins are in; null if there is none
	 * @return the key of the sentence that says where a folder is, if no window can show it (#4558)
	 */
	static String notOpenedKey(File folder, File plugins, File kept) {
		Path path = folder.toPath().toAbsolutePath().normalize();
		if (kept != null && path.startsWith(kept.toPath().toAbsolutePath().normalize())) {
			return "keptNotOpened";
		}
		return path.equals(plugins.toPath().toAbsolutePath().normalize()) ? "folderNotOpened" : "otherFolderNotOpened";
	}

	/** @return what a question shows above its buttons */
	static JComponent getText(Question question) {
		FlowText text = new FlowText().add(question.title, 14, true, palette -> palette.text(), 0);
		text.newLine();
		text.add(question.text, 13, false, palette -> palette.text(), 0);
		int width = PluginSizes.px(420);
		text.setPreferredSize(new Dimension(width, text.getHeightFor(width)));
		return text;
	}
}
