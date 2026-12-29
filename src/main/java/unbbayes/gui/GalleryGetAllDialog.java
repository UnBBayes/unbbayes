package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import unbbayes.gallery.GalleryBulkDownloader;
import unbbayes.gallery.GalleryBulkDownloader.Result;
import unbbayes.gallery.GalleryBulkDownloader.State;
import unbbayes.gallery.GalleryCatalogue;
import unbbayes.gallery.GalleryEntry;
import unbbayes.gallery.GalleryFetcher;

/**
 * File &gt; Get All Gallery Models (issue #1801): one row per model with its state (waiting, working, saved, up to date,
 * skipped with the reason), a folder to choose, Cancel that stops after the current model and keeps what is done, and a
 * summary with Open folder and Copy report. The states are text plus a glyph, never colour alone.
 */
public class GalleryGetAllDialog extends JDialog {

	private static final long serialVersionUID = 1L;

	private final ResourceBundle resource = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
	private final GalleryCatalogue catalogue;
	private final GalleryFetcher fetcher;
	private final List<String> rows = new ArrayList<String>();
	private final DefaultListModel<String> model = new DefaultListModel<String>();
	private final JTextField folder = new JTextField();
	private final JLabel summary = new JLabel(" ");
	private final JButton download, change, close, openFolder, copyReport;
	private volatile boolean cancelRequested;
	private SwingWorker<List<Result>, Object[]> worker;
	private final List<String> report = new ArrayList<String>();

	/** @return the folder the models go to unless the user chooses another: {@code ~/.unbbayes/examples/gallery}. */
	public static File defaultFolder() {
		return new File(new File(new File(System.getProperty("user.home"), ".unbbayes"), "examples"), "gallery");
	}

	public GalleryGetAllDialog(Frame owner, GalleryCatalogue catalogue, GalleryFetcher fetcher, File startFolder) {
		super(owner, true);
		this.catalogue = catalogue;
		this.fetcher = fetcher;
		setTitle(resource.getString("galleryAllTitle"));
		folder.setText(startFolder.getPath());
		change = new JButton(resource.getString("galleryAllChange"));
		download = new JButton(resource.getString("galleryAllDownload"));
		close = new JButton(resource.getString("galleryAllClose"));
		openFolder = new JButton(resource.getString("galleryAllOpenFolder"));
		copyReport = new JButton(resource.getString("galleryAllCopyReport"));
		openFolder.setVisible(false);
		copyReport.setVisible(false);
		for (GalleryEntry e : catalogue.getEntries()) {
			model.addElement(rowText(e, "·", resource.getString("galleryAllWaiting")));
		}
		// a wrapping text area, not an HTML label: a label's width is not honoured until it is shown, and the text was cut
		javax.swing.JTextArea intro = new javax.swing.JTextArea(MessageFormat.format(resource.getString("galleryAllIntro"),
				catalogue.getEntries().size()));
		intro.setEditable(false);
		intro.setLineWrap(true);
		intro.setWrapStyleWord(true);
		intro.setOpaque(false);
		intro.setFocusable(false);
		intro.setBorder(null);
		intro.setFont(new JLabel().getFont());
		// the height of the text at the dialog's width (a wrapping area reports one line until it has a width)
		intro.setSize(new java.awt.Dimension(600, Short.MAX_VALUE));
		intro.setPreferredSize(new java.awt.Dimension(600, intro.getPreferredSize().height));
		JPanel top = new JPanel(new BorderLayout(6, 6));
		top.add(intro, BorderLayout.NORTH);
		JPanel f = new JPanel(new BorderLayout(6, 0));
		f.add(new JLabel(resource.getString("galleryAllFolder")), BorderLayout.WEST);
		f.add(folder, BorderLayout.CENTER);
		f.add(change, BorderLayout.EAST);
		top.add(f, BorderLayout.SOUTH);
		JList<String> list = new JList<String>(model);
		list.getAccessibleContext().setAccessibleName(resource.getString("galleryAllTitle"));
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		buttons.add(openFolder);
		buttons.add(copyReport);
		buttons.add(download);
		buttons.add(close);
		JPanel bottom = new JPanel(new BorderLayout());
		bottom.add(summary, BorderLayout.NORTH);
		bottom.add(buttons, BorderLayout.SOUTH);
		JPanel root = new JPanel(new BorderLayout(8, 8));
		root.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		root.add(top, BorderLayout.NORTH);
		root.add(new JScrollPane(list), BorderLayout.CENTER);
		root.add(bottom, BorderLayout.SOUTH);
		setContentPane(root);
		change.addActionListener(e -> chooseFolder());
		download.addActionListener(e -> start());
		close.addActionListener(e -> closeOrCancel());
		openFolder.addActionListener(e -> openFolder());
		copyReport.addActionListener(e -> java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
				.setContents(new java.awt.datatransfer.StringSelection(String.join("\n", report)), null));
		setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
		addWindowListener(new java.awt.event.WindowAdapter() {
			@Override
			public void windowClosing(java.awt.event.WindowEvent e) {
				closeOrCancel();
			}
		});
		getRootPane().setDefaultButton(download);
		setSize(640, 480);
		setLocationRelativeTo(owner);
	}

