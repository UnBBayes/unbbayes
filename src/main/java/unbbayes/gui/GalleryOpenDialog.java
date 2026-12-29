package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.ListCellRenderer;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import unbbayes.gallery.GalleryCatalogue;
import unbbayes.gallery.GalleryEntry;
import unbbayes.gallery.GalleryException;
import unbbayes.gallery.GalleryFetcher;

/**
 * File &gt; Open from Gallery (issue #1801): lists the catalogue's models with their licence and credit, downloads the
 * chosen one from its source on this computer, checks its pinned SHA-256 and hands the file to {@code opener}. The licence
 * and the source are on screen before any download starts. A catalogue entry is always pinned (the catalogue refuses an
 * entry without a pin); a URL typed by the user is not, and the dialog says so.
 */
public class GalleryOpenDialog extends JDialog {

	private static final long serialVersionUID = 1L;

	private final ResourceBundle resource = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());

	private final GalleryCatalogue catalogue;
	private final GalleryFetcher fetcher;
	private final Consumer<File> opener;

	private final DefaultListModel<GalleryEntry> listModel = new DefaultListModel<GalleryEntry>();
	private final JList<GalleryEntry> list = new JList<GalleryEntry>(listModel);
	private final JTextField search = new JTextField();
	/** Stands in the list's place when the search finds nothing. */
	private final JLabel noModel = new JLabel("", javax.swing.SwingConstants.CENTER);
	private final java.awt.CardLayout listCards = new java.awt.CardLayout();
	private final JPanel listArea = new JPanel(listCards);
	private final JTextPane details = new JTextPane();
	private final JRadioButton modelRadio, urlRadio;
	private final JTextField urlField = new JTextField();
	private final JLabel urlWarning = new JLabel();
	private final JLabel status = new JLabel(" ");
	private final JProgressBar progress = new JProgressBar();
	private final JButton openButton, cancelButton;
	private SwingWorker<File, Long> worker;
	/** True once the user closed or cancelled: a download that finishes later must not open the model. */
	private volatile boolean closed;

	/**
	 * @param owner the main window
	 * @param catalogue the models to list
	 * @param fetcher downloads and checks
	 * @param opener receives the checked network file (the main window opens it with its usual module)
	 */
	public GalleryOpenDialog(Frame owner, GalleryCatalogue catalogue, GalleryFetcher fetcher, Consumer<File> opener) {
		super(owner, true);
		this.catalogue = catalogue;
		this.fetcher = fetcher;
		this.opener = opener;
		setTitle(resource.getString("galleryTitle"));
		openButton = new JButton(resource.getString("galleryOpen"));
		cancelButton = new JButton(resource.getString("galleryCancel"));
		modelRadio = new JRadioButton(resource.getString("galleryAModel"), true);
		urlRadio = new JRadioButton(resource.getString("galleryAUrl"));
		build();
		fill("");
		updateState();
		setSize(720, 520);
		setMinimumSize(new Dimension(560, 420));
		setLocationRelativeTo(owner);
	}

	private void build() {
		search.putClientProperty("JTextField.placeholderText", resource.getString("gallerySearch"));
		search.getAccessibleContext().setAccessibleName(resource.getString("gallerySearch"));
		search.getDocument().addDocumentListener(new DocumentListener() {
			public void insertUpdate(DocumentEvent e) { fill(search.getText()); }
			public void removeUpdate(DocumentEvent e) { fill(search.getText()); }
			public void changedUpdate(DocumentEvent e) { fill(search.getText()); }
		});
		list.setCellRenderer(new ListCellRenderer<GalleryEntry>() {
			private final javax.swing.DefaultListCellRenderer base = new javax.swing.DefaultListCellRenderer();
			public Component getListCellRendererComponent(JList<? extends GalleryEntry> l, GalleryEntry e, int i, boolean sel,
					boolean focus) {
				JLabel label = (JLabel) base.getListCellRendererComponent(l, e, i, sel, focus);
				// name, node count and a licence mark; the mark is never the only cue (the full licence is in the panel)
				label.setText(row(e, e.getTitle()));
				label.setToolTipText(null);
				int room = l.getParent() == null || l.getParent().getWidth() == 0 ? Integer.MAX_VALUE : l.getParent().getWidth();
				for (int end = e.getTitle().length() - 1; end > 0 && label.getPreferredSize().width > room; end--) {
					label.setText(row(e, e.getTitle().substring(0, end).trim() + "…"));
					label.setToolTipText(e.getTitle());
				}
				label.getAccessibleContext().setAccessibleName(e.getTitle() + ", " + e.getNodes() + " nodes, " + e.getLicence());
				return label;
			}
		});
		list.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
		list.addListSelectionListener(e -> {
			openButton.setText(resource.getString("galleryOpen")); // a new choice: back from "Try again"
			showDetails(list.getSelectedValue());
			updateState();
		});
		details.setEditable(false);
		details.setContentType("text/html");
		JScrollPane listPane = new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
				JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		noModel.setBorder(listPane.getBorder()); // the same frame, so the window keeps its shape
		// as wide as the longest row, up to 320 pixels; a name that doesn't fit then is shortened, with a tooltip
		int longest = 0;
		for (GalleryEntry e : catalogue.getEntries()) {
			longest = Math.max(longest, list.getCellRenderer().getListCellRendererComponent(list, e, 0, false, false)
					.getPreferredSize().width);
		}
		int width = longest + listPane.getVerticalScrollBar().getPreferredSize().width + listPane.getInsets().left
				+ listPane.getInsets().right + 4;
		listArea.setPreferredSize(new Dimension(Math.max(260, Math.min(320, width)), 260));
		listArea.add(listPane, "list");
		listArea.add(noModel, "none");
		JPanel top = new JPanel(new BorderLayout(6, 6));
		top.add(search, BorderLayout.NORTH);
		top.add(listArea, BorderLayout.CENTER);
		JPanel center = new JPanel(new BorderLayout(8, 8));
		center.add(top, BorderLayout.WEST);
		center.add(new JScrollPane(details), BorderLayout.CENTER);

		ButtonGroup group = new ButtonGroup();
		group.add(modelRadio);
		group.add(urlRadio);
		modelRadio.addActionListener(e -> updateState());
		urlRadio.addActionListener(e -> updateState());
		urlField.getAccessibleContext().setAccessibleName(resource.getString("galleryAUrl"));
		urlField.getDocument().addDocumentListener(new DocumentListener() {
			public void insertUpdate(DocumentEvent e) { urlChanged(); }
			public void removeUpdate(DocumentEvent e) { urlChanged(); }
			public void changedUpdate(DocumentEvent e) { urlChanged(); }
		});
		urlWarning.setText(resource.getString("galleryUrlWarning"));
		urlWarning.setForeground(javax.swing.UIManager.getColor("Label.disabledForeground"));
		JPanel choice = new JPanel(new BorderLayout(6, 2));
		JPanel radios = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		radios.add(modelRadio);
		radios.add(urlRadio);
		choice.add(radios, BorderLayout.NORTH);
		choice.add(urlField, BorderLayout.CENTER);
		choice.add(urlWarning, BorderLayout.SOUTH);

		progress.setVisible(false);
		JPanel strip = new JPanel(new BorderLayout(4, 2));
		strip.add(status, BorderLayout.NORTH);
		strip.add(progress, BorderLayout.SOUTH);

		JLabel note = new JLabel(resource.getString("galleryDownloadNote"));
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		buttons.add(cancelButton);
		buttons.add(openButton);
		JPanel bottom = new JPanel(new BorderLayout(4, 4));
		JPanel above = new JPanel(new BorderLayout(4, 4));
		above.add(choice, BorderLayout.NORTH);
		above.add(strip, BorderLayout.SOUTH);
		bottom.add(above, BorderLayout.NORTH);
		JPanel foot = new JPanel(new BorderLayout());
		foot.add(note, BorderLayout.WEST);
		foot.add(buttons, BorderLayout.EAST);
		bottom.add(foot, BorderLayout.SOUTH);

		JPanel root = new JPanel(new BorderLayout(8, 8));
		root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		root.add(center, BorderLayout.CENTER);
		root.add(bottom, BorderLayout.SOUTH);
		setContentPane(root);

		openButton.addActionListener(e -> start());
		cancelButton.addActionListener(e -> cancel());
		setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
		addWindowListener(new java.awt.event.WindowAdapter() {
			@Override
			public void windowClosing(java.awt.event.WindowEvent e) {
				close();
			}
		});
		getRootPane().setDefaultButton(openButton);
		getRootPane().registerKeyboardAction(e -> cancel(), javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
				javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
	}

	/**
	 * @return the entries whose name, id, authors, line on what it is about or decisions contain the query, ignoring case
	 *         and accents; all of them for an empty query.
	 */
	static List<GalleryEntry> filter(List<GalleryEntry> entries, String query, ResourceBundle resource) {
		String q = plain(query).trim();
		String language = resource.getLocale().getLanguage();
		List<GalleryEntry> out = new ArrayList<GalleryEntry>();
		for (GalleryEntry e : entries) {
			StringBuilder text = new StringBuilder(e.getTitle()).append('\n').append(e.getId());
			for (String part : new String[] { e.getOriginalTitle(), e.getAuthors(), e.getAbout(language) }) {
				if (part != null) {
					text.append('\n').append(part);
				}
			}
			if (e.getDecisions() > 0) { // both words, so that "decisions" also finds a model with one
				text.append('\n').append(resource.getString("galleryOneDecision")).append('\n')
						.append(resource.getString("galleryDecisions"));
			}
			if (q.isEmpty() || plain(text.toString()).contains(q)) {
				out.add(e);
			}
		}
		return out;
	}

	/** @return the text in lower case, without accents. */
	private static String plain(String s) {
		return s == null ? "" : java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
				.toLowerCase(Locale.ROOT);
	}

	private void fill(String query) {
		GalleryEntry selected = list.getSelectedValue();
		listModel.clear();
		for (GalleryEntry e : filter(catalogue.getEntries(), query, resource)) {
			listModel.addElement(e);
		}
		noModel.setText(listModel.isEmpty() ? "<html><div style='width:180px;text-align:center'>"
				+ esc(resource.getString("galleryNoModel").replace("{0}", query.trim())) + "</div></html>" : "");
		listCards.show(listArea, listModel.isEmpty() ? "none" : "list");
		if (selected != null && listModel.contains(selected)) {
			list.setSelectedValue(selected, true);
		} else if (!listModel.isEmpty()) {
			list.setSelectedIndex(0);
		}
	}

	private static String row(GalleryEntry e, String name) {
		return name + "   " + e.getNodes() + "   " + licenceMark(e);
	}

	private static String licenceMark(GalleryEntry e) {
		String l = e.getLicence() == null ? "" : e.getLicence();
		if (l.contains("LGPL")) {
			return "LGPL";
		}
		if (l.startsWith("CC BY")) {
			return "CC BY";
		}
		return l.contains("permitted") ? "✓" : "—";
	}

	private static String esc(String s) {
		return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	/** Shows the licence and the credit of the entry: this is on screen before any download. */
	private void showDetails(GalleryEntry e) {
		details.setText(detailsHtml(e, resource));
		details.setCaretPosition(0);
	}

	/**
	 * @return the HTML of the details panel for an entry: credit, source and licence. Static so that a headless test can check
	 *         that all of it is there before any download.
	 */
	static String detailsHtml(GalleryEntry e, ResourceBundle resource) {
		if (e == null) {
			return "";
		}
		StringBuilder h = new StringBuilder("<html><body style='font-family:sans-serif'>");
		h.append("<h3>").append(esc(e.getTitle())).append("</h3>");
		String language = resource.getLocale().getLanguage();
		if (e.getAbout(language) != null) {
			h.append("<p>").append(esc(e.getAbout(language))).append("</p>");
		}
		h.append("<p>").append(esc(MessageFormat.format(resource.getString("galleryNodesArcs"), e.getNodes(), e.getArcs())));
		if (e.getDecisions() > 0) {
			h.append(" - ").append(esc(MessageFormat.format(
					resource.getString(e.getDecisions() == 1 ? "galleryOneDecision" : "galleryDecisions"), e.getDecisions())));
		}
		h.append("</p>");
		if (e.getNote(language) != null) {
			h.append("<p><b>").append(esc(resource.getString("galleryNote"))).append("</b> ").append(esc(e.getNote(language))).append("</p>");
		}
		if (e.getModelBy() != null) {
			h.append("<p><b>").append(esc(resource.getString("galleryModelBy"))).append("</b> ").append(esc(e.getModelBy())).append("</p>");
		}
		if (e.getOriginalTitle() != null) {
			h.append("<p><b>").append(esc(resource.getString("galleryOriginalTitle"))).append("</b> ")
					.append(esc(e.getOriginalTitle())).append("</p>");
		}
		if (e.getCitation() != null || e.getDoi() != null) {
			h.append("<p>").append(esc(e.getCitation()));
			if (e.getDoi() != null) {
				h.append(" doi:").append(esc(e.getDoi()));
			}
			h.append("</p>");
		}
		h.append("<p><b>").append(esc(resource.getString("gallerySource"))).append("</b> ").append(esc(e.getSource())).append("<br>")
				// of our converted copy: the authors' page, and that the file comes from us
				.append(esc(e.getChanges() == null ? e.getUrl() : e.getSourcePage()));
		if (e.getChanges() != null) {
			h.append("<br>").append(esc(resource.getString("galleryConverted")));
		}
		h.append("</p>");
		h.append("<p><b>").append(esc(resource.getString("galleryLicence"))).append("</b><br>")
				.append(esc(resource.getString("galleryLicenceFiles"))).append(": ").append(esc(e.getLicence()));
		if (e.getLicenceEvidence() != null) {
			h.append(" (").append(esc(e.getLicenceEvidence())).append(")");
		}
		if (e.getLicencePages() != null) {
			h.append("<br>").append(esc(resource.getString("galleryLicencePages"))).append(": ").append(esc(e.getLicencePages()));
		}
		h.append("</p>");
		if (e.getChanges() != null) {
			h.append("<p><b>").append(esc(resource.getString("galleryChanges"))).append("</b> ").append(esc(e.getChanges())).append("</p>");
		}
		if (e.getTerms() != null) {
			h.append("<p>").append(esc(e.getTerms())).append("</p>");
		}
		return h.append("</body></html>").toString();
	}


	private void urlChanged() {
		openButton.setText(resource.getString("galleryOpen"));
		updateState();
	}

	private void updateState() {
		boolean url = urlRadio.isSelected();
		urlField.setEnabled(url);
		urlWarning.setVisible(url);
		list.setEnabled(!url);
		search.setEnabled(!url);
		boolean busy = worker != null && !worker.isDone();
		openButton.setEnabled(!busy && (url ? !urlField.getText().trim().isEmpty() : list.getSelectedValue() != null));
	}

	/** @return the message for a failure, in the user's language; our converted copies don't come from "the source". */
	String messageFor(IOException e, GalleryEntry entry) {
		boolean copy = entry.getChanges() != null;
		if (e instanceof GalleryException) {
			switch (((GalleryException) e).getKind()) {
			case OFFLINE: return resource.getString("galleryErrOffline");
			case SOURCE_DOWN: return resource.getString(copy ? "galleryErrCopyDown" : "galleryErrSourceDown");
			case GONE: return resource.getString("galleryErrGone");
			case CHECKSUM_MISMATCH: return resource.getString(copy ? "galleryErrCopyChecksum" : "galleryErrChecksum");
			case TOO_LARGE: return resource.getString("galleryErrTooLarge");
			case BAD_ADDRESS: return resource.getString("galleryErrBadAddress");
			case UNREADABLE: return resource.getString("galleryErrUnreadable");
			case CANCELLED: return " ";
			}
		}
		return MessageFormat.format(resource.getString("galleryErrOther"), e.getMessage());
	}

	private void start() {
		final GalleryEntry entry;
		if (urlRadio.isSelected()) {
			String u = urlField.getText().trim();
			// a typed address has no pin: the dialog has said so, and the fetcher does not check it
			entry = new GalleryEntry("url", targetName(u), u, null, 0, 0, null, null, null, null, null, null, null, null, null);
		} else {
			entry = list.getSelectedValue();
			if (entry == null || entry.getSha256() == null) {
				return; // a catalogue entry is always pinned; an unpinned one never reaches the fetcher
			}
		}
		progress.setVisible(true);
		progress.setIndeterminate(true);
		status.setText(MessageFormat.format(resource.getString("galleryDownloading"), entry.getTitle()));
		worker = new SwingWorker<File, Long>() {
			@Override
			protected File doInBackground() throws Exception {
				File dir = java.nio.file.Files.createTempDirectory("unbbayes-gallery").toFile();
				dir.deleteOnExit();
				String file = entry.getId().equals("url") ? targetName(entry.getUrl()) : entry.getId() + ".net";
				File target = new File(dir, file);
				target.deleteOnExit();
				return fetcher.fetch(entry, target, (read, total) -> !isCancelled());
			}

			@Override
			protected void done() {
				progress.setVisible(false);
				if (closed) {
					return; // the user closed or cancelled while it downloaded: nothing is opened
				}
				try {
					File f = get();
					closed = true;
					setVisible(false);
					dispose();
					opener.accept(f);
				} catch (java.util.concurrent.CancellationException e) {
					status.setText(" ");
				} catch (java.util.concurrent.ExecutionException e) {
					Throwable c = e.getCause();
					status.setText("<html><body style='width:620px'>" + esc(c instanceof IOException ? messageFor((IOException) c, entry) : String.valueOf(c)));
					openButton.setText(resource.getString("galleryTryAgain"));
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
				updateState();
			}
		};
		updateState();
		worker.execute();
	}

	/** Cancel button and Esc: stops a running download, else closes. */
	private void cancel() {
		if (worker != null && !worker.isDone()) {
			worker.cancel(true);
			return;
		}
		close();
	}

	/** The close box: stops any download and closes; whatever finishes later is not opened. */
	private void close() {
		closed = true;
		if (worker != null && !worker.isDone()) {
			worker.cancel(true);
		}
		setVisible(false);
		dispose();
	}

	/** @return the file name for a typed URL: its last path segment minus .gz, made safe; "model.net" if nothing usable is left. */
	static String targetName(String url) {
		String path = url;
		int cut = path.indexOf('?') >= 0 ? path.indexOf('?') : path.length();
		if (path.indexOf('#') >= 0) {
			cut = Math.min(cut, path.indexOf('#'));
		}
		path = path.substring(0, cut);
		String name = path.substring(path.lastIndexOf('/') + 1);
		if (url.toLowerCase(Locale.ROOT).endsWith(".gz") && name.toLowerCase(Locale.ROOT).endsWith(".gz")) { // the fetcher unpacks only these
			name = name.substring(0, name.length() - 3);
		}
		name = name.replaceAll("[^A-Za-z0-9._-]", "_");
		return name.isEmpty() || name.equals(".") || name.equals("..") ? "model.net" : name;
	}

	/** Test hook: the close box. */
	void closeBox() {
		close();
	}

	/** Test hook: the selected entry. */
	GalleryEntry selected() {
		return list.getSelectedValue();
	}

	/** Test hook: types into the search field. */
	void searchFor(String query) {
		search.setText(query);
	}

	/** Test hook: what stands in the list's place when nothing was found; empty otherwise. */
	String noModelText() {
		return noModel.getText();
	}

	/** Test hook: the texts of the list's rows as they are drawn. */
	List<String> rows() {
		List<String> out = new ArrayList<String>();
		for (int i = 0; i < listModel.size(); i++) {
			out.add(((JLabel) list.getCellRenderer().getListCellRendererComponent(list, listModel.get(i), i, false, false)).getText());
		}
		return out;
	}

	/** Test hook: presses Open. */
	void clickOpen() {
		openButton.doClick();
	}

	/** Test hook: the status line. */
	String statusText() {
		return status.getText();
	}

	/** Test hook: true while a download runs. */
	boolean busy() {
		return worker != null && !worker.isDone();
	}

	/** Test hook: the text of the details panel. */
	String detailsText() {
		return details.getText();
	}

	/** Shows the dialog on the event thread. */
	public static void show(Frame owner, Consumer<File> opener) {
		SwingUtilities.invokeLater(() -> {
			try {
				new GalleryOpenDialog(owner, GalleryCatalogue.load(), new GalleryFetcher(), opener).setVisible(true);
			} catch (IOException e) {
				javax.swing.JOptionPane.showMessageDialog(owner, e.getMessage(), "UnBBayes", javax.swing.JOptionPane.ERROR_MESSAGE);
			}
		});
	}
}
