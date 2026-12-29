package unbbayes.gui.assistant;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.event.HyperlinkEvent;

import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.json.JSONArray;
import org.json.JSONObject;

import com.formdev.flatlaf.FlatClientProperties;

import unbbayes.actions.ActionException;
import unbbayes.actions.ActionRegistry;
import unbbayes.actions.Finding;
import unbbayes.assistant.Assistant;
import unbbayes.assistant.AssistantSettings;
import unbbayes.assistant.ChatClient;
import unbbayes.assistant.DocsSearch;
import unbbayes.assistant.LocalModels;
import unbbayes.assistant.OllamaModels;
import unbbayes.assistant.Provider;
import unbbayes.assistant.ServerAddress;
import unbbayes.assistant.Transport;
import unbbayes.assistant.Workspace;
import unbbayes.gui.NumberTexts;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.util.DocsLinks;

/**
 * The UnBBayes Assistant panel (issue #489; section 4 of the LLM plan): a setup screen to pick
 * the model service, and a chat about the network open in the editor. The engine is
 * {@link Assistant}; this class only shows its turns and runs it off the Swing thread.
 * <p>
 * Changes the model makes run at once, in the editor, and show as a card listing them in plain
 * words with an Undo link (issue #702); the changed nodes are selected on the canvas. With "Ask
 * before changing my network" set, they are listed with Apply and Reject buttons instead, and
 * the network changes only on Apply. Either way a change is one step of the editor's undo
 * history. Answers are Markdown, tables included. Numbers in an answer that no tool produced
 * are flagged under it.
 * <p>
 * Pacing (issue #723): while the assistant works, the send button is a Stop button, which ends
 * the turn after the current tool. With "Step by step" on (kept in the user's preferences), the
 * assistant pauses after each change or evidence shown, and a Next button goes on. The model's
 * text streams in as it is written, as a grey draft until the reply is complete and checked.
 */
public class AssistantPanel extends JPanel {

	private static final long serialVersionUID = 1L;
	/** Logs what the panel recovers from without telling the user, such as a failed new window (#1368). */
	static final java.util.logging.Logger LOG = java.util.logging.Logger.getLogger(AssistantPanel.class.getName());

	/** The network the assistant works on: the editor's selected window, or a test session. */
	public interface Target {
		/** Identifies the network; the conversation restarts when it changes. */
		Object getKey();

		/** The network's name, for "Now working on ...". */
		String getName();

		/** Where the tools run. */
		Workspace getWorkspace();

	}

	/** Supplies the current target, or null if no supported network is selected. */
	public interface Targets {
		Target current();

		/**
		 * Starts a new, empty Bayesian network in the editor and selects it (issue #711), so a
		 * user with nothing open can ask the assistant to build one.
		 *
		 * @return the new network as a target, or null if this host cannot create one
		 */
		default Target create() {
			return null;
		}

		/**
		 * True if {@link #create()} can open a new network, so the assistant may offer
		 * {@link Assistant#NEW_WINDOW} (#1274). The editor says yes; a host that cannot create
		 * one leaves this false, and the model sends the user to File &gt; New instead.
		 */
		default boolean canCreate() {
			return false;
		}

		/**
		 * Shows the editor's File &gt; Open dialog. The network the user opens becomes the
		 * selected window, and so the next message's target.
		 *
		 * @return false if this host cannot open files
		 */
		default boolean open() {
			return false;
		}

		/**
		 * Opens a network a lesson starts from (#914), a file in {@link unbbayes.assistant.Lesson#FOLDER},
		 * in the editor and selects it.
		 *
		 * @param resource the file's name in the lessons folder, e.g. "asia.net"
		 * @return the network as a target, or null if this host cannot open it
		 */
		default Target openLesson(String resource) {
			return null;
		}
	}

	/** Moves the assistant between a side panel of the main window and a window of its own. */
	public interface Dock {
		/** True if the assistant is now a side panel. */
		boolean isDocked();

		/** Docks it if it floats, floats it if it is docked. */
		void toggle();

		/** Hides the assistant; Help &gt; UnBBayes Assistant shows it again. */
		void close();
	}

	private static final String SETUP = "setup";
	private static final String CHAT = "chat";
	/** Google's terms for the Gemini API, linked from the notes on its rules (#2906). */
	static final String GEMINI_TERMS = "https://aistudio.google.com/docs/terms";
	/** Links the conversation handles itself: {@code undo/ID}, {@code redo/ID}, {@code lesson/ID}, {@code new}, {@code open}. */
	static final String LINK = "unbbayes-assistant:";
	/** How many example questions the welcome offers as buttons ({@code example1} ...). */
	private static final int EXAMPLES = 3;
	/** The preference key for the "Step by step" box (issue #723), next to the dock state's. */
	static final String STEP_BY_STEP_KEY = "assistant.stepByStep";
	/** The message box's height in lines when empty, and the most it grows to before scrolling. */
	static final int MIN_INPUT_ROWS = 3, MAX_INPUT_ROWS = 10;

	private final ResourceBundle text;
	private final Locale locale;
	private final Targets targets;
	private final File settingsFolder;
	private final Transport transport;
	private final ActionRegistry registry = ActionRegistry.standard();
	private final CardLayout cards = new CardLayout();

	private AssistantSettings settings;
	private Assistant assistant;
	/** The conversation's connection to the model; null without a conversation. */
	private ChatClient client;
	private Target target;
	/** This conversation, for Save (#1724); cleared by New chat. */
	private final unbbayes.assistant.ConversationLog log = new unbbayes.assistant.ConversationLog();
	private boolean busy;

	/** Save in the header: off while an answer runs, like Send (#1876). */
	private final JButton saveButton = quietButton("");

	/** Save on the conversation's context menu: off while an answer runs (#1876). */
	private final javax.swing.JMenuItem saveItem = new javax.swing.JMenuItem();

	/**
	 * Opens folders and web pages; {@link Desktop} unless a test replaces it, so the report's
	 * order (folder first, then the browser) can be checked without a desktop (#1876).
	 */
	interface Opener {
		/** Shows {@code folder} in the file manager. */
		void open(File folder) throws Exception;

		/** Shows {@code uri} in the browser. */
		void browse(URI uri) throws Exception;
	}

	/** How folders and pages are opened. */
	private Opener opener = new Opener() {
		public void open(File folder) throws Exception {
			Desktop.getDesktop().open(folder);
		}

		public void browse(URI uri) throws Exception {
			Desktop.getDesktop().browse(uri);
		}
	};

	/** Shows where the files are when the folder can't be opened; a dialog unless a test replaces it. */
	private java.util.function.Consumer<File> pathNotice = this::showPath;

	// setup card
	private final JComboBox<Provider> providerBox = new JComboBox<Provider>(Provider.values());
	/**
	 * The model's thinking (#698), saved as {@link AssistantSettings#getReasoningEffort()}: ""
	 * for the model's own default, else the {@code reasoning_effort} sent with every request.
	 * Off ("none") made qwen3:8b answer in 1 s instead of 14 s, but d-separation got worse (4/6
	 * instead of 6/6), so the default stays the model's.
	 */
	private final JComboBox<String> thinkingBox = new JComboBox<String>(THINKING);
	/** The thinking choices, in the box's order: the model's default first (#698). */
	static final String[] THINKING = { "", "none", "low", "medium", "high" };
	private final JTextField modelField = new JTextField(12);
	private final JTextField urlField = new JTextField(12);
	private final JPasswordField keyField = new JPasswordField(12);
	private final JLabel keyLabel = new JLabel();
	private final JLabel modelRowLabel = new JLabel(), urlLabel = new JLabel();
	private final JButton keyLink = new JButton();
	private final JLabel privacyNote = new JLabel();
	/** Google's two rules for Gemini, shown whenever it is selected, above the key (#2906). */
	private final JPanel geminiNotes = new JPanel();
	private final JLabel ollamaNote = new JLabel();
	private final JLabel setupMessage = new JLabel(" ");
	private OllamaModels ollamaModels;
	/** The lists of models seen so far, by {@link ServerAddress#server}; null for a server that gave none (#3479). */
	private final java.util.Map<String, OllamaModels> modelLists = new java.util.HashMap<String, OllamaModels>();
	/** The last thread that asked where the chat's model runs, for tests. */
	private Thread asking;

	// chat card
	private final JCheckBox askFirstBox = new JCheckBox();
	private final JLabel modelLabel = new JLabel();
	/** The row of {@link #modelLabel}. */
	private final JPanel modelRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
	/** What {@link #modelLabel} says after the model's name, with its separator; empty while it isn't known. */
	private String modelPlace = "";
	/** The tooltip of {@link #modelLabel} when all of it fits. */
	private String modelTooltip;
	/** The longest name of a computer in {@link #modelLabel}, in characters. */
	private static final int HOST_LENGTH = 28;
	private final JEditorPane conversation = new JEditorPane();
	private final JScrollPane conversationScroll = new JScrollPane(conversation);
	/** The conversation: HTML fragments, and changes, whose cards are drawn as they are now. */
	private final List<Object> parts = new ArrayList<Object>();
	/** The changes shown, by id, for their Undo and Redo links. */
	private final Map<Integer, Assistant.Change> changes = new HashMap<Integer, Assistant.Change>();
	/**
	 * What each card in {@link #parts} belongs to: a change to its conversation (an {@link Assistant}), evidence to its
	 * network (a {@link Target}). When that is no longer the current one, the card's link is off (#3352).
	 */
	private final Map<Object, Object> owners = new java.util.IdentityHashMap<Object, Object>();
	private final JPanel proposalPanel = new JPanel(new BorderLayout(4, 4));
	private final JLabel proposalList = new JLabel();
	private final JButton applyButton = new JButton();
	private final JButton rejectButton = new JButton();
	private final JTextArea input = new PlaceholderTextArea();
	private final JButton sendButton = new JButton();
	private final JButton dockButton = quietButton("");
	private final JButton closeButton = quietButton("✕");
	private Dock dock;
	private final JLabel status = new JLabel(" ");
	/**
	 * The starter suggestions (#1855): one real button per example question, above the message box
	 * while the conversation is new. They used to be links inside the conversation's text pane,
	 * which has no link role for VoiceOver or UI automation; buttons are in the tab order, answer
	 * Space, and have a push-button role, a name and a click action.
	 */
	private final JPanel startersPanel = new JPanel();
	private final List<JButton> starterButtons = new ArrayList<JButton>();
	/** "Step by step": pause after each change or evidence shown (issue #723). */
	private final JCheckBox stepBox = new JCheckBox();
	/** Shown when a turn paused after a step: a note and the Next button. */
	private final JPanel nextPanel = new JPanel(new BorderLayout(6, 0));
	/** The lesson in progress (#914), or null. */
	private unbbayes.assistant.LessonRun lesson;
	/** Above the message box while a lesson runs: the step, and Check, Hint and End. */
	private final JPanel lessonPanel = new JPanel(new BorderLayout(6, 4));
	private final JLabel lessonLabel = new JLabel();
	private final JButton lessonCheck = new JButton();
	private final JButton nextButton = new JButton();
	/** The reply being written, shown grey at the end of the conversation; null if none. */
	private String draft;
	/** The newest draft from the worker, and whether a redraw for it is queued (drafts come fast). */
	private volatile String pendingDraft;
	private final java.util.concurrent.atomic.AtomicBoolean draftQueued = new java.util.concurrent.atomic.AtomicBoolean();

	/**
	 * @param targets        where the network comes from
	 * @param settingsFolder where settings are kept, usually {@link AssistantSettings#defaultFolder()}
	 * @param transport      HTTP; {@link Transport#DEFAULT} outside tests
	 * @param locale         the interface language
	 */
	public AssistantPanel(Targets targets, File settingsFolder, Transport transport, Locale locale) {
		super();
		this.targets = targets;
		this.settingsFolder = settingsFolder;
		this.transport = transport;
		this.locale = locale;
		this.text = ResourceBundle.getBundle("unbbayes.gui.assistant.resources.AssistantResources", locale);
		setLayout(cards);
		add(buildSetup(), SETUP);
		add(buildChat(), CHAT);
		try {
			settings = AssistantSettings.load(settingsFolder);
		} catch (IOException e) {
			settings = new AssistantSettings();
		}
		if (settings.isComplete()) {
			showChat();
		} else {
			showSetup();
		}
	}

	/** A string of this panel's language, with {@code args} filled in if given. */
	String text(String key, Object... args) {
		String value = text.getString(key);
		return args.length == 0 ? value : new MessageFormat(value, locale).format(args);
	}

	// ------------------------------------------------------------------------------------
	// setup

	private JComponent buildSetup() {
		JPanel form = new WidthTrackingPanel(new GridBagLayout());
		form.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.gridy = 0;
		c.gridwidth = 2;
		c.anchor = GridBagConstraints.WEST;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.weightx = 1;
		c.insets = new Insets(4, 0, 4, 0);
		JLabel title = new JLabel(text("setupTitle"));
		title.setFont(title.getFont().deriveFont(Font.BOLD, title.getFont().getSize2D() + 3f));
		form.add(title, c);
		c.gridy++;
		form.add(wrap(text("setupIntro")), c);

		providerBox.setRenderer(new DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public java.awt.Component getListCellRendererComponent(JList<?> list, Object value, int index,
					boolean selected, boolean focus) {
				Object label = value instanceof Provider ? text("provider." + ((Provider) value).name())
						: text("chooseService"); // nothing is selected yet (#2906)
				return super.getListCellRendererComponent(list, label, index, selected, focus);
			}
		});
		providerBox.addActionListener(e -> providerChanged());
		javax.swing.event.DocumentListener whereItRuns = new javax.swing.event.DocumentListener() {
			public void insertUpdate(javax.swing.event.DocumentEvent e) {
				updatePrivacyNote();
			}

			public void removeUpdate(javax.swing.event.DocumentEvent e) {
				updatePrivacyNote();
			}

			public void changedUpdate(javax.swing.event.DocumentEvent e) {
				updatePrivacyNote();
			}
		};
		urlField.getDocument().addDocumentListener(whereItRuns);
		modelField.getDocument().addDocumentListener(whereItRuns);
		c.gridwidth = 1;
		row(form, c, text("provider"), providerBox);
		c.gridx = 0;
		c.gridy++;
		c.gridwidth = 2;
		form.add(buildGeminiNotes(), c);
		c.gridwidth = 1;
		row(form, c, modelRowLabel, modelField);
		row(form, c, urlLabel, urlField);
		row(form, c, keyLabel, keyField);
		keyLabel.setText(text("apiKey"));
		modelRowLabel.setText(text("model"));
		urlLabel.setText(text("baseUrl"));