	private static String rowText(GalleryEntry e, String glyph, String state) {
		return glyph + " " + e.getTitle() + " — " + state;
	}

	/** @return the state text of a result, in the user's language (also used by the report). */
	String describe(Result r) {
		switch (r.getState()) {
		case SAVED: return resource.getString("galleryAllSaved");
		case UP_TO_DATE: return resource.getString("galleryAllUpToDate");
		case NOT_STARTED: return resource.getString("galleryAllNotStarted");
		default: return MessageFormat.format(resource.getString("galleryAllSkipped"),
				r.getKind() == unbbayes.gallery.GalleryException.Kind.GONE ? resource.getString("galleryErrGone") : r.getReason());
		}
	}

	private void chooseFolder() {
		JFileChooser c = new JFileChooser(folder.getText());
		c.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		if (c.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
			folder.setText(c.getSelectedFile().getPath());
		}
	}

	private void start() {
		final File target = new File(folder.getText().trim());
		cancelRequested = false;
		download.setEnabled(false);
		change.setEnabled(false);
		folder.setEnabled(false);
		close.setText(resource.getString("galleryCancel"));
		final List<GalleryEntry> entries = catalogue.getEntries();
		worker = new SwingWorker<List<Result>, Object[]>() {
			@Override
			protected List<Result> doInBackground() {
				return new GalleryBulkDownloader(fetcher).downloadAll(entries, target, new GalleryBulkDownloader.Listener() {
					public void started(GalleryEntry e) {
						publish(new Object[] { e, null });
					}
					public void finished(Result r) {
						publish(new Object[] { r.getEntry(), r });
					}
					public boolean cancelled() {
						return cancelRequested;
					}
				});
			}

			@Override
			protected void process(List<Object[]> chunks) {
				for (Object[] c : chunks) {
					int i = entries.indexOf(c[0]);
					Result r = (Result) c[1];
					model.set(i, r == null ? rowText(entries.get(i), "⟳", resource.getString("galleryAllWorking"))
							: rowText(entries.get(i), glyph(r), describe(r)));
				}
			}

			@Override
			protected void done() {
				try {
					finish(get());
				} catch (Exception e) {
					summary.setText(String.valueOf(e));
				}
			}
		};
		worker.execute();
	}

	private static String glyph(Result r) {
		return r.getState() == State.SKIPPED ? "✕" : r.getState() == State.NOT_STARTED ? "·" : "✓";
	}

	private void finish(List<Result> results) {
		int saved = 0, skipped = 0;
		report.clear();
		for (Result r : results) {
			if (r.getState() == State.SAVED || r.getState() == State.UP_TO_DATE) {
				saved++;
			} else if (r.getState() == State.SKIPPED) {
				skipped++;
			}
			report.add(r.getEntry().getId() + ": " + r.getState() + (r.getReason() == null ? "" : " - " + r.getReason()));
			int i = catalogue.getEntries().indexOf(r.getEntry());
			model.set(i, rowText(r.getEntry(), glyph(r), describe(r)));
		}
		summary.setText(MessageFormat.format(resource.getString("galleryAllSummary"), saved, results.size(), skipped)
				+ (cancelRequested ? resource.getString("galleryAllCancelled") : ""));
		openFolder.setVisible(true);
		copyReport.setVisible(skipped > 0 || cancelRequested);
		close.setText(resource.getString("galleryAllClose"));
		download.setEnabled(true);
		change.setEnabled(true);
		folder.setEnabled(true);
	}

	private void closeOrCancel() {
		if (worker != null && !worker.isDone()) {
			cancelRequested = true; // stops after the current model and keeps what is done
			return;
		}
		setVisible(false);
		dispose();
	}

	private void openFolder() {
		try {
			if (java.awt.Desktop.isDesktopSupported()) {
				java.awt.Desktop.getDesktop().open(new File(folder.getText().trim()));
			}
		} catch (IOException | RuntimeException e) {
			summary.setText(e.getMessage());
		}
	}

	/** Test hook: the rows as shown. */
	List<String> rowsShown() {
		List<String> out = new ArrayList<String>();
		for (int i = 0; i < model.size(); i++) {
			out.add(model.get(i));
		}
		return out;
	}

	/** Test hook: presses Download. */
	void clickDownload() {
		download.doClick();
	}

	/** Test hook: presses Close or Cancel. */
	void clickClose() {
		close.doClick();
	}

	/** Test hook: true while a run is going. */
	boolean busy() {
		return worker != null && !worker.isDone();
	}

	/** Test hook: the summary line. */
	String summaryText() {
		return summary.getText();
	}

	/** Shows the dialog on the event thread. */
	public static void show(Frame owner) {
		SwingUtilities.invokeLater(() -> {
			try {
				new GalleryGetAllDialog(owner, GalleryCatalogue.load(), new GalleryFetcher(), defaultFolder()).setVisible(true);
			} catch (IOException e) {
				javax.swing.JOptionPane.showMessageDialog(owner, e.getMessage(), "UnBBayes", javax.swing.JOptionPane.ERROR_MESSAGE);
			}
		});
	}
}
