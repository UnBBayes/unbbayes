package unbbayes.gui.mebn.editor;

import java.awt.BorderLayout;
import java.awt.EventQueue;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.Locale;

import javax.swing.JInternalFrame;
import javax.swing.event.InternalFrameAdapter;
import javax.swing.event.InternalFrameEvent;

import org.java.plugin.registry.PluginDescriptor;

import unbbayes.gui.PageWindow;
import unbbayes.gui.StartPage;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.controller.mebn.IMEBNMediator;
import unbbayes.gui.mebn.EditorChoice;
import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.gui.mebn.extension.MEBNWindowBuilder;
import unbbayes.gui.util.DocsBrowser;
import unbbayes.io.BaseIO;
import unbbayes.prs.Graph;
import unbbayes.util.Debug;
import unbbayes.util.DocsLinks;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.UnBBayesModule;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * The page <i>New MTheory</i>: what MEBN's entry in <i>New</i> shows (#4747, <i>A new model</i> in
 * {@code docs/design/mebn-editor-2.md}). It adds the first MFrag of a new model, opens a file, links to two pages to learn
 * from and offers MEBN's examples. It is a page and not a model: it isn't saved, and there is one of it.
 * <p>
 * It is also what MEBN's entry opens a file with: {@link #openFile(File)} gives the window of a model.
 */
class NewModelPage extends UnBBayesModule implements PageWindow {

	private static final long serialVersionUID = 1L;

	/** The plug-in whose folder has the examples. */
	private static final String EXAMPLES_OF = "unbbayes.prs.mebn";

	private final transient Words words = new Words();
	private final transient UnBBayesPluginContextHolder holder = UnBBayesPluginContextHolder.newInstance();
	private StartPage page;
	/** Whether the main card has had the keys: after that the window keeps them where they were. */
	private boolean focused;

	NewModelPage() {
		super("");
		setTitle(words.get("newPageTitle"));
		setLayout(new BorderLayout());
		setResizable(true);
		setClosable(true);
		setMaximizable(true);
		setIconifiable(true);
		setDefaultCloseOperation(JInternalFrame.DISPOSE_ON_CLOSE);
		addInternalFrameListener(new InternalFrameAdapter() {
			@Override
			public void internalFrameActivated(InternalFrameEvent e) {
				focusOnce();
			}
		});
	}

	/** The page is made here, because it needs the main window. A module that only asks for file formats never has one. */
	@Override
	public void setUnbbayesFrame(UnBBayesFrame frame) {
		super.setUnbbayesFrame(frame);
		if (page == null && frame != null) {
			page = new StartPage(getTitle(),
					Arrays.asList(
							new StartPage.Choice("file-plus", words.get("emptyAdd"), words.get("newPageAddLine"), this::addMFrag),
							new StartPage.Choice("folder-open", words.get("newPageOpen"), words.get("newPageOpenLine"),
									frame::chooseFileToOpen)),
					Arrays.asList(
							new StartPage.LearnLink(words.get("newPageStarter"), () -> browse(starter(language()))),
							new StartPage.LearnLink(words.get("newPageTutorial"), () -> browse(guide(false, language()))),
							new StartPage.LearnLink(words.get("newPageNumbers"), () -> browse(guide(true, language())))),
					examples(), frame);
			add(page, BorderLayout.CENTER);
			revalidate();
			// the main window selects the frame as it adds it, before there is a page to activate
			if (isSelected()) {
				focusOnce();
			}
		}
	}

	/** Gives the keys to <i>Add an MFrag</i> the first time the page is in front. */
	private void focusOnce() {
		if (page != null && !focused) {
			focused = true;
			EventQueue.invokeLater(page::focusFirst);
		}
	}

	/** @return MEBN's examples folder, which may not exist */
	private File examples() {
		try {
			PluginDescriptor mebn = holder.getPluginManager().getRegistry().getPluginDescriptor(EXAMPLES_OF);
			// plugin.xml is at the top of the plug-in's folder
			return new File(new File(mebn.getLocation().toURI()).getParentFile(), "examples");
		} catch (Exception e) { // no registry, as in a test: the page offers the gallery
			Debug.println(getClass(), "Could not find the examples of " + EXAMPLES_OF, e);
			return new File("examples", EXAMPLES_OF);
		}
	}

	/** Makes a new model with its first MFrag, in a window beside this page, in the editor the user has chosen by now. */
	private void addMFrag() {
		if (EditorChoice.isClassic()) {
			MEBNNetworkWindow classic = (MEBNNetworkWindow) new MEBNWindowBuilder().buildUnBBayesModule();
			getUnbbayesFrame().addWindow(classic);
			classic.setVisible(true);
			((IMEBNMediator) classic.getController()).insertDomainMFrag();
			return;
		}
		MEBNEditorWindow window = new MEBNEditorWindow();
		getUnbbayesFrame().addWindow(window);
		window.setVisible(true);
		window.getEditor().addMFrag();
	}

	private static Locale language() {
		return ResourceController.newInstance().getDefaultLocale();
	}

	/**
	 * @param numbers whether the guide about numbers, and not the first question
	 * @return the address of the guide in the program's language
	 */
	static URI guide(boolean numbers, Locale locale) {
		boolean portuguese = "pt".equals(locale.getLanguage());
		return URI.create(DocsLinks.base() + (numbers ? portuguese ? "pt/mebn-numeros/" : "user-guide/mebn-numbers/"
				: portuguese ? "pt/mebn/" : "tutorials/mebn/"));
	}

	/** @return the address of the tutorial of this editor, in the program's language */
	static URI starter(Locale locale) {
		return URI.create(DocsLinks.base() + ("pt".equals(locale.getLanguage()) ? "pt/mebn-editor/" : "tutorials/mebn-editor/"));
	}

	private void browse(URI address) {
		DocsBrowser.open(this, address, DocsBrowser.DESKTOP, DocsBrowser.DIALOG);
	}

	/** @return the window of the file's model; this page is disposed of, as a window that hasn't been added */
	@Override
	public UnBBayesModule openFile(File file) throws IOException {
		MEBNEditorWindow window = new MEBNEditorWindow();
		boolean opened = false;
		try {
			UnBBayesModule made = window.openFile(file);
			opened = true;
			return made;
		} finally {
			if (!opened) {
				window.dispose();
			}
			if (page == null) {
				dispose();
			}
		}
	}

	/** The formats of a model, for the file chooser. */
	@Override
	public BaseIO getIO() {
		return new ModelFormats(write -> write.run(), holder);
	}

	@Override
	public Graph getPersistingGraph() {
		return null;
	}

	@Override
	public String getModuleName() {
		return words.get("moduleName");
	}
}
