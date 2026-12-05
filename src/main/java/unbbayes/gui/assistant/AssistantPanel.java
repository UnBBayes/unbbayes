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
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.event.HyperlinkEvent;

import unbbayes.actions.ActionRegistry;
import unbbayes.assistant.Assistant;
import unbbayes.assistant.AssistantSettings;
import unbbayes.assistant.ChatClient;
import unbbayes.assistant.DocsSearch;
import unbbayes.assistant.Provider;
import unbbayes.assistant.Transport;
import unbbayes.assistant.Workspace;
import unbbayes.util.DocsLinks;

/**
 * The UnBBayes Assistant panel (issue #489; section 4 of the LLM plan): a setup screen to pick
 * the model service, and a chat about the network open in the editor. The engine is
 * {@link Assistant}; this class only shows its turns and runs it off the Swing thread.
 * <p>
 * Changes the model proposes are listed with Apply and Reject buttons; the network changes
 * only on Apply, as one undo step. Numbers in an answer that no tool produced are flagged
 * under it.
 */
public class AssistantPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	/** The network the assistant works on: the editor's selected window, or a test session. */
	public interface Target {
		/** Identifies the network; the conversation restarts when it changes. */
		Object getKey();

		/** The network's name, for "Now working on ...". */
		String getName();

		/** Where the tools run. */
		Workspace getWorkspace();

		/** True if applied changes are allowed now (edit mode). */
		boolean isEditable();
	}

	/** Supplies the current target, or null if no supported network is selected. */
	public interface Targets {
		Target current();
	}

	private static final String SETUP = "setup";
	private static final String CHAT = "chat";

	private final ResourceBundle text;
	private final Locale locale;
	private final Targets targets;
	private final File settingsFolder;
	private final Transport transport;
	private final ActionRegistry registry = ActionRegistry.standard();
	private final CardLayout cards = new CardLayout();

	private AssistantSettings settings;
	private Assistant assistant;
	private Target target;
	private boolean busy;

	// setup card
	private final JComboBox<Provider> providerBox = new JComboBox<Provider>(Provider.values());
	private final JTextField modelField = new JTextField(12);
	private final JTextField urlField = new JTextField(12);
	private final JPasswordField keyField = new JPasswordField(12);
	private final JLabel keyLabel = new JLabel();
	private final JButton keyLink = new JButton();
	private final JLabel privacyNote = new JLabel();
	private final JLabel ollamaNote = new JLabel();
	private final JLabel setupMessage = new JLabel(" ");
	private List<String> ollamaModels;

	// chat card
	private final JLabel providerLabel = new JLabel();
	private final JLabel modelLabel = new JLabel();
	private final JEditorPane conversation = new JEditorPane();
	private final JScrollPane conversationScroll = new JScrollPane(conversation);
	private final StringBuilder html = new StringBuilder();
	private final JPanel proposalPanel = new JPanel(new BorderLayout(4, 4));
	private final JLabel proposalList = new JLabel();
	private final JButton applyButton = new JButton();
	private final JButton rejectButton = new JButton();
	private final JTextArea input = new JTextArea(3, 30);
	private final JButton sendButton = new JButton();
	private final JLabel status = new JLabel(" ");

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
				Object label = value instanceof Provider ? text("provider." + ((Provider) value).name()) : value;
				return super.getListCellRendererComponent(list, label, index, selected, focus);
			}
		});
		providerBox.addActionListener(e -> providerChanged());
		c.gridwidth = 1;
		row(form, c, text("provider"), providerBox);
		row(form, c, text("model"), modelField);
		row(form, c, text("baseUrl"), urlField);
		row(form, c, keyLabel, keyField);
		keyLabel.setText(text("apiKey"));

		c.gridx = 1;
		c.gridy++;
		keyLink.setBorderPainted(false);
		keyLink.setContentAreaFilled(false);
		keyLink.setForeground(linkColor());
		keyLink.setHorizontalAlignment(JButton.LEFT);
		keyLink.addActionListener(e -> browse(((Provider) providerBox.getSelectedItem()).getKeyPage()));
		form.add(keyLink, c);

		c.gridx = 0;
		c.gridwidth = 2;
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
		Provider provider = settings.getProvider();
		if (provider == null) {
			// the plan's order: Ollama if it runs with a model, else a free Gemini key
			provider = ollamaModels != null && !ollamaModels.isEmpty() ? Provider.OLLAMA : Provider.GEMINI;
		}
		providerBox.setSelectedItem(provider);
		providerChanged();
		if (provider == settings.getProvider()) {
			modelField.setText(settings.getModel());
			urlField.setText(settings.getBaseUrl());
			keyField.setText(settings.getApiKey() == null ? "" : settings.getApiKey());
		}
		setupMessage.setText(" ");
		cards.show(this, SETUP);
	}

	private void providerChanged() {
		Provider provider = (Provider) providerBox.getSelectedItem();
		String model = provider.getDefaultModel();
		if (provider == Provider.OLLAMA && ollamaModels != null && !ollamaModels.isEmpty()) {
			model = ollamaModels.get(0);
		}
		modelField.setText(model);
		urlField.setText(provider.getBaseUrl());
		keyField.setText("");
		keyField.setEnabled(provider.needsKey() || provider == Provider.CUSTOM);
		keyLabel.setEnabled(keyField.isEnabled());
		keyLink.setVisible(provider.getKeyPage() != null);
		keyLink.setText("<html><u>" + escape(text(provider == Provider.OLLAMA ? "installOllama" : "getKey"))
				+ "</u></html>");
		privacyNote.setText("<html><body style='width: 270px'>"
				+ escape(provider.isLocal() ? text("localNote") : text("cloudNote", host(provider.getBaseUrl())))
				+ (provider.needsKey() ? "<br>" + escape(text("keyNote",
						displayPath(new File(settingsFolder, AssistantSettings.FILE_NAME))))
						: "")
				+ "</body></html>");
		ollamaNote.setVisible(provider == Provider.OLLAMA);
		ollamaNote.setText("<html><body style='width: 270px'>" + escape(ollamaModels == null ? text("ollamaMissing")
				: ollamaModels.isEmpty() ? text("ollamaNoModel") : text("ollamaRunning", String.join(", ", ollamaModels)))
				+ "</body></html>");
	}

	private void saveSetup() {
		AssistantSettings next = new AssistantSettings();
		next.setProvider((Provider) providerBox.getSelectedItem());
		next.setModel(modelField.getText().trim());
		next.setBaseUrl(urlField.getText().trim());
		String key = new String(keyField.getPassword()).trim();
		next.setApiKey(key.isEmpty() ? null : key);
		if (!next.isComplete()) {
			setupMessage.setText(text("incomplete"));
			return;
		}
		try {
			next.save(settingsFolder);
		} catch (IOException e) {
			setupMessage.setText(text("saveFailed", e.getMessage()));
			return;
		}
		settings = next;
		assistant = null; // the next message starts with the new model
		showChat();
	}

	// ------------------------------------------------------------------------------------
	// chat

	private JComponent buildChat() {
		JPanel panel = new JPanel(new BorderLayout(0, 6));
		panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

		// two rows: the service, then the model with the buttons, so long names never clip
		JPanel header = new JPanel(new BorderLayout(0, 2));
		providerLabel.setFont(providerLabel.getFont().deriveFont(Font.BOLD));
		header.add(providerLabel, BorderLayout.NORTH);
		JPanel subRow = new JPanel(new BorderLayout());
		subRow.add(modelLabel, BorderLayout.CENTER);
		header.add(subRow, BorderLayout.CENTER);
		JPanel headerButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
		JButton newChat = new JButton(text("newChat"));
		newChat.addActionListener(e -> newChat());
		JButton setup = new JButton(text("settings"));
		setup.addActionListener(e -> showSetup());
		headerButtons.add(newChat);
		headerButtons.add(setup);
		subRow.add(headerButtons, BorderLayout.EAST);
		panel.add(header, BorderLayout.NORTH);

		conversation.setContentType("text/html");
		conversation.setEditable(false);
		conversation.addHyperlinkListener(e -> {
			if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED && e.getURL() != null) {
				browse(e.getURL().toString());
			}
		});
		panel.add(conversationScroll, BorderLayout.CENTER);

		JPanel south = new JPanel();
		south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));
		proposalPanel.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(accentColor()), BorderFactory.createEmptyBorder(6, 6, 6, 6)));
		JLabel proposalTitle = new JLabel(text("proposalTitle"));
		proposalTitle.setFont(proposalTitle.getFont().deriveFont(Font.BOLD));
		proposalPanel.add(proposalTitle, BorderLayout.NORTH);
		proposalPanel.add(proposalList, BorderLayout.CENTER);
		JPanel decide = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
		applyButton.setText(text("apply"));
		rejectButton.setText(text("reject"));
		applyButton.addActionListener(e -> decide(true));
		rejectButton.addActionListener(e -> decide(false));
		decide.add(rejectButton);
		decide.add(applyButton);
		proposalPanel.add(decide, BorderLayout.SOUTH);
		proposalPanel.setVisible(false);
		proposalPanel.setAlignmentX(LEFT_ALIGNMENT);
		south.add(proposalPanel);

		JPanel inputRow = new JPanel(new BorderLayout(6, 0));
		input.setLineWrap(true);
		input.setWrapStyleWord(true);
		input.setToolTipText(text("inputHint"));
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
		inputRow.add(new JScrollPane(input), BorderLayout.CENTER);
		sendButton.setText(text("send"));
		sendButton.addActionListener(e -> send());
		inputRow.add(sendButton, BorderLayout.EAST);
		inputRow.setAlignmentX(LEFT_ALIGNMENT);
		south.add(Box.createVerticalStrut(6));
		south.add(inputRow);
		status.setForeground(UIManager.getColor("Label.disabledForeground"));
		status.setAlignmentX(LEFT_ALIGNMENT);
		south.add(status);
		panel.add(south, BorderLayout.SOUTH);
		return panel;
	}

	private void showChat() {
		Provider provider = settings.getProvider();
		providerLabel.setText(text("provider." + provider.name()));
		modelLabel.setText(settings.getModel() + " \u00b7 " + (provider.isLocal() ? text("local") : text("cloud")));
		if (html.length() == 0) {
			note(text("welcome"));
		}
		cards.show(this, CHAT);
		input.requestFocusInWindow();
	}

	/** Forgets the conversation; the network is unchanged. */
	public void newChat() {
		if (busy) {
			return;
		}
		assistant = null;
		target = null;
		html.setLength(0);
		hideProposal();
		note(text("welcome"));
	}

	/** Sends the input box's text. */
	public void send() {
		final String question = input.getText().trim();
		if (busy || question.isEmpty() || (assistant != null && assistant.getPending() != null)) {
			return;
		}
		Target current = targets.current();
		if (current == null) {
			note(text("noNetwork"));
			return;
		}
		if (assistant == null || target == null || !target.getKey().equals(current.getKey())) {
			if (target != null) {
				note(text("switched", current.getName()));
			}
			target = current;
			assistant = new Assistant(new ChatClient(settings, transport), current.getWorkspace(), registry,
					new DocsSearch(DocsLinks.base(), transport), locale);
		}
		input.setText("");
		message(text("you"), question, false);
		run(new Work() {
			public Assistant.Turn call() throws ChatClient.ChatException {
				return assistant.ask(question);
			}
		});
	}

	/** Applies or rejects the pending proposal. */
	private void decide(final boolean apply) {
		if (busy || assistant == null || assistant.getPending() == null) {
			return;
		}
		if (apply && !target.isEditable()) {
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

	/** One call to the engine, off the Swing thread. */
	private interface Work {
		Assistant.Turn call() throws ChatClient.ChatException;
	}

	private void run(final Work work) {
		setBusy(true);
		new SwingWorker<Assistant.Turn, Void>() {
			private ChatClient.ChatException error;

			@Override
			protected Assistant.Turn doInBackground() {
				try {
					return work.call();
				} catch (ChatClient.ChatException e) {
					error = e;
					return null;
				}
			}

			@Override
			protected void done() {
				setBusy(false);
				Assistant.Turn turn = null;
				try {
					turn = get();
				} catch (Exception e) {
					note(text("error", String.valueOf(e.getCause() == null ? e : e.getCause())));
				}
				if (error != null) {
					note(text("error", error.getMessage()));
				} else if (turn != null) {
					show(turn);
				}
			}
		}.execute();
	}

	private void setBusy(boolean busy) {
		this.busy = busy;
		input.setEnabled(!busy);
		sendButton.setEnabled(!busy);
		applyButton.setEnabled(!busy);
		rejectButton.setEnabled(!busy);
		status.setText(busy ? text("thinking") : " ");
	}

	/** Shows a turn: what ran, the answer, flags, sources and any proposal. */
	void show(Assistant.Turn turn) {
		StringBuilder body = new StringBuilder();
		for (Assistant.Step step : turn.getSteps()) {
			body.append("<div class='step'>").append(escape(step.isOk() ? text("ran", step.getTool())
					: text("failed", step.getTool()))).append(": ").append(escape(step.getSummary())).append("</div>");
		}
		if (!turn.getText().trim().isEmpty()) {
			body.append(markdown(turn.getText()));
		}
		if (!turn.getUnsupportedNumbers().isEmpty()) {
			body.append("<div class='flag'>&#9888; ")
					.append(escape(text("unsupportedNumbers", String.join(", ", turn.getUnsupportedNumbers()))))
					.append("</div>");
		}
		if (!turn.getSources().isEmpty()) {
			body.append("<div class='step'>").append(escape(text("sources"))).append(":");
			for (String url : turn.getSources()) {
				body.append(" <a href='").append(escape(url)).append("'>").append(escape(shortUrl(url))).append("</a>");
			}
			body.append("</div>");
		}
		append("<div class='msg'><b>" + escape(text("assistant")) + "</b><br>" + body + "</div>");
		if (turn.getProposal() != null) {
			StringBuilder list = new StringBuilder("<html>");
			for (String line : turn.getProposal().describe()) {
				list.append("&bull; <code>").append(escape(line)).append("</code><br>");
			}
			proposalList.setText(list.append("</html>").toString());
			applyButton.setToolTipText(target.isEditable() ? null : text("compiledMode"));
			proposalPanel.setVisible(true);
			input.setEnabled(false);
			sendButton.setEnabled(false);
		}
		revalidate();
	}

	private void hideProposal() {
		proposalPanel.setVisible(false);
		input.setEnabled(true);
		sendButton.setEnabled(true);
	}

	private void message(String who, String body, boolean html) {
		append("<div class='msg'><b>" + escape(who) + "</b><br>" + (html ? body : markdown(body)) + "</div>");
	}

	private void note(String s) {
		append("<div class='note'>" + escape(s) + "</div>");
	}

	private void append(String fragment) {
		html.append(fragment);
		conversation.setText("<html><head><style>" + css() + "</style></head><body>" + html + "</body></html>");
		SwingUtilities.invokeLater(this::scrollToEnd);
	}

	/** Shows the end of the conversation. */
	void scrollToEnd() {
		conversation.setCaretPosition(conversation.getDocument().getLength());
		conversationScroll.validate();
		javax.swing.JScrollBar bar = conversationScroll.getVerticalScrollBar();
		bar.setValue(bar.getMaximum());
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

	/** Colours from the look and feel, so the panel follows the light and dark themes. */
	private String css() {
		Font font = UIManager.getFont("Label.font");
		int size = font == null ? 13 : font.getSize();
		String family = font == null ? "SansSerif" : font.getFamily();
		return "body { font-family: '" + family + "'; font-size: " + size + "pt; color: "
				+ hex(UIManager.getColor("Label.foreground"), "#000000") + "; background: "
				+ hex(UIManager.getColor("TextPane.background"), "#ffffff") + "; margin: 6px; }"
				+ " .msg { margin-bottom: 8px; } .note { color: "
				+ hex(UIManager.getColor("Label.disabledForeground"), "#777777") + "; margin-bottom: 8px; }"
				+ " .step { color: " + hex(UIManager.getColor("Label.disabledForeground"), "#777777")
				+ "; font-size: " + (size - 1) + "pt; }" + " .flag { color: " + hex(errorColor(), "#b00020") + "; }"
				+ " a { color: " + hex(linkColor(), "#2962ff") + "; }"
				+ " code { font-family: Monospaced; }";
	}

	/** A little Markdown: bold, inline code, bullets and line breaks; everything else escaped. */
	static String markdown(String s) {
		StringBuilder ret = new StringBuilder();
		for (String line : escape(s).split("\n", -1)) {
			String l = line.replaceAll("\\*\\*(.+?)\\*\\*", "<b>$1</b>").replaceAll("`([^`]+)`", "<code>$1</code>");
			if (l.matches("^\\s*[-*] .*")) {
				l = "&bull; " + l.replaceFirst("^\\s*[-*] ", "");
			}
			ret.append(l).append("<br>");
		}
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

	private static String host(String url) {
		try {
			return new URI(url).getHost();
		} catch (Exception e) {
			return url;
		}
	}

	private static String hex(Color c, String fallback) {
		return c == null ? fallback : String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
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

	private static void browse(String url) {
		if (url == null) {
			return;
		}
		try {
			Desktop.getDesktop().browse(new URI(url));
		} catch (Exception e) {
			// no browser: nothing to do; the address is visible in the panel
		}
	}

	/** For tests and screenshots: the conversation as HTML. */
	String getConversationHtml() {
		return html.toString();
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

	/** For tests: applies or rejects. */
	void decideForTest(boolean apply) {
		decide(apply);
	}
}
