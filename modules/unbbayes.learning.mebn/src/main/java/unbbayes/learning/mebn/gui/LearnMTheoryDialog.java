package unbbayes.learning.mebn.gui;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.net.URI;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.event.HyperlinkEvent;
import javax.swing.event.HyperlinkListener;
import javax.swing.filechooser.FileNameExtensionFilter;

import unbbayes.gui.UnBBayesFrame;

/**
 * The "Learn MTheory from data..." dialog (#2582): asks for the original MTheory, the number of individuals, the
 * seed, the run folder and the mebn-learning program; runs {@code mebn-learning e2e} with the output streamed into
 * the dialog and a Cancel button that ends the process tree; then shows both MTheories and the report through
 * {@link ResultsView}. Labelled preview (Uber TL's condition 1).
 */
public class LearnMTheoryDialog extends JDialog {

	private static final long serialVersionUID = 1L;

	/** Defaults of the form. */
	static final String DEFAULT_SEED = "1";

	private final UnBBayesFrame frame;
	private final ResourceBundle resource;
	private final ProgramLocator locator;

	final JTextField mtheoryField = new JTextField(32);
	final JTextField populationField = new JTextField(32);
	final JTextField seedField = new JTextField(DEFAULT_SEED, 8);
	final JTextField outDirField = new JTextField(32);
	final JTextField programField = new JTextField(32);
	final JLabel programHint = new JLabel();
	final JTextArea log = new JTextArea(14, 72);
	final JLabel status = new JLabel(" ");
	final JButton runButton;
	final JButton cancelButton;
	final JButton closeButton;

	/** A test's or scenario's fake program; null runs the located one. */
	private List<String> programOverride;
	private PipelineRun current;
	private ResultsView results;
	private PipelineRun.Outcome lastOutcome;

	/**
	 * @param frame the UnBBayes window the results open in
	 * @param resource the plug-in's strings
	 * @param locator where mebn-learning is found
	 * @param initialMTheory the MTheory to start from (the active MEBN window's file), or null
	 */
	public LearnMTheoryDialog(UnBBayesFrame frame, ResourceBundle resource, ProgramLocator locator, File initialMTheory) {
		super(frame, resource.getString("dialogTitle"), false);
		this.frame = frame;
		this.resource = resource;
		this.locator = locator;
		runButton = new JButton(resource.getString("run"));
		cancelButton = new JButton(resource.getString("cancel"));
		closeButton = new JButton(resource.getString("close"));
		// names, so scenarios and tests find the components in-process
		mtheoryField.setName("mtheory");
		populationField.setName("population");
		seedField.setName("seed");
		outDirField.setName("outDir");
		programField.setName("program");
		log.setName("log");
		status.setName("status");
		runButton.setName("run");
		cancelButton.setName("cancel");
		closeButton.setName("close");
		setName("learnMTheoryDialog");
		if (initialMTheory != null) {
			mtheoryField.setText(initialMTheory.getAbsolutePath());
			File population = E2eRequest.defaultPopulation(initialMTheory);
			if (population != null) {
				populationField.setText(population.getAbsolutePath());
			}
			outDirField.setText(E2eRequest.defaultOutDir(initialMTheory, DEFAULT_SEED).getAbsolutePath());
		}
		String setting = locator.getSetting();
		programField.setText(setting == null ? "" : setting);
		updateProgramHint();
		buildLayout();
		pack();
		setLocationRelativeTo(frame);
	}