		c.gridx = 1;
		c.gridy++;
		styleAsLink(keyLink);
		keyLink.addActionListener(e -> {
			Provider provider = (Provider) providerBox.getSelectedItem();
			// with nothing selected, the link offers Ollama (#2906)
			browse((provider == null ? Provider.OLLAMA : provider).getKeyPage());
		});
		form.add(keyLink, c);

		thinkingBox.setRenderer(new DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public java.awt.Component getListCellRendererComponent(JList<?> list, Object value, int index,
					boolean selected, boolean focus) {
				return super.getListCellRendererComponent(list, thinkingLabel((String) value), index, selected, focus);
			}
		});
		thinkingBox.setToolTipText(text("thinkingNote"));
		row(form, c, text("thinkingSetting"), thinkingBox);

		c.gridx = 0;
		c.gridwidth = 2;
		c.gridy++;
		askFirstBox.setText(text("askFirst"));
		askFirstBox.setToolTipText(text("askFirstNote"));
		form.add(askFirstBox, c);
		c.gridy++;
		form.add(privacyNote, c);
		c.gridy++;
		form.add(ollamaNote, c);
		c.gridy++;
		setupMessage.setForeground(errorColor());
		form.add(setupMessage, c);

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		JButton cancel = new JButton(text("cancel"));
		cancel.addActionListener(e -> {
			if (settings.isComplete()) {
				showChat();
			} else if (dock != null) {
				dock.close(); // the first set-up: there is no chat to go back to (#3353)
			}
		});
		JButton save = new JButton(text("save"));
		save.addActionListener(e -> saveSetup());
		buttons.add(cancel);
		buttons.add(save);
		c.gridy++;
		form.add(buttons, c);
		c.gridy++;
		c.weighty = 1;
		form.add(Box.createVerticalGlue(), c);
		JScrollPane scroll = new JScrollPane(form, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
				JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		return scroll;
	}

	/** Makes a button look like a link; it stays a button for the keyboard and screen readers. */
	private static void styleAsLink(JButton button) {
		button.setBorderPainted(false);
		button.setContentAreaFilled(false);
		button.setForeground(linkColor());
		button.setHorizontalAlignment(JButton.LEFT);
	}

	/**
	 * Google's rule for some regions and what it may do with free-tier data, each with its link
	 * (#2906). They sit under the service, so they are read before a key is pasted or saved.
	 * The links are buttons, because links inside a text have no role for screen readers (#1855).
	 */
	private JComponent buildGeminiNotes() {
		geminiNotes.setLayout(new BoxLayout(geminiNotes, BoxLayout.Y_AXIS));
		geminiNotes.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createMatteBorder(0, 3, 0, 0, accentColor()),
				BorderFactory.createEmptyBorder(2, 10, 2, 0)));
		addGeminiNote("geminiRegion", "geminiTerms", GEMINI_TERMS);
		geminiNotes.add(Box.createVerticalStrut(6));
		addGeminiNote("geminiFree", "geminiGuide", DocsLinks.hostedModel(locale).toString());
		return geminiNotes;
	}

	private void addGeminiNote(String key, String linkKey, String url) {
		JLabel note = new JLabel("<html><body style='width: 255px'><b>" + escape(text(key + "Title")) + "</b> "
				+ escape(text(key)) + "</body></html>");
		note.setAlignmentX(LEFT_ALIGNMENT);
		geminiNotes.add(note);
		JButton link = new JButton("<html><u>" + escape(text(linkKey)) + "</u></html>");
		styleAsLink(link);
		link.setMargin(new Insets(2, 0, 2, 0));
		link.getAccessibleContext().setAccessibleName(text(linkKey));
		link.setAlignmentX(LEFT_ALIGNMENT);
		link.addActionListener(e -> browse(url));
		geminiNotes.add(link);
	}

	private static void row(JPanel form, GridBagConstraints c, Object label, JComponent field) {
		c.gridy++;
		c.gridx = 0;
		c.weightx = 0;
		form.add(label instanceof JComponent ? (JComponent) label : new JLabel(label.toString()), c);
		c.gridx = 1;
		c.weightx = 1;
		form.add(field, c);
	}

	/** A label that wraps within the panel's width. */
	private static JLabel wrap(String s) {
		return new JLabel("<html><body style='width: 270px'>" + escape(s) + "</body></html>");
	}

	/** Shows the setup screen, filled from the saved settings or the best default. */
	public void showSetup() {
		ollamaModels = ChatClient.detectOllamaModels(transport, Provider.OLLAMA.getBaseUrl());
		modelLists.put(ServerAddress.server(Provider.OLLAMA.getBaseUrl()), ollamaModels);
		Provider provider = settings.getProvider();
		if (provider == null && ollamaModels != null && LocalModels.pick(ollamaModels.installed()) != null) {
			// Ollama if it runs with a model that can do the work (#3470); else nothing: a hosted service is the user's choice (#2906)
			provider = Provider.OLLAMA;
		}
		providerBox.setSelectedItem(provider);
		providerChanged();
		if (provider != null && provider == settings.getProvider()) {
			modelField.setText(settings.getModel());
			urlField.setText(settings.getBaseUrl());
			urlField.setCaretPosition(0);
			keyField.setText(settings.getApiKey() == null ? "" : settings.getApiKey());
		}
		askFirstBox.setSelected(settings.isAskFirst());
		selectThinking(settings.getReasoningEffort());
		setupMessage.setText(" ");
		cards.show(this, SETUP);
	}

	/**
	 * Selects a saved thinking setting (#698). A value typed into the settings file that the box
	 * doesn't list (e.g. "minimal") is added, so saving the screen keeps it.
	 *
	 * @param effort the saved reasoning effort; null for the model's default
	 */
	private void selectThinking(String effort) {
		String value = effort == null ? "" : effort;
		boolean listed = false;
		for (int i = 0; i < thinkingBox.getItemCount(); i++) {
			listed |= value.equals(thinkingBox.getItemAt(i));
		}
		if (!listed) {
			thinkingBox.addItem(value);
		}
		thinkingBox.setSelectedItem(value);
	}

	/** How a thinking choice reads in the box: "Model's default", "Off", ... or the raw value. */
	String thinkingLabel(String value) {
		if (value == null || value.isEmpty()) {
			return text("thinking.default");
		}
		return text.containsKey("thinking." + value) ? text("thinking." + value) : value;
	}

	private void providerChanged() {
		Provider provider = (Provider) providerBox.getSelectedItem();
		setupMessage.setText(" ");
		geminiNotes.setVisible(provider == Provider.GEMINI);
		modelField.setEnabled(provider != null);
		urlField.setEnabled(provider != null);
		modelRowLabel.setEnabled(provider != null);
		urlLabel.setEnabled(provider != null);
		ollamaNote.setText("<html><body style='width: 270px'>" + escape(whatOllamaHas())
				+ "</body></html>");
		if (provider == null) {
			ollamaNote.setVisible(true);
			nothingChosen();
			return;
		}
		String model = provider.getDefaultModel();
		if (provider == Provider.OLLAMA && ollamaModels != null && !ollamaModels.names().isEmpty()) {
			model = LocalModels.pick(ollamaModels.installed()); // the best installed one (#711)
			// none if they are all too weak (#3470) or run on Ollama's servers (#3479)
			model = model == null ? "" : model;
		}
		modelField.setText(model);
		urlField.setText(provider.getBaseUrl());
		urlField.setCaretPosition(0); // a long address shows its start, https://...
		keyField.setText("");
		keyField.setEnabled(provider.needsKey() || provider == Provider.CUSTOM);
		keyLabel.setEnabled(keyField.isEnabled());
		keyLink.setVisible(provider.getKeyPage() != null);
		keyLink.setText("<html><u>" + escape(text(provider == Provider.OLLAMA ? "installOllama" : "getKey"))
				+ "</u></html>");
		updatePrivacyNote();
	}

	/** What Ollama on this computer has, for the setup screen. */
	private String whatOllamaHas() {
		if (ollamaModels == null) {
			return text("ollamaMissing");
		}
		if (ollamaModels.names().isEmpty()) {
			return text("ollamaNoModel");
		}
		List<String> installed = ollamaModels.installed();
		if (installed.isEmpty()) {
			return text("ollamaOnlyCloud", String.join(", ", ollamaModels.names()));
		}
		return LocalModels.pick(installed) == null // too weak (#3470)
				? text("ollamaWeakModel", String.join(", ", installed))
				: text("ollamaRunning", String.join(", ", ollamaModels.names()));
	}

	/** Where a model of the Ollama at this address runs, as far as its list was seen (#3479). */
	private OllamaModels.Place place(String url, String model) {
		OllamaModels list = modelLists.get(ServerAddress.server(url));
		return list == null ? OllamaModels.Place.UNKNOWN : list.place(model.trim());
	}

	/**
	 * Says where the questions go, by the address in the field, as typed: for a cloud service (#3353), and for
	 * Ollama, which can run on another computer (#3475) and offers models on its own servers (#3479). {@link #ollamaNote} is
	 * about this computer, so it shows only for an address here.
	 */
	private void updatePrivacyNote() {
		Provider provider = (Provider) providerBox.getSelectedItem();
		if (provider == null) {
			return; // nothingChosen() has its own text
		}
		String url = urlField.getText();
		String host = ServerAddress.host(url);
		ollamaNote.setVisible(provider == Provider.OLLAMA && ServerAddress.isThisComputer(url));
		String note;
		if (!provider.isLocal()) {
			note = text("cloudNote", host == null ? text("typedAddress") : host);
		} else if (host == null) {
			note = text("ollamaTypedNote");
		} else {
			OllamaModels.Place place = place(url, modelField.getText());
			if (place == OllamaModels.Place.OLLAMAS_SERVERS) {
				note = text("ollamaCloudNote");
			} else if (!ServerAddress.isThisComputer(url)) {
				note = text("ollamaNote", host);
			} else if (place == OllamaModels.Place.WITH_OLLAMA) {
				note = text("localNote");
			} else {
				note = modelField.getText().trim().isEmpty() ? " " : text("ollamaUnknownNote");
			}
		}
		privacyNote.setText("<html><body style='width: 270px'>"
				+ escape(note)
				+ (provider.needsKey() ? "<br>" + escape(text("keyNote",
						displayPath(new File(settingsFolder, AssistantSettings.FILE_NAME))))
						: "")
				+ "</body></html>");
	}

	/** The setup screen before the user picks a service: empty fields, and what Ollama gives (#2906). */
	private void nothingChosen() {
		modelField.setText("");
		urlField.setText("");
		keyField.setText("");
		keyField.setEnabled(false);
		keyLabel.setEnabled(false);
		keyLink.setVisible(ollamaModels == null); // running without a model, it needs no install
		keyLink.setText("<html><u>" + escape(text("installOllama")) + "</u></html>");
		privacyNote.setText("<html><body style='width: 270px'>" + escape(text("nothingChosen")) + "</body></html>");
	}

	private void saveSetup() {
		if (providerBox.getSelectedItem() == null) {
			setupMessage.setText(text("chooseService"));
			return;
		}
		if (busy) {
			setupMessage.setText(text("saveWhileBusy")); // saving ends the conversation, and with it the turn (#3203)
			return;
		}
		AssistantSettings next = new AssistantSettings();
		next.setProvider((Provider) providerBox.getSelectedItem());
		// with Gemini selected, its notes are on this screen
		next.setGeminiNotesSeen(settings.isGeminiNotesSeen() || next.getProvider() == Provider.GEMINI);
		next.setModel(modelField.getText().trim());
		next.setBaseUrl(urlField.getText().trim());
		String key = new String(keyField.getPassword()).trim();
		next.setApiKey(key.isEmpty() ? null : key);
		next.setAskFirst(askFirstBox.isSelected());
		next.setReasoningEffort((String) thinkingBox.getSelectedItem()); // "" is the model's default (#698)
		if (!next.isComplete()) {
			setupMessage.setText(text("incomplete"));
			return;
		}
		try {
			next.save(settingsFolder);
		} catch (IOException e) {
			setupMessage.setText(text("saveSettingsFailed", e.getMessage()));
			return;
		}
		settings = next;
		endConversation(); // the next message starts with the new model
		showChat();
	}

	// ------------------------------------------------------------------------------------
	// chat

	private JComponent buildChat() {
		JPanel panel = new JPanel(new BorderLayout(0, 8));
		panel.setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));

		// the model and where it runs as a pill on its own row, so the place is never cut (#3475), then quiet buttons
		JPanel header = new JPanel(new BorderLayout(0, 4));
		modelLabel.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
		modelLabel.setOpaque(true);
		modelLabel.putClientProperty(FlatClientProperties.STYLE, "arc: 999");
		modelRow.add(new RoundedLabelHolder(modelLabel));
		modelRow.addComponentListener(new java.awt.event.ComponentAdapter() {
			@Override
			public void componentResized(java.awt.event.ComponentEvent e) {
				fitModelLine();
			}
		});
		header.add(modelRow, BorderLayout.NORTH);
		JPanel headerButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
		JButton newChat = quietButton(text("newChat"));
		newChat.addActionListener(e -> newChat());
		JButton lessons = quietButton(text("lessons"));
		lessons.setToolTipText(text("lessonsHint"));
		lessons.addActionListener(e -> showLessons());
		JButton setup = quietButton(text("settings"));
		setup.addActionListener(e -> showSetup());
		// an icon, not a word: the row of buttons is already full
		JButton save = saveButton;
		save.setIcon(unbbayes.gui.SvgIcons.lucide("save"));
		save.setToolTipText(text("saveChatHint"));
		save.getAccessibleContext().setAccessibleName(text("saveChatMenu"));
		save.addActionListener(e -> saveConversation());
		dockButton.addActionListener(e -> {
			if (dock != null) {
				dock.toggle();
				updateDockButton();
			}
		});
		dockButton.setVisible(false);
		closeButton.setToolTipText(text("close"));
		closeButton.getAccessibleContext().setAccessibleName(text("close"));
		closeButton.addActionListener(e -> {
			if (dock != null) {
				dock.close();
			}
		});
		closeButton.setVisible(false);
		headerButtons.add(lessons);
		headerButtons.add(newChat);
		headerButtons.add(save);
		headerButtons.add(dockButton);
		headerButtons.add(setup);
		headerButtons.add(closeButton);
		header.add(headerButtons, BorderLayout.CENTER);
		panel.add(header, BorderLayout.NORTH);

		conversation.setContentType("text/html");
		conversation.setEditable(false);
		conversation.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
		conversation.addHyperlinkListener(e -> {
			if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
				link(e.getDescription());
			}
		});
		// the same Save as a menu item, on the conversation's context menu (#1724)
		javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
		saveItem.setText(text("saveChatMenu"));
		saveItem.addActionListener(e -> saveConversation());
		menu.add(saveItem);
		conversation.setComponentPopupMenu(menu);
		conversationScroll.setBorder(BorderFactory.createEmptyBorder());
		panel.add(conversationScroll, BorderLayout.CENTER);

		JPanel south = new JPanel();
		south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));
		proposalPanel.setBorder(BorderFactory.createCompoundBorder(new RoundedBorder(accentColor(), 12),
				BorderFactory.createEmptyBorder(8, 10, 8, 10)));
		JLabel proposalTitle = new JLabel(text("proposalTitle"));
		proposalTitle.setFont(proposalTitle.getFont().deriveFont(Font.BOLD));
		proposalPanel.add(proposalTitle, BorderLayout.NORTH);
		proposalPanel.add(proposalList, BorderLayout.CENTER);
		JPanel decide = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
		decide.setOpaque(false);
		applyButton.setText(text("apply"));
		rejectButton.setText(text("reject"));
		applyButton.putClientProperty(FlatClientProperties.STYLE, "font: bold");
		applyButton.addActionListener(e -> decide(true));
		rejectButton.addActionListener(e -> decide(false));
		decide.add(rejectButton);
		decide.add(applyButton);
		proposalPanel.add(decide, BorderLayout.SOUTH);
		proposalPanel.setVisible(false);
		proposalPanel.setAlignmentX(LEFT_ALIGNMENT);
		south.add(proposalPanel);

		// the starter suggestions (#1855): real buttons, shown with the welcome until the first question
		startersPanel.setLayout(new BoxLayout(startersPanel, BoxLayout.Y_AXIS));
		startersPanel.setOpaque(false);
		startersPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
		startersPanel.getAccessibleContext().setAccessibleName(text("examplesName"));
		for (int i = 1; i <= EXAMPLES; i++) {
			final String question = text("example" + i);
			JButton starter = new WrappingButton(question);
			starter.putClientProperty(FlatClientProperties.STYLE, STARTER_STYLE);
			starter.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
			starter.setAlignmentX(LEFT_ALIGNMENT);
			starter.getAccessibleContext().setAccessibleName(question); // the plain text, not the HTML
			starter.addActionListener(e -> ask(question));
			starterButtons.add(starter);
			if (i > 1) {
				startersPanel.add(Box.createVerticalStrut(4));
			}
			startersPanel.add(starter);
		}
		// a starter's height depends on the strip's width, which its parent sets only after asking
		// the strip's preferred size: when the width changes, lay out again, or a starter that now
		// wraps to more lines keeps its old height and its last lines are cut off (#2164)
		startersPanel.addComponentListener(new java.awt.event.ComponentAdapter() {
			private int laidOutAt = -1;

			@Override
			public void componentResized(java.awt.event.ComponentEvent e) {
				int width = startersPanel.getWidth();
				if (width != laidOutAt) {
					laidOutAt = width;
					starterRelayouts++;
					startersPanel.revalidate();
				}
			}
		});
		startersPanel.setVisible(false);
		startersPanel.setAlignmentX(LEFT_ALIGNMENT);
		south.add(startersPanel);

		// a lesson in progress (#914): the step, Check (or Next for a step with nothing to check), Hint, End
		lessonPanel.setBorder(BorderFactory.createCompoundBorder(new RoundedBorder(accentColor(), 12),
				BorderFactory.createEmptyBorder(6, 10, 6, 6)));
		lessonPanel.add(lessonLabel, BorderLayout.CENTER);
		JPanel lessonButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
		lessonButtons.setOpaque(false);
		JButton lessonHint = new JButton(text("lessonHint"));
		JButton lessonEnd = new JButton(text("lessonEnd"));
		lessonCheck.putClientProperty(FlatClientProperties.STYLE, "font: bold");
		lessonCheck.addActionListener(e -> checkLesson());
		lessonHint.addActionListener(e -> lessonHint());
		lessonEnd.addActionListener(e -> endLesson());
		lessonButtons.add(lessonEnd);
		lessonButtons.add(lessonHint);
		lessonButtons.add(lessonCheck);
		lessonPanel.add(lessonButtons, BorderLayout.SOUTH);
		lessonPanel.setVisible(false);
		lessonPanel.setAlignmentX(LEFT_ALIGNMENT);
		south.add(lessonPanel);

		// after a step-by-step pause: what happened and the Next button (issue #723)
		nextPanel.setBorder(BorderFactory.createCompoundBorder(new RoundedBorder(accentColor(), 12),
				BorderFactory.createEmptyBorder(6, 10, 6, 6)));
		JLabel pausedLabel = new JLabel("<html>" + escape(text("paused")) + "</html>");
		nextPanel.add(pausedLabel, BorderLayout.CENTER);
		nextButton.setText(text("next") + " \u2192");
		nextButton.setToolTipText(text("nextHint"));
		nextButton.putClientProperty(FlatClientProperties.STYLE, "font: bold");
		nextButton.addActionListener(e -> next());
		JPanel nextHolder = new JPanel(new BorderLayout());
		nextHolder.setOpaque(false);
		nextHolder.add(nextButton, BorderLayout.CENTER);
		nextPanel.add(nextHolder, BorderLayout.EAST);
		nextPanel.setVisible(false);
		nextPanel.setAlignmentX(LEFT_ALIGNMENT);
		south.add(nextPanel);

		// the message box: a rounded field with the send button inside it
		JPanel inputBox = new JPanel(new BorderLayout(6, 0));
		inputBox.setBorder(BorderFactory.createCompoundBorder(new RoundedBorder(borderColor(), 16),
				BorderFactory.createEmptyBorder(6, 10, 6, 6)));
		inputBox.setBackground(fieldBackground());
		input.setRows(MIN_INPUT_ROWS);
		input.setLineWrap(true);
		input.setWrapStyleWord(true);
		input.setOpaque(false);
		input.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
		input.setToolTipText(text("inputHint"));
		input.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, text("inputPlaceholder"));
		input.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "send");
		input.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK), "newline");
		input.getActionMap().put("send", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				send();
			}
		});
		input.getActionMap().put("newline", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				input.replaceSelection("\n");
			}
		});
		JScrollPane inputScroll = new GrowingScroll(input);
		input.getDocument().addDocumentListener(new DocumentListener() {
			public void insertUpdate(DocumentEvent e) {
				grow();
			}

			public void removeUpdate(DocumentEvent e) {
				grow();
			}

			public void changedUpdate(DocumentEvent e) {
				grow();
			}

			/** The box grows with the text, after the text area has re-wrapped it. */
			private void grow() {
				SwingUtilities.invokeLater(() -> {
					inputScroll.revalidate();
					inputScroll.repaint();
				});
			}
		});
		inputScroll.setBorder(BorderFactory.createEmptyBorder());
		inputScroll.setOpaque(false);
		inputScroll.getViewport().setOpaque(false);
		inputBox.add(inputScroll, BorderLayout.CENTER);
		sendButton.setText("↑"); // an up arrow, as in most chat apps; the name is the tooltip
		sendButton.setToolTipText(text("send"));
		sendButton.getAccessibleContext().setAccessibleName(text("send"));
		sendButton.setFont(sendButton.getFont().deriveFont(Font.BOLD, sendButton.getFont().getSize2D() + 2f));
		sendButton.putClientProperty(FlatClientProperties.STYLE, "arc: 999; borderWidth: 0; focusWidth: 0; "
				+ "innerFocusWidth: 0; margin: 2,8,2,8; background: $Component.accentColor; foreground: #ffffff");
		sendButton.addActionListener(e -> {
			if (busy) {
				stop();
			} else {
				send();
			}
		});
		JPanel sendHolder = new JPanel(new BorderLayout());
		sendHolder.setOpaque(false);
		sendHolder.add(sendButton, BorderLayout.SOUTH);
		inputBox.add(sendHolder, BorderLayout.EAST);
		inputBox.setAlignmentX(LEFT_ALIGNMENT);
		south.add(Box.createVerticalStrut(6));
		south.add(inputBox);
		status.setForeground(UIManager.getColor("Label.disabledForeground"));
		status.setFont(status.getFont().deriveFont(status.getFont().getSize2D() - 1f));
		status.setBorder(BorderFactory.createEmptyBorder(4, 4, 0, 0));
		// under the message box: the status on the left, "Step by step" on the right
		stepBox.setText(text("stepByStep"));
		stepBox.setToolTipText(text("stepByStepHint"));
		stepBox.setFont(status.getFont());
		stepBox.setSelected(AssistantWindow.preferences.getBoolean(STEP_BY_STEP_KEY, false));
		stepBox.addActionListener(e -> {
			AssistantWindow.preferences.putBoolean(STEP_BY_STEP_KEY, stepBox.isSelected());
			if (assistant != null) {
				assistant.setStepByStep(stepBox.isSelected());
			}
		});
		JPanel statusRow = new JPanel(new BorderLayout(6, 0));
		statusRow.add(status, BorderLayout.CENTER);
		statusRow.add(stepBox, BorderLayout.EAST);
		statusRow.setAlignmentX(LEFT_ALIGNMENT);
		south.add(statusRow);
		panel.add(south, BorderLayout.SOUTH);
		return panel;
	}

	/** A borderless toolbar-style button, for the header. */
	private static JButton quietButton(String label) {
		JButton ret = new JButton(label);
		ret.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
		return ret;
	}

	/**
	 * The chat's line with the model and where it runs: by the address, which may be another computer's (#3475), and
	 * by the list of the Ollama there, because the model may run on Ollama's servers (#3479).
	 */
	private void showWhereItRuns() {
		Provider provider = settings.getProvider();
		String url = settings.getBaseUrl();
		String host = ServerAddress.host(url);
		String where;
		String tooltip = null;
		if (!provider.isLocal()) {
			where = text("cloud");
			tooltip = text("provider." + provider.name());
		} else if (host == null) {
			where = text("onSavedAddress");
		} else if (place(url, settings.getModel()) == OllamaModels.Place.OLLAMAS_SERVERS) {
			where = text("onOllamasServers");
		} else if (!ServerAddress.isThisComputer(url)) {
			where = text("onComputer", shortened(host));
			tooltip = text("ollamaOn", host);
		} else if (place(url, settings.getModel()) == OllamaModels.Place.WITH_OLLAMA) {
			where = text("local");
			tooltip = text("ollamaHere");
		} else {
			// nothing until its list was asked for, which takes a moment
			where = modelLists.containsKey(ServerAddress.server(url)) ? text("notKnownWhere") : null;
		}
		modelPlace = where == null ? "" : " · " + where;
		modelTooltip = tooltip;
		modelLabel.getAccessibleContext().setAccessibleName(settings.getModel() + modelPlace);
		fitModelLine();
	}

	/** Cuts the model's name if the line is too long for its row, and never the place; the tooltip then has it all (#3475). */
	private void fitModelLine() {
		String name = settings.getModel() == null ? "" : settings.getModel();
		String line = name + modelPlace;
		int room = modelRow.getWidth() - modelLabel.getInsets().left - modelLabel.getInsets().right;
		java.awt.FontMetrics metrics = modelLabel.getFontMetrics(modelLabel.getFont());
		String shown = line;
		if (modelRow.getWidth() > 0) { // laid out already
			for (int i = name.length() - 1; i >= 0 && metrics.stringWidth(shown) > room; i--) {
				shown = name.substring(0, i) + "…" + modelPlace;
			}
		}
		modelLabel.setText(shown);
		modelLabel.setToolTipText(modelTooltip == null || !shown.equals(line) ? line : modelTooltip);
	}

	/** Asks the chat's Ollama for its list of models, not on the Swing thread, and then says where the model runs. */
	private void askWhereItRuns() {
		String url = settings.getBaseUrl();
		String server = ServerAddress.server(url);
		if (!settings.getProvider().isLocal() || server == null) {
			return;
		}
		asking = new Thread(() -> {
			OllamaModels list = ChatClient.detectOllamaModels(transport, url);
			SwingUtilities.invokeLater(() -> {
				modelLists.put(server, list);
				showWhereItRuns(); // by the settings of now, which may be others
			});
		}, "UnBBayes assistant models");
		asking.setDaemon(true);
		asking.start();
	}

	private void showChat() {
		showWhereItRuns();
		askWhereItRuns();
		modelLabel.setBackground(mix(panelBackground(), UIManager.getColor("Label.foreground"), 0.08));
		if (parts.isEmpty()) {
			welcome();
		}
		cards.show(this, CHAT);
		input.requestFocusInWindow();
	}

	/**
	 * The starters' look in both themes (#2164, the Product designer's review of #2129): the
	 * input's own look, the panel surface with a 1 px border, and the focus colour on hover and
	 * focus. FlatLaf's default button is a solid grey fill in dark, which read as disabled.
	 * Style keys, not colours, so each theme picks its own.
	 */
	static final String STARTER_STYLE = "arc: 12; margin: 4,10,4,10; borderWidth: 1; "
			+ "background: $Panel.background; hoverBackground: $Panel.background; "
			+ "pressedBackground: $Panel.background; borderColor: $Component.borderColor; "
			+ "hoverBorderColor: $Component.focusColor; focusedBorderColor: $Component.focusColor";

	/**
	 * The welcome note, and the example questions as buttons that send themselves (#1855). Focus
	 * goes to the message box, since typing is the main path; the starters come before it in the
	 * Tab order, so Shift-Tab reaches them (#2164).
	 */
	private void welcome() {
		if (geminiNotesDue()) {
			append("<div class='msg'><p><b>" + escape(text("geminiRegionTitle")) + "</b> " + escape(text("geminiRegion"))
					+ " <a href='" + GEMINI_TERMS + "'>" + escape(text("geminiTerms")) + "</a></p><p><b>"
					+ escape(text("geminiFreeTitle")) + "</b> " + escape(text("geminiFree")) + " <a href='"
					+ DocsLinks.hostedModel(locale) + "'>" + escape(text("geminiGuide")) + "</a></p></div>");
		}
		note(text(settings.isAskFirst() ? "welcomeAskFirst" : "welcome"));
		startersPanel.setVisible(true);
		startersPanel.revalidate();
		focusInput();
	}

	/** The component the panel last asked to focus, for tests: focus can't be seen headless. */
	private java.awt.Component focusAsked;

	/** Puts the focus in the message box now, or when the panel is first shown (#2164). */
	private void focusInput() {
		focusAsked = input;
		if (!input.requestFocusInWindow() && !input.isShowing()) {
			// not on screen yet (the window is still being built): once it is, unless the user moved on
			input.addHierarchyListener(new java.awt.event.HierarchyListener() {
				@Override
				public void hierarchyChanged(java.awt.event.HierarchyEvent e) {
					if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && input.isShowing()) {
						input.removeHierarchyListener(this);
						if (focusAsked == input) {
							input.requestFocusInWindow();
						}
					}
				}
			});
		}
	}

	/** Sends {@code question} as if typed, as a starter button does. */
	private void ask(String question) {
		if (busy) {
			return;
		}
		input.setText(question);
		send();
	}

	/**
	 * A button whose text wraps to the width it is given, so a long example question shows whole
	 * in a narrow docked panel. The text is HTML for the wrapping; its height is that of the text
	 * laid out at the parent's width.
	 */
	private static final class WrappingButton extends JButton {
		private static final long serialVersionUID = 1L;

		WrappingButton(String text) {
			// no tooltip: it would repeat the label, and screen readers read both (#2164)
			super("<html>" + escape(text) + "</html>");
		}

		@Override
		public Dimension getPreferredSize() {
			Dimension natural = super.getPreferredSize();
			int width = getParent() == null ? 0 : getParent().getWidth();
			if (width <= 0 || natural.width <= width) {
				return natural;
			}
			// a view of its own: sizing the button's painted view would make it wrap at this width for good
			javax.swing.text.View view = javax.swing.plaf.basic.BasicHTML.createHTMLView(this, getText());
			Insets in = getInsets();
			view.setSize(width - in.left - in.right, 0);
			int height = (int) Math.ceil(view.getPreferredSpan(javax.swing.text.View.Y_AXIS)) + in.top + in.bottom;
			return new Dimension(width, Math.max(height, natural.height));
		}

		@Override
		public Dimension getMaximumSize() {
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}

	// ------------------------------------------------------------------------------------
	// lessons (#914)

	/** Lists the lessons in the conversation, each a link that starts it. */
	void showLessons() {
		StringBuilder list = new StringBuilder("<div class='msg'><b>" + escape(text("lessonsTitle")) + "</b><br>"
				+ escape(text("lessonsIntro")));
		for (unbbayes.assistant.Lesson l : unbbayes.assistant.Lesson.all()) {
			list.append("<p><a href='").append(LINK).append("lesson/").append(l.getId()).append("'>")
					.append(escape(l.getTitle(locale))).append("</a><br>").append(escape(l.getSummary(locale))).append("</p>");
		}
		append(list.append("</div>").toString());
	}

	/**
	 * Starts a lesson: opens the network it starts from (a new one, an example, or the one open),
	 * begins a new conversation with it, and posts the first step.
	 */
	void startLesson(String id) {
		if (busy) {
			return;
		}
		unbbayes.assistant.Lesson chosen;
		try {
			chosen = unbbayes.assistant.Lesson.load(id);
		} catch (IllegalArgumentException e) {
			return;
		}
		String start = chosen.getStart();
		Target opened = unbbayes.assistant.Lesson.START_EMPTY.equals(start) ? targets.create()
				: unbbayes.assistant.Lesson.START_CURRENT.equals(start) ? (targets.current() != null ? targets.current() : targets.create())
						: targets.openLesson(start);
		if (opened == null) {
			note(text("lessonNoStart"));
			return;
		}
		endConversation(); // a new conversation, with the lesson in its instructions
		target = null;
		lesson = new unbbayes.assistant.LessonRun(chosen);
		startersPanel.setVisible(false); // the lesson bar takes their place (#1855)
		append("<div class='msg'><b>" + escape(chosen.getTitle(locale)) + "</b><br>" + escape(chosen.getSummary(locale))
				+ " <a href='" + chosen.getTutorial(locale) + "'>" + escape(text("lessonTutorial")) + "</a></div>");
		postStep();
	}

	/** Posts the current step and updates the lesson bar. */
	private void postStep() {
		unbbayes.assistant.Lesson.Step step = lesson.current();
		int total = lesson.getLesson().getSteps().size();
		append("<div class='msg'><b>" + escape(text("lessonStep", lesson.getIndex() + 1, total)) + "</b>"
				+ markdown(step.getDo(locale)) + "</div>");
		lessonLabel.setText("<html><b>" + escape(lesson.getLesson().getTitle(locale)) + "</b> &middot; "
				+ escape(text("lessonStep", lesson.getIndex() + 1, total)) + "</html>");
		lessonCheck.setText(text(step.isReadOnly() ? "lessonNext" : "lessonCheck"));
		lessonPanel.setVisible(true);
		if (assistant != null) {
			assistant.setLesson(lesson.context(locale));
		}
		revalidate();
	}

	/**
	 * Checks the current step in the window (code, not the model, decides): when it passes, the
	 * next step is posted; otherwise what is still missing.
	 */
	void checkLesson() {
		if (lesson == null || busy) {
			return;
		}
		Target current = targets.current();
		java.util.List<String> missing = current == null ? java.util.Collections.singletonList(text("noNetwork"))
				: lesson.check(current.getWorkspace(), locale);
		if (!missing.isEmpty()) {
			append("<div class='note'>" + escape(text("lessonNotYet")) + " " + escape(String.join(" ", missing)) + "</div>");
			return;
		}
		boolean checked = !lesson.current().isReadOnly();
		lesson.advance();
		if (checked) {
			append("<div class='note'>&#10003; " + escape(text("lessonPassed")) + "</div>");
		}
		if (lesson.isFinished()) {
			append("<div class='msg'>&#127881; " + escape(text("lessonFinished", lesson.getLesson().getTitle(locale)))
					+ "</div>");
			endLesson();
			return;
		}
		postStep();
	}

	/** Posts the current step's hint. */
	void lessonHint() {
		if (lesson == null || lesson.current() == null) {
			return;
		}
		String hint = lesson.current().getHint(locale);
		append("<div class='note'>" + escape(text("lessonHint")) + ": " + (hint.isEmpty() ? escape(text("lessonNoHint"))
				: markdown(hint).replaceAll("^<p>|</p>$", "")) + "</div>");
	}

	/** Ends the lesson; the conversation and the network stay. */
	void endLesson() {
		lesson = null;
		lessonPanel.setVisible(false);
		if (assistant != null) {
			assistant.setLesson(null);
		}
		revalidate();
	}

	/** The lesson in progress, or null (for tests). */
	unbbayes.assistant.LessonRun getLessonForTest() {
		return lesson;
	}

	/**
	 * The next message starts a new conversation; the old one's local model is unloaded if it was ours (#3203). The
	 * links on its cards go off, and a proposal that waits is taken away (#3352): they would act on another network, or
	 * not at all.
	 */
	private void endConversation() {
		assistant = null;
		changes.clear();
		nextPanel.setVisible(false);
		if (proposalPanel.isVisible()) {
			hideProposal();
			note(text("proposalDropped"));
		}
		if (client != null) {
			client.end();
			client = null;
		}
		render(); // the old cards, without their links
	}

	/** Whether the link on a card still acts on what the card shows (#3352). */
	private boolean isCurrent(Object card) {
		Object owner = owners.get(card);
		return owner != null && (owner == assistant || assistant != null && owner == target);
	}

	/** Forgets the conversation; the network is unchanged. */
	public void newChat() {
		if (busy) {
			return;
		}
		endConversation();
		target = null;
		log.clear();
		parts.clear();
		owners.clear();
		hideProposal();
		nextPanel.setVisible(false);
		lesson = null;
		lessonPanel.setVisible(false);
		welcome();
	}

	/** Sends the input box's text. */
	public void send() {
		final String question = input.getText().trim();
		if (busy || question.isEmpty() || (assistant != null && assistant.getPending() != null)) {
			return;
		}
		Target current = targets.current();
		if (current == null) {
			current = targets.create();
			if (current == null) {
				noNetwork();
				return;
			}
			target = null; // a new network: a new conversation with it
			endConversation();
			append("<div class='note'>" + escape(text("startedNew", current.getName())) + " "
					+ openLink() + "</div>");
		}
		if (assistant == null || target == null || !target.getKey().equals(current.getKey())) {
			if (target != null && assistant != null) {
				note(text("switched", current.getName()));
			}
			target = current;
			endConversation(); // with the network selected before
			client = new ChatClient(settings, transport);
			client.setStreaming(true); // the text appears as it is written (#723)
			assistant = new Assistant(client, current.getWorkspace(), registry,
					new DocsSearch(DocsLinks.base(), transport), locale, settings.isAskFirst());
			assistant.setStepName(text("stepName"));
			assistant.setStepByStep(stepBox.isSelected());
			assistant.setWindowOpener(windowOpener()); // #1274: "a new network" opens a window
			if (lesson != null) {
				assistant.setLesson(lesson.context(locale));
			}
		}
		nextPanel.setVisible(false); // a message instead of Next: the model reads it and goes on
		startersPanel.setVisible(false); // the starters are for a new conversation (#1855)
		input.setText("");
		log.networkBefore(current.getWorkspace().networkText()); // kept once, before the first message
		log.user(question);
		userMessage(question);
		run(new Work() {
			public Assistant.Turn call() throws ChatClient.ChatException {
				return assistant.ask(question);
			}
		});
	}

	/**
	 * The assistant's {@link Assistant#NEW_WINDOW} (#1274): opens an empty network in a new
	 * editor window with {@link Targets#create()} and makes it this conversation's target, so the
	 * user's next message stays in the same conversation. The network that was open keeps its
	 * nodes and undo history. Null if this host cannot create a network.
	 */
	Assistant.WindowOpener windowOpener() {
		if (!targets.canCreate()) {
			return null;
		}
		return () -> {
			if (SwingUtilities.isEventDispatchThread()) {
				return openWindow();
			}
			// the turn runs on a worker thread; the editor's windows are Swing's
			final java.util.concurrent.atomic.AtomicReference<unbbayes.assistant.Workspace> opened =
					new java.util.concurrent.atomic.AtomicReference<unbbayes.assistant.Workspace>();
			try {
				SwingUtilities.invokeAndWait(() -> opened.set(openWindow()));
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return null;
			} catch (java.lang.reflect.InvocationTargetException e) {
				// the tool answers not_opened; keep why for whoever reads the log (#1368)
				LOG.log(java.util.logging.Level.WARNING, "Could not open a new network window", e.getCause());
				return null;
			}
			return opened.get();
		};
	}

	/** On the Swing thread: opens the new window, retargets the conversation and says so. */
	private unbbayes.assistant.Workspace openWindow() {
		Target created = targets.create();
		if (created == null) {
			return null;
		}
		target = created; // same conversation: send() sees the same key and keeps the assistant
		note(text("openedNew", created.getName()));
		return created.getWorkspace();
	}

	/** Goes on after a step-by-step pause (issue #723). */
	void next() {
		if (busy || assistant == null || assistant.getPending() != null) {
			return;
		}
		nextPanel.setVisible(false);
		run(new Work() {
			public Assistant.Turn call() throws ChatClient.ChatException {
				return assistant.next();
			}
		});
	}

	/**
	 * Stops the running turn after the current tool (issue #723). The panel says so at once; the
	 * turn ends when the tool or the model call in progress does.
	 */
	void stop() {
		if (!busy || assistant == null || assistant.isStopping()) {
			return;
		}
		assistant.stop();
		status.setText(text("stopping"));
		sendButton.setEnabled(false);
	}

	/** Applies or rejects the pending proposal (the "Ask before changing" mode). */
	private void decide(final boolean apply) {
		if (busy || assistant == null || assistant.getPending() == null) {
			return;
		}
		if (apply && !target.getWorkspace().isEditable()) {
			status.setText(text("compiledMode"));
			return;
		}
		hideProposal();
		note(text(apply ? "applied" : "rejected"));
		run(new Work() {
			public Assistant.Turn call() throws ChatClient.ChatException {
				return apply ? assistant.apply() : assistant.reject(null);
			}
		});
	}

	/** True for a Gemini key saved before the setup screen had Google's rules (#2906). */
	private boolean geminiNotesDue() {
		return settings.getProvider() == Provider.GEMINI && !settings.isGeminiNotesSeen();
	}

	/**
	 * Remembers that the notes were shown, once a message is sent below them. Until then they
	 * come back, so opening the panel by accident does not use up their one showing.
	 */
	private void geminiNotesSeen() {
		if (!geminiNotesDue()) {
			return;
		}
		settings.setGeminiNotesSeen(true);
		try {
			settings.save(settingsFolder);
		} catch (IOException e) {
			LOG.log(java.util.logging.Level.FINE, "the notes on Gemini will be shown again", e);
		}
	}

	/** Follows a link in the conversation: undo, redo, an example question, or a web page. */
	private void link(String href) {
		if (href == null) {
			return;
		}
		if (!href.startsWith(LINK)) {
			browse(href);
			return;
		}
		String[] what = href.substring(LINK.length()).split("/", 2);
		if ("new".equals(what[0])) {
			if (!busy && targets.create() != null) {
				status.setText(text("newReady"));
			}
			return;
		}
		if ("clear".equals(what[0])) {
			boolean current = parts.stream().anyMatch(part -> part instanceof Assistant.Shown && isCurrent(part)
					&& what.length > 1 && what[1].equals(String.valueOf(((Assistant.Shown) part).getId())));
			if (!busy && current) {
				status.setText(text(assistant.clearShown() ? "evidenceCleared" : "clearFailed"));
			}
			return;
		}
		if ("open".equals(what[0])) {
			if (!busy) {
				targets.open();
			}
			return;
		}
		if (what.length < 2) {
			return;
		}
		if ("lesson".equals(what[0])) {
			startLesson(what[1]);
			return;
		}
		Assistant.Change change = changes.get(Integer.valueOf(what[1]));
		if (change == null || busy || assistant == null) {
			return;
		}
		if ("undo".equals(what[0])) {
			undo(change);
		} else if ("redo".equals(what[0])) {
			redo(change);
		}
	}

	/**
	 * Takes back a change. If the user changed the network after it, the card cannot take it
	 * back alone (it would take their edit too): the status line says to use Edit &gt; Undo.
	 */
	void undo(Assistant.Change change) {
		if (!change.isUndone() && !assistant.undo(change)) {
			// the change's own window decides (#1368): it may not be the current target
			status.setText(text(assistant.isEditable(change) ? "undoBlocked" : "compiledMode"));
		} else {
			status.setText(" ");
		}
		render();
	}

	/** Puts back an undone change, if nothing was done after the undo. */
	void redo(Assistant.Change change) {
		if (change.isUndone() && !assistant.redo(change)) {
			// the change's own window decides (#1368): it may not be the current target
			status.setText(text(assistant.isEditable(change) ? "redoBlocked" : "compiledMode"));
		} else {
			status.setText(" ");
		}
		render();
	}

	/** One call to the engine, off the Swing thread. */
	private interface Work {
		Assistant.Turn call() throws ChatClient.ChatException;
	}

	private void run(final Work work) {
		geminiNotesSeen();
		setBusy(true);
		if (assistant != null) {
			assistant.setListener(live());
		}
		new SwingWorker<Void, Void>() {
			@Override
			protected Void doInBackground() {
				Assistant.Turn turn = null;
				String error = null;
				try {
					turn = work.call();
				} catch (ChatClient.ChatException e) {
					error = failure(e);
				} catch (RuntimeException | Error e) {
					// as done() reported it: the panel must not stay busy
					error = String.valueOf(e);
				}
				// #930: not in done(). SwingWorker delivers done() through Swing's shared,
				// timer-driven queue, which can run it before the parts this turn already posted
				// with invokeLater (a card could land after the answer). Posted from here, the end
				// of the turn queues behind every part of it.
				final Assistant.Turn ended = turn;
				final String failed = error;
				SwingUtilities.invokeLater(() -> finish(ended, failed));
				return null;
			}
		}.execute();
	}

	/** Why a turn failed. In the user's language if the cure is a setting (#2940, #3154). */
	private String failure(ChatClient.ChatException e) {
		if (e.getCause() instanceof Transport.RedirectException) {
			return text("redirected", ((Transport.RedirectException) e.getCause()).getTarget());
		}
		if (e instanceof ChatClient.CutRequestException) {
			ChatClient.CutRequestException cut = (ChatClient.CutRequestException) e;
			return text("contextTooSmall", cut.getRead(), cut.getSent(), cut.getNeeded());
		}
		if (e instanceof ChatClient.ModelTooLargeException) {
			ChatClient.ModelTooLargeException large = (ChatClient.ModelTooLargeException) e;
			return large.getComputer() == null ? text("modelTooLarge", large.getModel(), large.getContext())
					: text("modelTooLargeThere", large.getModel(), large.getContext(), large.getComputer());
		}
		if (e instanceof ChatClient.SlowLoadException) {
			return text("modelSlowToLoad", ((ChatClient.SlowLoadException) e).getModel(), ChatClient.CHAT_TIMEOUT_MS / 1000);
		}
		return e.getMessage();
	}

	/**
	 * Ends a turn on the Swing thread, after every part the turn posted (#930): the panel is no
	 * longer busy, then the answer or the error is shown.
	 *
	 * @param turn  the turn, or null if it failed
	 * @param error why it failed, or null
	 */
	private void finish(Assistant.Turn turn, String error) {
		setBusy(false);
		if (error != null) {
			log.error(error);
			note(text("error", error));
		} else if (turn != null) {
			log.answer(turn);
			show(turn);
		}
	}

	/** While busy, the send button is the Stop button (issue #723). */
	private void setBusy(boolean busy) {
		this.busy = busy;
		if (!busy && settings.getProvider() != null && settings.getProvider().isLocal()
				&& place(settings.getBaseUrl(), settings.getModel()) == OllamaModels.Place.UNKNOWN) {
			askWhereItRuns(); // Ollama may have been started, or have got the model, since (#3479)
		}
		input.setEnabled(!busy);
		sendButton.setEnabled(true);
		sendButton.setText(busy ? "\u25A0" : "\u2191"); // a square to stop, an up arrow to send
		String name = text(busy ? "stop" : "send");
		sendButton.setToolTipText(busy ? text("stopHint") : name);
		sendButton.getAccessibleContext().setAccessibleName(name);
		applyButton.setEnabled(!busy);
		rejectButton.setEnabled(!busy);
		// Save waits for the answer: a half-written turn is not a conversation to share (#1876)
		saveButton.setEnabled(!busy);
		saveItem.setEnabled(!busy);
		saveButton.setToolTipText(text(busy ? "saveBusyHint" : "saveChatHint"));
		saveItem.setToolTipText(busy ? text("saveBusyHint") : null);
		nextButton.setEnabled(!busy);
		status.setText(busy ? text("thinking") : " ");
		if (!busy) {
			draft = null;
			pendingDraft = null;
		}
	}

	/**
	 * The listener that puts each part of a turn in the conversation as it happens (issue #711):
	 * what the model says it is about to do, each tool that ran, each change and each piece of
	 * evidence shown in the window. A walkthrough reads step by step, in time with the window.
	 */
	private Assistant.Listener live() {
		final Assistant owner = assistant;
		return new Assistant.Listener() {
			public void note(final String text) {
				later(() -> parts.add("<div class='msg'>" + markdown(text) + "</div>"));
			}

			public void step(final Assistant.Step step) {
				if (step.isOk() && "suggest_cpt".equals(step.getTool()) && step.getData() != null) {
					// #919: the user decides on these numbers, so they see the table, not a tool line
					later(() -> parts.add(suggestion(step.getData())));
					return;
				}
				later(() -> parts.add("<div class='steps'><div class='step'>" + (step.isOk() ? "&#10003; " : "&#10007; ")
						+ escape(step.isOk() ? text("ran", step.getTool()) : text("failed", step.getTool()))
						+ " &middot; " + escape(step.getSummary()) + "</div></div>"));
			}

			public void change(final Assistant.Change change) {
				later(() -> {
					owners.put(change, owner);
					if (owner == assistant) { // else the conversation ended while this turn ran
						changes.put(change.getId(), change);
					}
					parts.add(change);
				});
			}

			public void shown(final Assistant.Shown shown) {
				later(() -> {
					if (owner == assistant) {
						owners.put(shown, target);
					}
					parts.add(shown);
				});
			}

			/**
			 * The reply being written (#723). Drafts come with every few words, so the newest one
			 * is kept and at most one redraw for it is queued; "" drops the draft, in order with
			 * the other parts.
			 */
			public void draft(final String text) {
				if (text == null || text.isEmpty()) {
					pendingDraft = null;
					later(() -> draft = null);
					return;
				}
				pendingDraft = text;
				if (!draftQueued.getAndSet(true)) {
					SwingUtilities.invokeLater(() -> {
						draftQueued.set(false);
						String newest = pendingDraft;
						if (newest != null && busy) {
							draft = newest;
							status.setText(assistant != null && assistant.isStopping() ? text("stopping")
									: text("writing"));
							render();
						}
					});
				}
			}

			/** Adds on the Swing thread, then redraws. */
			private void later(final Runnable add) {
				SwingUtilities.invokeLater(() -> {
					add.run();
					render();
				});
			}
		};
	}

	/**
	 * Ends a turn: the answer, its flags and sources, and any proposal. What ran, the changes and
	 * the evidence shown are already in the conversation (see {@link #live()}).
	 */
	void show(Assistant.Turn turn) {
		if (turn.isStopped()) {
			note(text("stopped"));
		}
		boolean empty = turn.getText().trim().isEmpty() && turn.getUnsupportedNumbers().isEmpty()
				&& turn.getSources().isEmpty();
		if (empty && (turn.isStopped() || turn.isPaused())) {
			render(); // drops the draft
			if (turn.isPaused()) {
				nextPanel.setVisible(true);
				nextButton.requestFocusInWindow();
			}
			revalidate();
			return;
		}
		StringBuilder body = new StringBuilder("<div class='msg'>");
		if (!turn.getText().trim().isEmpty()) {
			body.append(markdown(turn.getText()));
		}
		if (!turn.getUnsupportedNumbers().isEmpty()) {
			body.append(flagBox(text("unsupportedNumbers", String.join(", ", turn.getUnsupportedNumbers()))));
		}
		if (!turn.getSources().isEmpty()) {
			body.append("<div class='step'>").append(escape(text("sources"))).append(":");
			for (String url : turn.getSources()) {
				body.append(" <a href='").append(escape(url)).append("'>").append(escape(shortUrl(url))).append("</a>");
			}
			body.append("</div>");
		}
		parts.add(body.append("</div>").toString());
		render();
		if (turn.getProposal() != null && assistant == null) {
			note(text("proposalDropped")); // the conversation ended while this turn ran
		} else if (turn.getProposal() != null) {
			StringBuilder list = new StringBuilder("<html>");
			for (ChatClient.ToolCall call : turn.getProposal().getCalls()) {
				list.append("&bull; ").append(escape(describe(call, null))).append("<br>");
			}
			proposalList.setText(list.append("</html>").toString());
			applyButton.setToolTipText(target.getWorkspace().isEditable() ? null : text("compiledMode"));
			proposalPanel.setVisible(true);
			input.setEnabled(false);
			sendButton.setEnabled(false);
		}
		if (turn.isPaused()) {
			// a paused turn may still carry the turn's sources or a flagged number: Next all the same
			nextPanel.setVisible(true);
			nextButton.requestFocusInWindow();
		}
		revalidate();
	}

	/**
	 * A change, as a card: what changed in plain words, with Undo (or Redo once undone). Shown in
	 * red if it removed something, so a deleted node is hard to miss; greyed when undone.
	 */
	String card(Assistant.Change change) {
		boolean undone = change.isUndone();
		boolean removes = false;
		StringBuilder lines = new StringBuilder();
		List<JSONObject> results = change.getResults();
		for (int i = 0; i < change.getCalls().size(); i++) {
			ChatClient.ToolCall call = change.getCalls().get(i);
			boolean removal = call.getName().startsWith("remove_");
			removes |= removal;
			lines.append(removal ? "&minus; " : "+ ").append(escape(describe(call, results.get(i)))).append("<br>");
		}
		String kind = undone ? "undone" : removes ? "removed" : "changed";
		Color[] colours = cardColours(kind);
		// Swing's HTML view ignores CSS padding and multiple classes on tables: attributes it is
		String style = " style='color: " + hex(colours[1], "#000000") + "'";
		StringBuilder ret = new StringBuilder("<table class='card' data-kind='").append(kind)
				.append("' width='100%' cellspacing='0' cellpadding='6' bgcolor='").append(hex(colours[0], "#eeeeee"))
				.append("'><tr><td").append(style).append("><b>").append(undone ? "&#8630; " : "&#10022; ")
				.append(escape(text(undone ? "changeUndone" : "changed"))).append("</b></td><td align='right'>");
		if (change.isUndoable() && isCurrent(change)) {
			String action = undone ? "redo" : "undo";
			ret.append(pill(LINK + action + '/' + change.getId(), text(action), colours[0]));
		} else if (change.isUndoable()) {
			lines.append("<i>").append(escape(text(undone ? "oldRedo" : "oldUndo"))).append("</i><br>");
		}
		ret.append("</td></tr><tr><td colspan='2' class='cardbody'").append(style).append(">").append(lines)
				.append("</td></tr></table>");
		return ret.toString();
	}

	/**
	 * Evidence shown in the window, as a blue card (issue #711): what was observed and cleared,
	 * with a Clear link that takes the window back to the priors.
	 */
	String shownCard(Assistant.Shown shown) {
		StringBuilder lines = new StringBuilder();
		JSONObject evidence = shown.getEvidence();
		for (String node : new java.util.TreeSet<String>(evidence.keySet())) {
			lines.append("&#9679; ").append(escape(evidenceLine(shown, node))).append("<br>");
		}
		for (String node : shown.getCleared()) {
			lines.append("&#9675; ").append(escape(text("clearedLine", node))).append("<br>");
		}
		if (lines.length() == 0) {
			lines.append(escape(text("noEvidence"))).append("<br>");
		}
		Color[] colours = cardColours("shown");
		String style = " style='color: " + hex(colours[1], "#000000") + "'";
		StringBuilder ret = new StringBuilder("<table class='card' data-kind='shown' width='100%' cellspacing='0' "
				+ "cellpadding='6' bgcolor='").append(hex(colours[0], "#eeeeee")).append("'><tr><td").append(style)
				.append("><b>&#9673; ").append(escape(text("shown"))).append("</b></td><td align='right'>");
		String old = ""; // below the bars: the evidence and what follows from it belong together
		if (evidence.length() > 0 && !isCurrent(shown)) {
			old = "<i>" + escape(text("oldClear")) + "</i>";
		} else if (evidence.length() > 0) {
			ret.append(pill(LINK + "clear/" + shown.getId(), text("clearEvidence"), colours[0]));
		}
		ret.append("</td></tr><tr><td colspan='2' class='cardbody'").append(style).append(">").append(lines)
				.append(bars(shown, colours)).append(old).append("</td></tr></table>");
		return ret.toString();
	}

	/**
	 * @return one finding of a card: <i>Rain = yes</i>, <i>Rain is not "yes"</i> (#3775), <i>Rain: uncertain evidence</i> (#4361), or what
	 *         was observed of a number in the window's words: <i>Heat = 85 °C</i>, <i>Heat: 80 °C or more</i>
	 */
	private String evidenceLine(Assistant.Shown shown, String node) {
		Object given = shown.getEvidence().get(node);
		Finding finding;
		try {
			finding = Finding.parse(node, given);
		} catch (ActionException e) {
			// the forms that only the window has (#4361)
			String not = given instanceof JSONObject ? ((JSONObject) given).optString("not", null) : null;
			return not != null ? text("evidenceNotAndUncertainLine", node, not) : text("evidenceUncertainLine", node);
		}
		if (finding.getKind() == Finding.Kind.NOT_STATE) {
			return text("evidenceNotLine", node, finding.getState());
		}
		NumericFinding number = finding.getNumeric();
		if (number == null) {
			return finding.getKind() == Finding.Kind.STATE ? text("evidenceLine", node, finding.getState()) : text("evidenceUncertainLine", node);
		}
		String words = NumberTexts.observed(number, NumericType.REAL.withUnit(shown.getUnit(node)));
		return text(number.isValue() ? "evidenceLine" : "evidenceRangeLine", node, words);
	}

	/** Most targets drawn as bars in a shown card; more would crowd it (a show with no targets lists every node). */
	static final int MAX_BARS = 4;

	/**
	 * The targets' probabilities after a show, as small bars (issue #718): for each node that is
	 * not part of the evidence, its first state, e.g. "L = yes" and 48.9%. The numbers are the
	 * workspace's own posteriors. Empty when there are none, or more than {@link #MAX_BARS}.
	 */
	String bars(Assistant.Shown shown, Color[] colours) {
		JSONArray posteriors = shown.getPosteriors();
		List<JSONObject> rows = new ArrayList<JSONObject>();
		for (int i = 0; i < posteriors.length(); i++) {
			JSONObject p = posteriors.getJSONObject(i);
			if (!shown.getEvidence().has(p.optString("node")) && p.optJSONArray("probabilities") != null
					&& p.getJSONArray("probabilities").length() > 0 && !p.getJSONArray("probabilities").isNull(0) // an impossible option (#3490)
					&& p.optJSONArray("states") != null) {
				rows.add(p);
			}
		}
		if (rows.isEmpty() || rows.size() > MAX_BARS) {
			return "";
		}
		java.text.NumberFormat percent = java.text.NumberFormat.getPercentInstance(locale);
		percent.setMinimumFractionDigits(1);
		percent.setMaximumFractionDigits(1);
		String track = hex(mix(colours[0], UIManager.getColor("Label.foreground"), 0.10), "#dddddd");
		String fill = hex(mix(colours[1], colours[0], 0.15), "#2f6fd6");
		StringBuilder ret = new StringBuilder("<table class='bars' width='100%' cellspacing='0' cellpadding='2'>");
		for (JSONObject p : rows) {
			double value = Math.max(0, Math.min(1, p.getJSONArray("probabilities").getDouble(0)));
			int width = (int) Math.round(value * 100);
			ret.append("<tr><td width='34%'>").append(escape(text("evidenceLine", p.getString("node"),
					p.getJSONArray("states").getString(0)))).append("</td><td width='50%'>")
					.append("<table width='100%' cellspacing='0' cellpadding='0' bgcolor='").append(track).append("'><tr>");
			// Swing draws a cell with width 0% at its content's width: leave it out instead
			if (width > 0) {
				ret.append("<td width='").append(width).append("%' bgcolor='").append(fill).append("' class='bar'>&nbsp;</td>");
			}
			if (width < 100) {
				ret.append("<td class='bar'>&nbsp;</td>");
			}
			ret.append("</tr></table></td><td align='right' width='16%'>").append(escape(percent.format(value)))
					.append("</td></tr>");
		}
		return ret.append("</table>").toString();
	}

	/**
	 * A link drawn as a small button (issue #718): a soft 1-pixel frame around the link, a third
	 * of the way from the card's colour to the text colour. Swing's HTML view has no rounded corners or CSS borders on links, so the
	 * frame is a table in a table.
	 */
	static String pill(String href, String label, Color background) {
		Color frame = mix(background, UIManager.getColor("Label.foreground"), 0.3);
		return "<table class='pill' cellspacing='0' cellpadding='1' bgcolor='" + hex(frame, "#bbbbbb")
				+ "'><tr><td><table cellspacing='0' cellpadding='2' bgcolor='" + hex(background, "#ffffff")
				+ "'><tr><td>&nbsp;<a href='" + href + "'>" + escape(label) + "</a>&nbsp;</td></tr></table></td></tr></table>";
	}

	/**
	 * A table the assistant suggests (suggest_cpt, #919), as the user reads it before deciding:
	 * a heading that says it is not set yet, then one row per combination of the parents' states
	 * with each state's probability in percent, drawn like a Markdown table.
	 *
	 * @param table suggest_cpt's data: node, states, parents and rows (given, probabilities)
	 */
	String suggestion(JSONObject table) {
		org.json.JSONArray states = table.getJSONArray("states");
		org.json.JSONArray rows = table.getJSONArray("rows");
		boolean parents = table.optJSONArray("parents") != null && table.getJSONArray("parents").length() > 0;
		StringBuilder md = new StringBuilder("|");
		md.append(parents ? " " + text("suggestedGiven") + " |" : "");
		for (int s = 0; s < states.length(); s++) {
			md.append(' ').append(table.getString("node")).append(" = ").append(states.getString(s)).append(" |");
		}
		md.append("\n|").append(parents ? "---|" : "");
		for (int s = 0; s < states.length(); s++) {
			md.append("---:|");
		}
		for (int r = 0; r < rows.length(); r++) {
			JSONObject row = rows.getJSONObject(r);
			md.append("\n|");
			if (parents) {
				List<String> given = new ArrayList<String>();
				JSONObject config = row.getJSONObject("given");
				for (Object parent : table.getJSONArray("parents")) {
					given.add(parent + " = " + config.get(String.valueOf(parent)));
				}
				md.append(' ').append(String.join(", ", given)).append(" |");
			}
			org.json.JSONArray p = row.getJSONArray("probabilities");
			for (int s = 0; s < p.length(); s++) {
				md.append(' ').append(percent(p.getDouble(s))).append(" |");
			}
		}
		return "<div class='msg'><b>" + escape(text("suggestedTable", table.getString("node"))) + "</b>"
				+ markdown(md.toString()) + "</div>";
	}

	/** A probability in percent with at most one decimal, in the panel's language ("12.5%", "12,5%"). */
	String percent(double p) {
		java.text.NumberFormat f = java.text.NumberFormat.getNumberInstance(locale);
		f.setMaximumFractionDigits(1);
		return f.format(p * 100) + "%";
	}

	/** A flagged number (or other warning) in a tinted box, harder to miss than red text (issue #718). */
	static String flagBox(String message) {
		Color red = errorColor();
		Color tint = mix(panelBackground(), red == null ? new Color(0xb0, 0x00, 0x20) : red, 0.12);
		return "<table class='flag' width='100%' cellspacing='0' cellpadding='6' bgcolor='" + hex(tint, "#fbe9eb")
				+ "'><tr><td valign='top' width='1%'>&#9888;</td><td>" + escape(message) + "</td></tr></table>";
	}

	/** A card's background and text colours: green for a change, red for a removal, grey when undone, blue when shown. */
	private static Color[] cardColours(String kind) {
		Color fg = UIManager.getColor("Label.foreground");
		Color bg = panelBackground();
		if ("undone".equals(kind)) {
			return new Color[] { mix(bg, fg, 0.06), UIManager.getColor("Label.disabledForeground") };
		}
		Color hue = "removed".equals(kind) ? new Color(0xd0, 0x3e, 0x3e)
				: "shown".equals(kind) ? new Color(0x2f, 0x6f, 0xd6) : new Color(0x2e, 0x9d, 0x5b);
		return new Color[] { mix(bg, hue, 0.14), mix(fg, hue, 0.55) };
	}

	/**
	 * One edit in plain words, e.g. "Added node Fever (yes, no)" or "Linked B → Fever". Uses the
	 * result's real names when there is one (the core resolves labels such as "bronchitis").
	 */
	String describe(ChatClient.ToolCall call, JSONObject result) {
		JSONObject args = call.getArguments();
		JSONObject data = result == null ? new JSONObject() : result;
		String name = data.optString("name", args.optString("name", ""));
		String from = data.optString("from", args.optString("from", ""));
		String to = data.optString("to", args.optString("to", ""));
		String node = data.optString("node", args.optString("node", name));
		JSONArray states = data.has("states") ? data.optJSONArray("states") : args.optJSONArray("states");
		String stateList = states == null ? "" : join(states);
		switch (call.getName()) {
		case "add_node":
			return text("did.add_node", name, stateList);
		case "remove_node":
			return text("did.remove_node", args.optString("name", name));
		case "rename_node":
			return text("did.rename_node", data.optString("oldName", args.optString("name", "")),
					data.optString("name", args.optString("new_name", "")));
		case "set_states":
			return text("did.set_states", name, stateList);
		case "add_edge":
			return text("did.add_edge", from, to);
		case "remove_edge":
			return text("did.remove_edge", from, to);
		case "set_cpt":
			return text("did.set_cpt", node);
		case "set_cpt_noisy_or":
			return text("did.set_cpt_noisy_or", node);
		case "set_distribution":
			return text("did.set_distribution", node, data.optString("distribution", args.optString("distribution", "")));
		case "move_node":
			return text("did.move_node", name);
		case "layout_network":
			return text("did.layout_network");
		// the edit tools the model has had since #862 (issue #1570)
		case "rename_network":
			return text("did.rename_network", args.optString("name", name));
		case "set_explanation":
			return text(args.optBoolean("explanation", true) ? "did.set_explanation" : "did.unset_explanation", name);
		case "set_hierarchy": {
			// an empty list removes every folder; anything else replaces them
			JSONArray items = args.optJSONArray("hierarchy");
			return text(items == null || items.length() == 0 ? "did.clear_hierarchy" : "did.set_hierarchy");
		}
		case "set_node_color": {
			// no colour puts the node back to the theme's default
			String color = args.optString("color", "");
			return color.isEmpty() ? text("did.default_node_color", name) : text("did.set_node_color", name, color);
		}
		case "set_cpt_from_counts":
			return text("did.set_cpt_from_counts", node);
		default:
			return fallback(call.getName(), node);
		}
	}

	/**
	 * Plain words for an edit tool with no text of its own, such as an action added to the
	 * registry later (#862 offers every one): "Ran tool on node", never the raw arguments
	 * (#1570).
	 * @param tool the tool's name
	 * @param node the node or name it was given, or "" if none
	 */
	String fallback(String tool, String node) {
		return node.isEmpty() ? text("did.other", tool) : text("did.other_on", tool, node);
	}

	private static String join(JSONArray values) {
		StringBuilder ret = new StringBuilder();
		for (int i = 0; i < values.length(); i++) {
			ret.append(i == 0 ? "" : ", ").append(values.opt(i));
		}
		return ret.toString();
	}

	private void hideProposal() {
		proposalPanel.setVisible(false);
		input.setEnabled(true);
		sendButton.setEnabled(true);
	}

	/** The user's message, as a tinted bubble on the right. */
	private void userMessage(String body) {
		append("<table width='100%' cellspacing='0' cellpadding='0' class='row'><tr><td width='18%'></td><td>"
				+ "<table width='100%' cellspacing='0' cellpadding='8' bgcolor='"
				+ hex(mix(panelBackground(), accentColor(), 0.16), "#e3ecff") + "'><tr><td>"
				+ escape(body).replace("\n", "<br>") + "</td></tr></table></td></tr></table>");
	}

	/** Says no network is open, with links to start one or open a file. */
	private void noNetwork() {
		append("<div class='note'>" + escape(text("noNetwork")) + "<br><a href='" + LINK + "new'>"
				+ escape(text("newNetwork")) + "</a> &nbsp; " + openLink() + "</div>");
	}

	/** The "Open a file..." link. */
	private String openLink() {
		return "<a href='" + LINK + "open'>" + escape(text("openNetwork")) + "</a>";
	}

	/**
	 * Lets the user dock or float the assistant from its header (issue #711); null hides the
	 * button.
	 */
	public void setDock(Dock dock) {
		this.dock = dock;
		updateDockButton();
	}

	/** Shows the dock button's label for where the assistant is now. */
	void updateDockButton() {
		dockButton.setVisible(dock != null);
		// a window has its own close button; a side panel needs one
		closeButton.setVisible(dock != null && dock.isDocked());
		if (dock != null) {
			dockButton.setText(text(dock.isDocked() ? "float" : "dock"));
			dockButton.setToolTipText(text(dock.isDocked() ? "floatHint" : "dockHint"));
		}
	}

	private void note(String s) {
		append("<div class='note'>" + escape(s) + "</div>");
	}

	private void append(String fragment) {
		parts.add(fragment);
		render();
	}

	/** Redraws the conversation; change cards are drawn as they are now (undone or not). */
	void render() {
		conversation.setText("<html><head><style>" + css() + "</style></head><body>" + body() + "</body></html>");
		SwingUtilities.invokeLater(this::scrollToEnd);
	}

	private String body() {
		StringBuilder ret = new StringBuilder();
		for (Object part : parts) {
			ret.append(part instanceof Assistant.Change ? card((Assistant.Change) part)
					: part instanceof Assistant.Shown ? shownCard((Assistant.Shown) part) : part);
		}
		if (draft != null) {
			// grey until it is complete: its numbers are checked then (#723)
			ret.append("<div class='draft'>").append(markdown(draft)).append("</div>");
		}
		return ret.toString();
	}

	/** Shows the end of the conversation. */
	void scrollToEnd() {
		conversation.setCaretPosition(conversation.getDocument().getLength());
		conversationScroll.validate();
		javax.swing.JScrollBar bar = conversationScroll.getVerticalScrollBar();
		bar.setValue(bar.getMaximum());
	}

	/** Pixels shown above a question's text when a turn is scrolled to its start: the padding and a gap. */
	static final int QUESTION_TOP = 8 + 14;

	/**
	 * Scrolls the conversation so the user's last message is at the top: a turn is read from
	 * its question down, so a picture of one starts there rather than at its last line (#2237).
	 * The user's messages are the {@code row} tables of {@link #userMessage(String)}; with none,
	 * the conversation scrolls to its start.
	 *
	 * @return the vertical scroll position it set, in pixels
	 */
	int scrollToLastQuestion() {
		int offset = lastQuestionOffset();
		conversationScroll.validate();
		javax.swing.JScrollBar bar = conversationScroll.getVerticalScrollBar();
		int y = 0;
		if (offset >= 0) {
			try {
				java.awt.Rectangle at = conversation.modelToView(offset); // Java 8 form of modelToView2D (#1440)
				// the offset is the text's top: the bubble's padding (8) and a gap (14) above it
				y = at == null ? 0 : Math.max(0, (int) at.getY() - QUESTION_TOP);
			} catch (javax.swing.text.BadLocationException e) {
				y = 0; // the document changed under us: the start is a safe place
			}
		}
		bar.setValue(y);
		return bar.getValue();
	}

	/** The document offset of the user's last message, or -1 when there is none. */
	private int lastQuestionOffset() {
		int ret = -1;
		java.util.Deque<javax.swing.text.Element> todo = new java.util.ArrayDeque<>();
		todo.push(conversation.getDocument().getDefaultRootElement());
		while (!todo.isEmpty()) {
			javax.swing.text.Element e = todo.pop();
			Object cls = e.getAttributes().getAttribute(javax.swing.text.html.HTML.Attribute.CLASS);
			if ("row".equals(cls) && e.getStartOffset() > ret) {
				ret = e.getStartOffset();
			}
			for (int i = 0; i < e.getElementCount(); i++) {
				todo.push(e.getElement(i));
			}
		}
		return ret;
	}

	/** A path for the user, with the home folder as {@code ~}. */
	static String displayPath(File file) {
		String home = System.getProperty("user.home");
		String path = file.getPath();
		return home != null && path.startsWith(home + File.separator) ? "~" + path.substring(home.length()) : path;
	}

	/** A panel as wide as its scroll pane's view, so wrapped labels wrap instead of scrolling. */
	private static final class WidthTrackingPanel extends JPanel implements javax.swing.Scrollable {
		private static final long serialVersionUID = 1L;

		WidthTrackingPanel(java.awt.LayoutManager layout) {
			super(layout);
		}

		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		public int getScrollableUnitIncrement(java.awt.Rectangle visible, int orientation, int direction) {
			return 16;
		}

		public int getScrollableBlockIncrement(java.awt.Rectangle visible, int orientation, int direction) {
			return visible.height;
		}

		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		public boolean getScrollableTracksViewportHeight() {
			return getParent() != null && getParent().getHeight() > getPreferredSize().height;
		}
	}

	/** A text area that shows its placeholder (FlatLaf's client property) in grey while empty. */
	/**
	 * The message box's scroll pane: as tall as its text, between {@link #MIN_INPUT_ROWS} and
	 * {@link #MAX_INPUT_ROWS} lines, then it scrolls (issue #711).
	 */
	static final class GrowingScroll extends JScrollPane {
		private static final long serialVersionUID = 1L;
		private final JTextArea area;

		GrowingScroll(JTextArea area) {
			super(area, VERTICAL_SCROLLBAR_AS_NEEDED, HORIZONTAL_SCROLLBAR_NEVER);
			this.area = area;
		}

		@Override
		public Dimension getPreferredSize() {
			Dimension ret = super.getPreferredSize();
			int line = area.getFontMetrics(area.getFont()).getHeight();
			Insets in = area.getInsets();
			int text = area.getWidth() > 0 ? area.getUI().getPreferredSize(area).height - in.top - in.bottom
					: line * MIN_INPUT_ROWS;
			int rows = Math.max(MIN_INPUT_ROWS, Math.min(MAX_INPUT_ROWS, (text + line - 1) / line));
			ret.height = rows * line + in.top + in.bottom + getInsets().top + getInsets().bottom;
			return ret;
		}
	}

	private static final class PlaceholderTextArea extends JTextArea {
		private static final long serialVersionUID = 1L;

		PlaceholderTextArea() {
			super(2, 30);
		}

		@Override
		protected void paintComponent(java.awt.Graphics g) {
			super.paintComponent(g);
			Object placeholder = getClientProperty(FlatClientProperties.PLACEHOLDER_TEXT);
			if (getDocument().getLength() == 0 && placeholder != null) {
				java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
				g2.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,
						java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
				g2.setColor(UIManager.getColor("Label.disabledForeground"));
				g2.setFont(getFont());
				Insets in = getInsets();
				g2.drawString(placeholder.toString(), in.left, in.top + g2.getFontMetrics().getAscent());
				g2.dispose();
			}
		}
	}

	/** A rounded outline; the component's background is painted inside it with the same corners. */
	static final class RoundedBorder extends javax.swing.border.AbstractBorder {
		private static final long serialVersionUID = 1L;
		private final Color color;
		private final int arc;

		RoundedBorder(Color color, int arc) {
			this.color = color;
			this.arc = arc;
		}

		@Override
		public void paintBorder(java.awt.Component c, java.awt.Graphics g, int x, int y, int width, int height) {
			java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
			g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
			// clear the square corners outside the curve to the parent's colour, then the outline
			if (c.getParent() != null) {
				java.awt.geom.Area corners = new java.awt.geom.Area(new java.awt.Rectangle(x, y, width, height));
				corners.subtract(new java.awt.geom.Area(
						new java.awt.geom.RoundRectangle2D.Float(x, y, width - 1, height - 1, arc, arc)));
				g2.setColor(c.getParent().getBackground());
				g2.fill(corners);
			}
			g2.setColor(color);
			g2.draw(new java.awt.geom.RoundRectangle2D.Float(x, y, width - 1, height - 1, arc, arc));
			g2.dispose();
		}

		@Override
		public Insets getBorderInsets(java.awt.Component c) {
			return new Insets(1, 1, 1, 1);
		}
	}

	/** Paints a label's background as a pill (outside FlatLaf, labels have square corners). */
	private static final class RoundedLabelHolder extends JPanel {
		private static final long serialVersionUID = 1L;
		private final JLabel label;

		RoundedLabelHolder(JLabel label) {
			super(new BorderLayout());
			this.label = label;
			label.setOpaque(false);
			setOpaque(false);
			add(label);
		}

		@Override
		protected void paintComponent(java.awt.Graphics g) {
			java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
			g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(label.getBackground());
			g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
			g2.dispose();
		}
	}

	/** Colours from the look and feel, so the panel follows the light and dark themes. */
	private String css() {
		Font font = UIManager.getFont("Label.font");
		int size = font == null ? 13 : font.getSize();
		String family = font == null ? "SansSerif" : font.getFamily();
		Color fg = UIManager.getColor("Label.foreground");
		Color bg = panelBackground();
		Color muted = UIManager.getColor("Label.disabledForeground");
		return "body { font-family: '" + family + "'; font-size: " + size + "pt; color: " + hex(fg, "#000000")
				+ "; background: " + hex(bg, "#ffffff") + "; margin: 4px 6px 4px 2px; }"
				+ " p { margin-top: 0; margin-bottom: 6px; } ul, ol { margin-top: 0; margin-bottom: 6px; margin-left: 18px; }"
				+ " h1, h2, h3, h4 { font-size: " + (size + 1) + "pt; margin-top: 4px; margin-bottom: 4px; }"
				+ " .steps { margin-bottom: 6px; } .msg { margin-bottom: 10px; } .row { margin-bottom: 10px; }"
				+ " .note { color: " + hex(muted, "#777777") + "; margin-bottom: 8px; }"
				+ " .step { color: " + hex(muted, "#777777") + "; font-size: " + (size - 1) + "pt; margin-bottom: 3px; }"
				+ " .draft { color: " + hex(muted, "#777777") + "; margin-bottom: 10px; }"
				+ " .flag { color: " + hex(errorColor(), "#b00020") + "; margin-bottom: 6px; }"
				+ " .card { margin-bottom: 12px; } .cardbody { font-size: " + (size - 1) + "pt; }"
				+ " table.md { margin-top: 2px; margin-bottom: 8px; } table.md th { text-align: left; font-weight: bold; }"
				+ " .code { margin-bottom: 8px; } pre { margin-top: 0; margin-bottom: 0; font-family: Monospaced; }"
				+ " .lang { color: " + hex(muted, "#777777") + "; font-size: " + (size - 2) + "pt; margin-bottom: 4px; }"
				+ " .bars { margin-top: 4px; } .bar { font-size: " + Math.max(6, size - 6) + "pt; }"
				+ " a { color: " + hex(linkColor(), "#2962ff") + "; text-decoration: none; }"
				+ " code { font-family: Monospaced; }";
	}

	/** Markdown with tables (GitHub style); raw HTML from the model is shown as text. */
	private static final Parser MARKDOWN = Parser.builder().extensions(Collections.singletonList(TablesExtension.create()))
			.build();
	private static final HtmlRenderer HTML = HtmlRenderer.builder()
			.extensions(Collections.singletonList(TablesExtension.create())).escapeHtml(true).softbreak("<br>").build();

	/**
	 * The model's Markdown as HTML that Swing's HTML 3.2 view shows well: paragraphs, bold,
	 * italics, code, lists, headings, links and tables (issue #702). Raw HTML is escaped.
	 */
	static String markdown(String s) {
		String html = HTML.render(MARKDOWN.parse(s == null ? "" : s));
		html = html.replace("<strong>", "<b>").replace("</strong>", "</b>").replace("<em>", "<i>")
				.replace("</em>", "</i>").replace("<thead>", "").replace("</thead>", "").replace("<tbody>", "")
				.replace("</tbody>", "").replaceAll("<(th|td) align=\"(left|right|center)\">", "<$1 align='$2'>");
		return codeBlocks(tables(html)).trim();
	}

	/** A cell that holds only a number, a percentage or a probability ("5.5%", "0.055", "-3"). */
	private static final java.util.regex.Pattern NUMBER_CELL = java.util.regex.Pattern
			.compile("<td>\\s*[-+\u2212]?[0-9][0-9.,]*\\s*%?\\s*</td>");

	/**
	 * Markdown tables as Swing can draw them well (issue #718): full width, with a shaded header
	 * row (no frame: Swing drops the bottom edge of a framed table), striped rows, padding, and numbers aligned right when the
	 * Markdown didn't say. All as HTML attributes, which Swing's HTML 3.2 view honours where it
	 * ignores most CSS on tables.
	 */
	static String tables(String html) {
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("<table>(.*?)</table>", java.util.regex.Pattern.DOTALL)
				.matcher(html);
		StringBuffer ret = new StringBuffer();
		Color bg = panelBackground();
		Color fg = UIManager.getColor("Label.foreground");
		String header = hex(mix(bg, fg, 0.10), "#e8e8e8");
		String stripe = hex(mix(bg, fg, 0.04), "#f6f6f6");
		String plain = hex(bg, "#ffffff");
		while (m.find()) {
			StringBuilder rows = new StringBuilder();
			java.util.regex.Matcher row = java.util.regex.Pattern.compile("<tr>(.*?)</tr>", java.util.regex.Pattern.DOTALL)
					.matcher(m.group(1));
			int body = 0;
			while (row.find()) {
				String cells = row.group(1);
				boolean head = cells.contains("<th");
				String colour = head ? header : body++ % 2 == 1 ? stripe : plain;
				java.util.regex.Matcher number = NUMBER_CELL.matcher(cells);
				StringBuffer aligned = new StringBuffer();
				while (number.find()) {
					number.appendReplacement(aligned,
							java.util.regex.Matcher.quoteReplacement(number.group().replaceFirst("<td>", "<td align='right'>")));
				}
				number.appendTail(aligned);
				rows.append("<tr bgcolor='").append(colour).append("'>").append(aligned).append("</tr>\n");
			}
			m.appendReplacement(ret, java.util.regex.Matcher.quoteReplacement(
					"<table class='md' width='100%' cellspacing='0' cellpadding='5' bgcolor='" + plain + "'>\n"
							+ rows + "</table>"));
		}
		m.appendTail(ret);
		return ret.toString();
	}

	/**
	 * Fenced code as a shaded box with its language, if given, above it (issue #718). Long lines
	 * still don't wrap: HTML 3.2 has no scrolling box.
	 */
	static String codeBlocks(String html) {
		java.util.regex.Matcher m = java.util.regex.Pattern
				.compile("<pre><code(?: class=\"language-([^\"]+)\")?>(.*?)</code></pre>", java.util.regex.Pattern.DOTALL)
				.matcher(html);
		StringBuffer ret = new StringBuffer();
		Color bg = panelBackground();
		Color fg = UIManager.getColor("Label.foreground");
		String shade = hex(mix(bg, fg, 0.07), "#f0f0f0");
		while (m.find()) {
			String language = m.group(1) == null ? "" : "<div class='lang'>" + m.group(1) + "</div>";
			m.appendReplacement(ret, java.util.regex.Matcher.quoteReplacement(
					"<table class='code' width='100%' cellspacing='0' cellpadding='8' bgcolor='" + shade + "'><tr><td>"
							+ language + "<pre>" + m.group(2) + "</pre></td></tr></table>"));
		}
		m.appendTail(ret);
		return ret.toString();
	}

	/** HTML escaping for text shown in the conversation. */
	static String escape(String s) {
		return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("'", "&#39;")
				.replace("\"", "&quot;");
	}

	private static String shortUrl(String url) {
		String s = url.replaceFirst("^https?://[^/]+", "");
		return s.length() > 40 ? s.substring(0, 40) + "…" : s;
	}

	/** A computer's name for the line in the chat: a long one is cut in the middle (#3475). */
	static String shortened(String host) {
		return host.length() <= HOST_LENGTH ? host
				: host.substring(0, HOST_LENGTH / 2) + "…" + host.substring(host.length() - HOST_LENGTH / 2 + 1);
	}

	private static String hex(Color c, String fallback) {
		return c == null ? fallback : String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
	}

	/** {@code a} moved {@code t} of the way to {@code b} (0 is a, 1 is b), for tints that suit both themes. */
	static Color mix(Color a, Color b, double t) {
		if (a == null) {
			return b;
		}
		if (b == null) {
			return a;
		}
		return new Color((int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
				(int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
				(int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
	}

	private static Color panelBackground() {
		Color c = UIManager.getColor("Panel.background");
		return c != null ? c : Color.WHITE;
	}

	private static Color fieldBackground() {
		Color c = UIManager.getColor("TextArea.background");
		return c != null ? c : Color.WHITE;
	}

	private static Color borderColor() {
		Color c = UIManager.getColor("Component.borderColor");
		return c != null ? c : Color.GRAY;
	}

	private static Color linkColor() {
		Color c = UIManager.getColor("Component.linkColor");
		return c != null ? c : new Color(0x29, 0x62, 0xff);
	}

	private static Color accentColor() {
		Color c = UIManager.getColor("Component.accentColor");
		return c != null ? c : linkColor();
	}

	private static Color errorColor() {
		Color c = UIManager.getColor("Component.error.focusedBorderColor");
		return c != null ? c : new Color(0xb0, 0x00, 0x20);
	}

	/**
	 * Save conversation (#1724): asks which parts to include and where, writes the files, then
	 * says where they are and offers to open the folder or report to the team. Nothing is sent:
	 * the report opens a GitHub issue form in the browser and asks the user to attach the files.
	 */
	void saveConversation() {
		if (busy) {
			return;
		}
		if (log.isEmpty()) {
			JOptionPane.showMessageDialog(this, text("saveNothing"), text("saveTitle"), JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		JCheckBox networks = new JCheckBox(text("saveNetworks"), true);
		JCheckBox sources = new JCheckBox(text("saveSources"), true);
		JCheckBox prompt = new JCheckBox(text("saveSystemPrompt"), false);
		final File[] folder = { conversationsFolder() };
		final JLabel where = new JLabel(homeRelative(folder[0]));
		JButton change = new JButton(text("saveChange"));
		change.addActionListener(e -> {
			javax.swing.JFileChooser chooser = new javax.swing.JFileChooser(folder[0]);
			chooser.setFileSelectionMode(javax.swing.JFileChooser.DIRECTORIES_ONLY);
			if (chooser.showOpenDialog(this) == javax.swing.JFileChooser.APPROVE_OPTION) {
				folder[0] = chooser.getSelectedFile();
				where.setText(homeRelative(folder[0]));
			}
		});
		JPanel form = saveForm(networks, sources, prompt, where, change);
		if (choose(saveOptionPane(form), text("saveTitle")) != 0) {
			return;
		}
		unbbayes.assistant.ConversationExport.Parts parts = new unbbayes.assistant.ConversationExport.Parts();
		parts.networks = networks.isSelected();
		parts.sources = sources.isSelected();
		parts.systemPrompt = prompt.isSelected();
		unbbayes.assistant.ConversationExport.Saved saved;
		try {
			saved = saveConversationTo(folder[0], parts);
		} catch (IOException e) {
			JOptionPane.showMessageDialog(this, text("saveFailed", e.getMessage()), text("saveTitle"),
					JOptionPane.ERROR_MESSAGE);
			return;
		}
		int next = choose(savedOptionPane(saved.files().size(), folder[0]), text("savedTitle"));
		if (next == 0) {
			openFolder(folder[0]);
		} else if (next == 1) {
			report(folder[0], saved);
		}
	}

	/**
	 * Report to the team (#1876): opens the folder first, then the issue form, so the files can
	 * be dragged from one to the other. The default folder is a dot folder, hidden in Finder and
	 * in the browser's file picker, so opening it is the way to find the files.
	 */
	void report(File folder, unbbayes.assistant.ConversationExport.Saved saved) {
		openFolder(folder);
		browse(reportUrl(saved));
	}

	/** Opens {@code folder}; when that fails, says where it is, with a Copy path button (#1876). */
	private void openFolder(File folder) {
		try {
			opener.open(folder);
		} catch (Exception e) {
			pathNotice.accept(folder);
		}
	}

	/** The folder's full path in a message, with a button that copies it to the clipboard. */
	private void showPath(File folder) {
		Object[] options = { text("copyPath"), text("savedClose") };
		int choice = JOptionPane.showOptionDialog(this, text("openFolderFailed", folder.getPath()),
				text("savedTitle"), JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
		if (choice == 0) {
			java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
					.setContents(new java.awt.datatransfer.StringSelection(folder.getPath()), null);
		}
	}

	/** The save dialog: its body, then Save and Cancel (#1724). */
	JOptionPane saveOptionPane(JPanel form) {
		return new JOptionPane(form, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION, null,
				new Object[] { text("saveDo"), text("cancel") }, text("saveDo"));
	}

	/** The message after saving: how many files and where, then Open folder, Report and Close. */
	JOptionPane savedOptionPane(int files, File folder) {
		Object[] options = { text("savedOpen"), text("savedReport"), text("savedClose") };
		return new JOptionPane(text("saved", files, homeRelative(folder)), JOptionPane.INFORMATION_MESSAGE,
				JOptionPane.DEFAULT_OPTION, null, options, options[2]);
	}

	/**
	 * Shows {@code pane} as a modal dialog titled {@code title}, as
	 * {@link JOptionPane#showOptionDialog} does.
	 *
	 * @return the index of the option chosen, or -1 when the dialog was closed
	 */
	private int choose(JOptionPane pane, String title) {
		javax.swing.JDialog dialog = pane.createDialog(this, title);
		dialog.setVisible(true);
		dialog.dispose();
		Object value = pane.getValue();
		Object[] options = pane.getOptions();
		for (int i = 0; options != null && i < options.length; i++) {
			if (options[i].equals(value)) {
				return i;
			}
		}
		return -1;
	}

	/** The save dialog's body: what the export holds, a box per optional part, and the folder. */
	private JPanel saveForm(JCheckBox networks, JCheckBox sources, JCheckBox prompt, JLabel where, JButton change) {
		JPanel form = new JPanel();
		form.setLayout(new javax.swing.BoxLayout(form, javax.swing.BoxLayout.Y_AXIS));
		JLabel intro = new JLabel("<html><body style='width: 320px'>" + escape(text("saveIntro")) + "</body></html>");
		intro.setAlignmentX(0f);
		form.add(intro);
		form.add(javax.swing.Box.createVerticalStrut(8));
		for (JCheckBox box : new JCheckBox[] { networks, sources, prompt }) {
			box.setAlignmentX(0f);
			form.add(box);
		}
		form.add(javax.swing.Box.createVerticalStrut(8));
		JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		row.setAlignmentX(0f);
		row.add(new JLabel(text("saveFolder") + ":"));
		row.add(where);
		row.add(change);
		form.add(row);
		return form;
	}

	/**
	 * Writes the conversation into {@code folder} (#1724): the network now is read from the
	 * conversation's workspace, the key and the home folder are kept out.
	 */
	unbbayes.assistant.ConversationExport.Saved saveConversationTo(File folder,
			unbbayes.assistant.ConversationExport.Parts parts) throws IOException {
		String after = target == null ? null : target.getWorkspace().networkText();
		String prompt = assistant == null ? null : assistant.getMessages().get(0).optString("content", null);
		unbbayes.assistant.ConversationExport export = new unbbayes.assistant.ConversationExport(log,
				unbbayes.assistant.ConversationExport.Info.of(settings, stepBox.isSelected(), unbbayesVersion(), locale),
				parts, prompt, after, settings);
		return export.save(folder, unbbayes.assistant.ConversationExport.baseName(System.currentTimeMillis()));
	}

	/** Where conversations are saved unless the user picks another folder. */
	static File conversationsFolder() {
		return new File(AssistantSettings.defaultFolder(), "conversations");
	}

	/** The UnBBayes version from application.properties, or null. */
	private static String unbbayesVersion() {
		try {
			return unbbayes.util.ApplicationPropertyHolder.getProperty().getProperty("version");
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** {@code path} with the home folder written as {@code ~}, for messages. */
	static String homeRelative(File path) {
		String home = System.getProperty("user.home");
		String p = path.getPath();
		return home != null && p.startsWith(home) ? "~" + p.substring(home.length()) : p;
	}

	/**
	 * A prefilled GitHub issue form for a saved conversation (#1724). It names the model and the
	 * files to attach, never their folder; the user writes what happened and attaches the files.
	 */
	String reportUrl(unbbayes.assistant.ConversationExport.Saved saved) {
		StringBuilder names = new StringBuilder();
		for (File f : saved.files()) {
			names.append(names.length() == 0 ? "" : ", ").append(f.getName());
		}
		String body = text("reportBody", settings.getModel(), String.valueOf(unbbayesVersion()), names.toString());
		try {
			return "https://github.com/UnBBayes/unbbayes/issues/new?labels="
					+ java.net.URLEncoder.encode("project:assistant", "UTF-8") + "&title="
					+ java.net.URLEncoder.encode(text("reportTitle"), "UTF-8").replace("+", "%20") + "&body="
					+ java.net.URLEncoder.encode(body, "UTF-8").replace("+", "%20");
		} catch (java.io.UnsupportedEncodingException e) {
			throw new IllegalStateException(e); // UTF-8 is always there
		}
	}

	private void browse(String url) {
		if (url == null) {
			return;
		}
		try {
			opener.browse(new URI(url));
		} catch (Exception e) {
			// no browser: nothing to do; the address is visible in the panel
		}
	}

	/** For tests: replaces how folders and pages are opened, and the notice shown when a folder can't be. */
	void setOpenerForTest(Opener opener, java.util.function.Consumer<File> pathNotice) {
		this.opener = opener;
		this.pathNotice = pathNotice;
	}

	/** For tests: the header's Save button. */
	JButton saveButtonForTest() {
		return saveButton;
	}

	/** For tests: Save on the conversation's context menu. */
	javax.swing.JMenuItem saveItemForTest() {
		return saveItem;
	}

	/** For screenshots (#1724): the save dialog's body as it first appears. */
	JPanel saveFormForTest() {
		JLabel where = new JLabel(homeRelative(conversationsFolder()));
		return saveForm(new JCheckBox(text("saveNetworks"), true), new JCheckBox(text("saveSources"), true),
				new JCheckBox(text("saveSystemPrompt"), false), where, new JButton(text("saveChange")));
	}

	/** For tests and screenshots: the conversation as HTML, change cards as they are now. */
	String getConversationHtml() {
		return body();
	}

	/** For tests: whether a proposal is shown. */
	boolean isProposalShown() {
		return proposalPanel.isVisible();
	}

	/** For tests and screenshots: types and sends a message. */
	void sendForTest(String question) {
		input.setText(question);
		send();
	}

	/** For tests: the conversation's scroll pane. */
	JScrollPane conversationScrollForTest() {
		return conversationScroll;
	}

	/**
	 * For tests: the conversation's text from the first character showing at the top of its
	 * viewport, trimmed (what a reader sees first).
	 */
	String visibleConversationTextForTest() {
		java.awt.Point top = conversationScroll.getViewport().getViewPosition();
		int from = conversation.viewToModel(new java.awt.Point(10, top.y + 10)); // Java 8 form of viewToModel2D (#1440)
		try {
			javax.swing.text.Document doc = conversation.getDocument();
			return doc.getText(Math.max(0, from), doc.getLength() - Math.max(0, from)).trim();
		} catch (javax.swing.text.BadLocationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** For tests: the y, in the conversation, of the first line of the last {@code text} in it. */
	int questionTextTopForTest(String text) {
		try {
			javax.swing.text.Document doc = conversation.getDocument();
			int at = doc.getText(0, doc.getLength()).lastIndexOf(text);
			return conversation.modelToView(at).y; // Java 8 form of modelToView2D (#1440)
		} catch (javax.swing.text.BadLocationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** For tests: whether a call to the model is running. */
	boolean isBusy() {
		return busy;
	}

	/** For tests: presses Save on the setup screen. */
	void saveSetupForTest() {
		saveSetup();
	}

	/** For tests: the provider chosen on the setup screen. */
	Provider selectedProviderForTest() {
		return (Provider) providerBox.getSelectedItem();
	}

	/** For tests: picks a service on the setup screen, as the user would. */
	void selectProviderForTest(Provider provider) {
		providerBox.setSelectedItem(provider);
	}

	/** For tests: the box with Google's rules for Gemini (#2906). */
	JPanel geminiNotesForTest() {
		return geminiNotes;
	}

	/** For tests: the key field of the setup screen. */
	JPasswordField keyFieldForTest() {
		return keyField;
	}

	/** For tests: the model field of the setup screen. */
	JTextField modelFieldForTest() {
		return modelField;
	}

	/** For tests: the address field of the setup screen. */
	JTextField urlFieldForTest() {
		return urlField;
	}

	/** For tests: fits the chat's line into a row this wide. */
	void fitModelLineForTest(int width) {
		modelRow.setSize(width, 24);
		fitModelLine();
	}

	/** For tests: the line in the chat with the model's name and where it runs, once Ollama was asked. */
	JLabel modelLabelForTest() throws Exception {
		if (asking != null) {
			asking.join();
			SwingUtilities.invokeAndWait(() -> {
			});
		}
		return modelLabel;
	}

	/** For tests: the setup screen's message, note and Ollama status, one per line. */
	String setupTextsForTest() {
		return setupMessage.getText() + "\n" + privacyNote.getText() + "\n" + (ollamaNote.isVisible() ? ollamaNote.getText() : "");
	}

	/** For tests: whether the Next button is shown, after a step-by-step pause. */
	boolean isNextShown() {
		return nextPanel.isVisible();
	}

	/** For tests: the "Step by step" box and the send/Stop button. */
	JCheckBox stepBoxForTest() {
		return stepBox;
	}

	JButton sendButtonForTest() {
		return sendButton;
	}

	/** For tests: the reply being written, or null. */
	String getDraftForTest() {
		return draft;
	}

	/** For tests: applies or rejects. */
	void decideForTest(boolean apply) {
		decide(apply);
	}

	/** For tests: the component the panel last asked to have the focus (#2164). */
	java.awt.Component focusAskedForTest() {
		return focusAsked;
	}

	/** How many times the starter strip asked to be laid out again for a new width (#2164). */
	private int starterRelayouts;

	/** For tests: how many times the starter strip was laid out again for a new width. */
	int starterRelayoutsForTest() {
		return starterRelayouts;
	}

	/** For tests: the strip that holds the starter buttons. */
	JPanel startersPanelForTest() {
		return startersPanel;
	}

	/** For tests: the message box. */
	JTextArea inputForTest() {
		return input;
	}

	/** For tests: the starter suggestion buttons (#1855), in order. */
	List<JButton> starterButtonsForTest() {
		return Collections.unmodifiableList(starterButtons);
	}

	/** For tests: whether the starter suggestions are showing. */
	boolean startersShownForTest() {
		return startersPanel.isVisible();
	}

	/** For tests: follows a link in the conversation, as a click would. */
	void clickLinkForTest(String href) {
		link(href);
	}

	/** For tests: the status line. */
	String getStatusForTest() {
		return status.getText();
	}

	/** For tests: the "Ask before changing my network" box on the setup screen. */
	/** For screenshots: puts text in the message box without sending it. */
	void typeForTest(String text) {
		input.setText(text);
	}

	/** For tests: the header's Dock/Float button and its close button. */
	JButton dockButtonForTest() {
		return dockButton;
	}

	JButton closeButtonForTest() {
		return closeButton;
	}

	JCheckBox askFirstBoxForTest() {
		return askFirstBox;
	}

	JComboBox<String> thinkingBoxForTest() {
		return thinkingBox;
	}
}