	private void buildLayout() {
		JPanel form = new JPanel(new GridBagLayout());
		form.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(3, 3, 3, 3);
		c.anchor = GridBagConstraints.WEST;
		int row = 0;
		c.gridx = 0;
		c.gridy = row++;
		c.gridwidth = 3;
		form.add(new JLabel(resource.getString("previewNote")), c);
		c.gridwidth = 1;
		row = addRow(form, c, row, "mtheoryLabel", mtheoryField, browseButton(mtheoryField, false, "ubf"));
		row = addRow(form, c, row, "populationLabel", populationField, browseButton(populationField, false, "json"));
		row = addRow(form, c, row, "seedLabel", seedField, null);
		row = addRow(form, c, row, "outDirLabel", outDirField, browseButton(outDirField, true, null));
		row = addRow(form, c, row, "programLabel", programField, browseButton(programField, false, null));
		c.gridx = 1;
		c.gridy = row++;
		form.add(programHint, c);

		log.setEditable(false);
		log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
		JScrollPane logPane = new JScrollPane(log);
		logPane.setBorder(BorderFactory.createTitledBorder(resource.getString("logTitle")));
		logPane.setPreferredSize(new Dimension(760, 260));

		JPanel buttons = new JPanel();
		buttons.add(runButton);
		buttons.add(cancelButton);
		buttons.add(closeButton);
		cancelButton.setEnabled(false);
		runButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				startRun();
			}
		});
		cancelButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				cancelRun();
			}
		});
		closeButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				closeDialog();
			}
		});
		// the title bar's close does what Close does: a JDialog only hides by default, which left a run going, and
		// orphaned when UnBBayes quit
		setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				closeDialog();
			}
		});

		JPanel south = new JPanel(new BorderLayout());
		status.setBorder(BorderFactory.createEmptyBorder(2, 10, 2, 10));
		south.add(status, BorderLayout.NORTH);
		south.add(buttons, BorderLayout.SOUTH);

		getContentPane().setLayout(new BorderLayout());
		getContentPane().add(form, BorderLayout.NORTH);
		getContentPane().add(logPane, BorderLayout.CENTER);
		getContentPane().add(south, BorderLayout.SOUTH);
	}

	private int addRow(JPanel form, GridBagConstraints c, int row, String key, JTextField field, JButton browse) {
		c.gridy = row;
		c.gridx = 0;
		c.fill = GridBagConstraints.NONE;
		c.weightx = 0;
		form.add(new JLabel(resource.getString(key)), c);
		c.gridx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.weightx = 1;
		form.add(field, c);
		c.fill = GridBagConstraints.NONE;
		c.weightx = 0;
		if (browse != null) {
			c.gridx = 2;
			form.add(browse, c);
		}
		return row + 1;
	}

	/** @param extension the file type to show (ubf or json), or null for any */
	private JButton browseButton(final JTextField target, final boolean directory, final String extension) {
		final boolean ubf = "ubf".equals(extension);
		JButton b = new JButton(resource.getString("browse"));
		b.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				JFileChooser chooser = new JFileChooser();
				String current = target.getText().trim();
				if (!current.isEmpty()) {
					chooser.setSelectedFile(new File(current));
				}
				if (directory) {
					chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
				}
				if (extension != null) {
					chooser.setFileFilter(new FileNameExtensionFilter(resource.getString(extension + "Filter"), extension));
				}
				if (chooser.showOpenDialog(LearnMTheoryDialog.this) == JFileChooser.APPROVE_OPTION) {
					File f = chooser.getSelectedFile();
					target.setText(f.getAbsolutePath());
					if (ubf && outDirField.getText().trim().isEmpty()) {
						outDirField.setText(E2eRequest.defaultOutDir(f, seedField.getText()).getAbsolutePath());
					}
					if (ubf && populationField.getText().trim().isEmpty()) {
						File population = E2eRequest.defaultPopulation(f);
						if (population != null) {
							populationField.setText(population.getAbsolutePath());
						}
					}
					if (target == programField) {
						updateProgramHint();
					}
				}
			}
		});
		return b;
	}

	private void updateProgramHint() {
		boolean fromPath = programField.getText().trim().isEmpty() && locator.locate() != null;
		programHint.setText(fromPath ? resource.getString("programFromPath") + " " + locator.locate() : " ");
	}

	/** Lets a test or a screenshot scenario run a fake mebn-learning (its whole command prefix). */
	void setProgramOverride(List<String> program) {
		this.programOverride = program;
	}

	/** @return how the last run ended, or null */
	PipelineRun.Outcome getLastOutcome() {
		return lastOutcome;
	}

	/** @return the windows of the last successful run, or null */
	ResultsView getResults() {
		return results;
	}

	/**
	 * Checks the form and builds the request.
	 *
	 * @param problems gets the resource keys of what is wrong
	 * @return the request, or null when a problem was found
	 */
	E2eRequest readForm(List<String> problems) {
		return E2eRequest.fromForm(mtheoryField.getText(), populationField.getText(), seedField.getText(),
				outDirField.getText(), problems);
	}

	/** @return the program to run, or null after telling the user how to install it */
	List<String> resolveProgram() {
		if (programOverride != null) {
			return programOverride;
		}
		if (locator.refuses(programField.getText())) {
			boolean device = ProgramLocator.isDevicePath(programField.getText());
			status.setText(resource.getString(device ? "problemDevicePath" : "problemNotExe"));
			return null;
		}
		locator.setSetting(programField.getText());
		File program = locator.locate();
		if (program == null) {
			showNotFound();
			return null;
		}
		return Collections.singletonList(program.getAbsolutePath());
	}

	/** Run: checks the form, finds the program and starts the background run. */
	void startRun() {
		List<String> problems = new ArrayList<String>();
		E2eRequest request = readForm(problems);
		if (request == null) {
			StringBuilder text = new StringBuilder();
			for (String key : problems) {
				text.append(resource.getString(key)).append(' ');
			}
			status.setText(text.toString().trim());
			return;
		}
		List<String> program = resolveProgram();
		if (program == null) {
			return;
		}
		final PipelineRun run = new PipelineRun(request, program);
		current = run;
		lastOutcome = null;
		log.setText("");
		log.append("$ " + join(run.argv()) + "\n");
		new RunFolders().add(LearningPaths.CHECK, request.getOutDir(), request.getMtheory().getName().replaceFirst("(?i)\\.ubf$", ""));
		status.setText(resource.getString("statusRunning"));
		runButton.setEnabled(false);
		cancelButton.setEnabled(true);
		new SwingWorker<PipelineRun.Outcome, String>() {
			@Override
			protected PipelineRun.Outcome doInBackground() {
				return run.run(new PipelineProcess.LineSink() {
					public void line(String line) {
						publish(line);
					}
				});
			}

			@Override
			protected void process(List<String> lines) {
				for (String line : lines) {
					log.append(line + "\n");
				}
			}

			@Override
			protected void done() {
				try {
					finish(get());
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				} catch (ExecutionException e) {
					status.setText(String.valueOf(e.getCause()));
					runButton.setEnabled(true);
					cancelButton.setEnabled(false);
				}
			}
		}.execute();
	}

	private void finish(PipelineRun.Outcome outcome) {
		current = null;
		lastOutcome = outcome;
		runButton.setEnabled(true);
		cancelButton.setEnabled(false);
		switch (outcome.getStatus()) {
		case DONE:
			status.setText(resource.getString("statusDone"));
			results = new ResultsView(frame, resource);
			results.show(outcome.getFolder());
			break;
		case MISSING:
			StringBuilder files = new StringBuilder();
			for (File f : outcome.getMissing()) {
				files.append(files.length() == 0 ? "" : ", ").append(f.getPath());
			}
			status.setText(MessageFormat.format(resource.getString("statusMissing"), files));
			break;
		case FAILED:
			status.setText(failureText(outcome.getExitCode()));
			break;
		case START_FAILED:
			status.setText(MessageFormat.format(resource.getString("statusStartFailed"), programField.getText(),
					outcome.getError()));
			break;
		case CANCELLED:
		default:
			status.setText(resource.getString("statusCancelled"));
			break;
		}
	}

	/** @return the status text for an exit code: E1's codes 2, 3 and 4 have their own (python/mebn-learning/docs/e2e.md) */
	String failureText(int exitCode) {
		String key = "statusFailed" + exitCode;
		if (exitCode >= 2 && exitCode <= 4 && resource.containsKey(key)) {
			return resource.getString(key);
		}
		return MessageFormat.format(resource.getString("statusFailed"), String.valueOf(exitCode));
	}

	/** Cancel: ends the running program and its children. */
	/** Close, the button or the title bar's: cancels a run that is going, then closes the dialog. */
	void closeDialog() {
		cancelRun();
		dispose();
	}

	void cancelRun() {
		PipelineRun run = current;
		if (run != null) {
			run.cancel();
		}
	}

	private void showNotFound() {
		String url = resource.getString("tutorialUrl");
		JEditorPane text = new JEditorPane("text/html",
				MessageFormat.format(resource.getString("notFoundText"), "<a href=\"" + url + "\">" + url + "</a>"));
		text.setEditable(false);
		text.setOpaque(false);
		text.addHyperlinkListener(new HyperlinkListener() {
			public void hyperlinkUpdate(HyperlinkEvent e) {
				if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED && Desktop.isDesktopSupported()) {
					try {
						Desktop.getDesktop().browse(URI.create(e.getURL().toString()));
					} catch (Exception ex) {
						// the address is in the text; the user can copy it
					}
				}
			}
		});
		JOptionPane.showMessageDialog(this, text, resource.getString("notFoundTitle"), JOptionPane.WARNING_MESSAGE);
	}

	private static String join(List<String> argv) {
		StringBuilder b = new StringBuilder();
		for (String a : argv) {
			if (b.length() > 0) {
				b.append(' ');
			}
			b.append(a.contains(" ") ? "\"" + a + "\"" : a);
		}
		return b.toString();
	}
}
