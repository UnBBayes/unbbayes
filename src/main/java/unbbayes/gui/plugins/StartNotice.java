package unbbayes.gui.plugins;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;

import unbbayes.util.extension.install.PluginEntry;
import unbbayes.util.extension.install.PluginEntry.Problem;
import unbbayes.util.extension.install.PluginEntry.State;
import unbbayes.util.extension.install.PluginShelf;
import unbbayes.util.extension.install.StartMemory;
import unbbayes.util.extension.manager.RefusedPlugin;

/**
 * The message at the start of UnBBayes 5 (#4072): one message that names every installed plug-in that isn't in use and that no newer copy replaces, as
 * drawn in docs/design/plugin-manager.md, "The first start of UnBBayes 5". It comes back at a later start only when what it would name has changed.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class StartNotice {

	/** What a click in the message asks for. */
	enum Choice {
		/** <i>Manage plug-ins…</i>: the manager, at <i>Need your attention</i> */
		MANAGE,
		/** <i>Update all</i>: the manager, which starts there */
		UPDATE_ALL,
		/** <i>Restart UnBBayes</i>: what the last start couldn't finish needs one */
		RESTART,
		/** <i>Put them aside and restart</i> */
		PUT_ASIDE,
		/** <i>Later</i>, or the message was closed */
		LATER
	}

	private StartNotice() {
	}

	/** What a start has to say: the message's part, and what of the loader's problems is not in it. */
	static final class Plan {

		final List<PluginEntry> named;
		/** those whose change failed at the start that just was */
		final List<PluginEntry> notChanged;
		/** why the window can't change anything until a restart; null if it can, or if a restart doesn't help */
		final PluginShelf.Blocked blocked;
		/** whether the message has something to say that it didn't say before */
		final boolean isNews;
		final List<RefusedPlugin> refused;
		final List<String> problems;

		/** what of {@link #notChanged} and {@link #blocked} the memory keeps */
		final List<String> more;

		/** the names that the box of an unfinished start gives */
		private List<String> missing = Collections.emptyList();

		private Plan(List<PluginEntry> named, List<PluginEntry> notChanged, PluginShelf.Blocked blocked, List<String> more, boolean isNews,
				List<RefusedPlugin> refused, List<String> problems) {
			this.notChanged = notChanged;
			this.blocked = blocked;
			this.more = more;
			this.named = named;
			this.isNews = isNews;
			this.refused = refused;
			this.problems = problems;
		}

		/** @return the sentences of the loader that the message adds below its list */
		List<String> others() {
			return Stream.concat(refused.stream().map(String::valueOf), problems.stream()).map(StartNotice::capitalised).collect(Collectors.toList());
		}

		/** @return the number for the menu: the plug-ins of the list of the message, and one for the box */
		int count() {
			return listed().size() + (blocked == null ? 0 : 1);
		}

		/**
		 * @return the plug-ins of the list of the message: the named ones and those whose change failed, without those that the box names as
		 *         missing until the restart, whose sentence says enough
		 */
		List<PluginEntry> listed() {
			return Stream.concat(named.stream(), notChanged.stream()).distinct()
					.filter(each -> missing.stream().noneMatch(name -> name.equals(each.getId()) || each.getPluginIds().contains(name)))
					.collect(Collectors.toList());
		}
	}

	/**
	 * Splits what there is to say between the message and the loader's notice by plug-in, not by whether the message is shown this time: what the
	 * message covers is never repeated, and what it doesn't cover still reaches the user. It covers the plug-ins that it names, and those that the user
	 * removed, about which nothing is to be done.
	 */
	static Plan plan(PluginShelf shelf, StartMemory memory, List<RefusedPlugin> refused, List<String> problems) {
		List<PluginEntry> named = memory.named(shelf);
		List<PluginEntry> notChanged = shelf.in(State.NOT_CHANGED);
		PluginShelf.Blocked blocked = shelf.getBlocked() == PluginShelf.Blocked.UNFINISHED || shelf.getBlocked() == PluginShelf.Blocked.UNREADABLE
				? shelf.getBlocked() : null;
		List<String> more = notChanged.stream().map(each -> "notChanged " + each.getId() + " " + each.getVersion() + " " + each.getNotChanged())
				.sorted().collect(Collectors.toList());
		if (blocked != null) {
			more.add("blocked " + blocked + (shelf.getTrouble() != null && shelf.getTrouble().isAgain() ? " again" : ""));
		}
		Set<String> covered = new HashSet<String>();
		for (PluginEntry each : shelf.getEntries()) {
			if (named.contains(each) || notChanged.contains(each) || memory.isRemoved(each)) {
				covered.add(each.getId());
				covered.addAll(each.getPluginIds());
			}
		}
		List<RefusedPlugin> leftRefused = refused.stream().filter(each -> !covered.contains(each.getId())).collect(Collectors.toList());
		List<String> leftProblems = problems.stream().filter(each -> covered.stream().noneMatch(id -> each.contains("plug-in " + id + " ")))
				.collect(Collectors.toList());
		Plan plan = new Plan(named, notChanged, blocked, more, memory.isNews(named, more), leftRefused, leftProblems);
		if (blocked == PluginShelf.Blocked.UNFINISHED && shelf.getTrouble() != null) {
			plan.missing = shelf.getTrouble().getMissing();
		}
		return plan;
	}

	private static String capitalised(String text) {
		return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
	}

	/** @return whether the versions of the list are known, or won't be: then the message can be shown */
	static boolean isReady(PluginShelf shelf) {
		return shelf.getConnection() != PluginShelf.Connection.CHECKING && shelf.getEntries().stream().noneMatch(each -> each.getState() == State.CHECKING);
	}

	/** The contents of the message, without its window. */
	static final class Message extends JPanel {

		private static final long serialVersionUID = 1L;

		private Choice choice = Choice.LATER;

		/** @param done runs after a click */
		Message(PluginShelf shelf, Plan plan, Locale language, Runnable done) {
			this(shelf, plan, language, true, done);
		}

		/** @param canStartAgain whether UnBBayes can start itself again; if not, the button only quits */
		Message(PluginShelf shelf, Plan plan, Locale language, boolean canStartAgain, Runnable done) {
			super(new BorderLayout(0, PluginSizes.px(14)));
			List<PluginEntry> named = plan.listed();
			PluginWords words = new PluginWords(language);
			words.setCanStartAgain(canStartAgain);
			PluginWords.Notice box = plan.blocked != null ? words.notice(shelf) : null;
			setBorder(BorderFactory.createEmptyBorder(PluginSizes.px(24), PluginSizes.px(28), PluginSizes.px(20), PluginSizes.px(28)));
			boolean isOnline = shelf.getConnection() == PluginShelf.Connection.READY;
			// the sentence "They were made for UnBBayes 4" is right only if that is true for all of them
			boolean isOnlyOlder = plan.others().isEmpty() && plan.notChanged.isEmpty() && !named.isEmpty()
					&& named.stream().allMatch(each -> each.getProblem() == Problem.MADE_FOR_OLDER)
					&& named.stream().map(PluginEntry::getProblemVersion).distinct().count() == 1;
			boolean isOnlyChanges = plan.named.isEmpty() && plan.others().isEmpty() && !plan.notChanged.isEmpty();
			int total = named.size() + plan.others().size();
			// with a box, its first sentence is the title, because the restart comes first
			String first = box == null ? null : firstSentence(box.text);
			String title = box != null ? first : total == 0 ? words.get("title")
					: words.count(isOnlyOlder ? "startNewer" : isOnlyChanges ? "notDoneTitle" : "startAttention", isOnlyOlder || isOnlyChanges ? named.size() : total);

			JPanel top = new JPanel(new BorderLayout(0, PluginSizes.px(10)));
			top.setOpaque(false);
			JLabel heading = new JLabel(title);
			heading.setName("title");
			heading.putClientProperty("FlatLaf.style", "font:bold +6");
			top.add(heading, BorderLayout.NORTH);
			if (box != null) {
				JTextArea why = wrapping(sentences(box, first), 560);
				why.setName("box");
				top.add(why, BorderLayout.SOUTH);
			}
			if (isOnlyOlder) {
				String running = shelf.getUnBBayes().substring(0, shelf.getUnBBayes().indexOf('.'));
				String made = named.get(0).getProblemVersion();
				JTextArea why = wrapping(words.get(named.size() == 1 ? "startMade1" : "startMade", made, running), 560);
				why.setName("why");
				top.add(why, BorderLayout.CENTER);
			}
			add(top, BorderLayout.NORTH);

			JPanel rows = new JPanel(new GridBagLayout());
			rows.setName("rows");
			GridBagConstraints at = new GridBagConstraints();
			at.gridy = 0;
			for (PluginEntry each : named.stream().sorted(Comparator.comparing((PluginEntry one) -> one.getName(language), String.CASE_INSENSITIVE_ORDER))
					.collect(Collectors.toList())) {
				// with nothing to say on the right, the reason gets the whole width
				String right = !isOnline || plan.notChanged.contains(each) || plan.blocked != null ? "" : each.getNewVersion() != null && each.getState() == State.CAN_UPDATE
						? "\u2713  " + words.get("startReady", each.getNewVersion()) : "\u2014  " + words.get("startNoNewer");
				at.gridx = 0;
				at.gridwidth = right.isEmpty() ? 2 : 1;
				at.weightx = 1;
				at.anchor = GridBagConstraints.LINE_START;
				at.insets = new Insets(PluginSizes.px(5), 0, PluginSizes.px(5), right.isEmpty() ? 0 : PluginSizes.px(16));
				JPanel name = new JPanel(new BorderLayout(PluginSizes.px(8), PluginSizes.px(2)));
				name.setOpaque(false);
				JLabel bold = new JLabel(each.getName(language));
				bold.putClientProperty("FlatLaf.style", "font:bold");
				name.add(bold, BorderLayout.WEST);
				JLabel version = new JLabel(each.getVersion());
				version.setEnabled(false);
				name.add(version, BorderLayout.CENTER);
				if (!isOnlyOlder) {
					String why = plan.notChanged.contains(each) ? words.reason(each, shelf) : words.problem(each, shelf);
					name.add(wrapping(why, right.isEmpty() ? 540 : 340), BorderLayout.SOUTH);
				}
				rows.add(name, at);
				at.gridwidth = 1;
				at.gridx = 1;
				at.weightx = 0;
				at.anchor = GridBagConstraints.LINE_END;
				at.insets = new Insets(PluginSizes.px(5), 0, PluginSizes.px(5), 0);
				JLabel ready = new JLabel(right);
				ready.setName("ready " + each.getId());
				rows.add(ready, at);
				at.gridy++;
			}
			for (String each : plan.others()) {
				at.gridx = 0;
				at.gridwidth = 2;
				at.anchor = GridBagConstraints.LINE_START;
				JTextArea other = wrapping(each, 540);
				other.setName("other");
				rows.add(other, at);
				at.gridy++;
			}
			JPanel above = new JPanel(new BorderLayout()); // the rows stay at the top
			above.add(rows, BorderLayout.NORTH);
			JScrollPane scroll = new JScrollPane(above, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
			scroll.setBorder(BorderFactory.createEmptyBorder());
			add(scroll, BorderLayout.CENTER);

			int updatable = isOnline && box == null ? shelf.getUpdatable().size() : 0;
			JButton later = PluginLook.button(words.get("later"));
			later.setName("later");
			later.addActionListener(e -> done.run());
			PluginWords.Button fix = box == null ? null : box.button;
			JButton main = PluginLook.button(fix != null ? fix.text : updatable > 0 ? words.get("updateAll", updatable) : words.get("startManage"));
			main.setName(fix != null ? "fix" : updatable > 0 ? "updateAll" : "manage");
			if (fix != null && fix.off != null) {
				main.setEnabled(false);
				main.setToolTipText(fix.off);
			}
			PluginLook.main(main);
			Choice wanted = fix != null ? plan.blocked == PluginShelf.Blocked.UNREADABLE ? Choice.PUT_ASIDE : Choice.RESTART
					: updatable > 0 ? Choice.UPDATE_ALL : Choice.MANAGE;
			main.addActionListener(e -> {
				choice = wanted;
				done.run();
			});
			JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 0, 0)); // no gap at the edges, so that it ends where the rows do
			buttons.add(later);
			buttons.add(Box.createHorizontalStrut(PluginSizes.px(8)));
			buttons.add(main);
			JPanel foot = new JPanel(new BorderLayout());
			foot.add(buttons, BorderLayout.EAST);
			if (updatable > 0 || fix != null) {
				JButton manage = PluginLook.link(words.get("startManage"));
				manage.setName("manage");
				manage.setMargin(new Insets(0, 0, 0, 0));
				manage.setBorder(BorderFactory.createEmptyBorder()); // starts where the title does
				manage.addActionListener(e -> {
					choice = Choice.MANAGE;
					done.run();
				});
				Box left = Box.createHorizontalBox();
				left.add(manage);
				foot.add(left, BorderLayout.WEST);
			}
			add(foot, BorderLayout.SOUTH);
			getAccessibleContext().setAccessibleName(title);
		}

		/** @return the first sentence of a text, without its full stop */
		private static String firstSentence(String text) {
			int stop = text.indexOf(". ");
			return stop < 0 ? text.replaceFirst("\\.$", "") : text.substring(0, stop);
		}

		/** @return the sentences of the box after its title, with the folder's path where the box has a link to it */
		private static String sentences(PluginWords.Notice box, String title) {
			String rest = box.text.substring(title.length()).replaceFirst("^\\. ?", "");
			return Stream.of(rest.isEmpty() ? null : rest, box.link == null ? null : box.link.text, box.after).filter(each -> each != null).collect(Collectors.joining(" "));
		}

		/** @return a text that wraps at this width, of the usual size */
		private static JTextArea wrapping(String text, int width) {
			JTextArea area = new JTextArea(text);
			area.setEditable(false);
			area.setFocusable(false);
			area.setOpaque(false);
			area.setBorder(null);
			area.setLineWrap(true);
			area.setWrapStyleWord(true);
			area.setSize(PluginSizes.px(width), Short.MAX_VALUE); // so that its preferred height counts the lines
			area.setPreferredSize(new Dimension(PluginSizes.px(width), area.getPreferredSize().height));
			return area;
		}

		/** @return what was clicked; {@link Choice#LATER} if nothing was */
		Choice getChoice() {
			return choice;
		}
	}

	/** Shows the message over the window and returns when it is closed. */
	static Choice ask(JFrame owner, PluginShelf shelf, Plan plan, Locale language, boolean canStartAgain) {
		JDialog dialog = new JDialog(owner, new PluginWords(language).get("title"), true);
		Message message = new Message(shelf, plan, language, canStartAgain, dialog::dispose);
		dialog.setContentPane(message);
		dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(), javax.swing.KeyStroke.getKeyStroke("ESCAPE"),
				javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
		dialog.pack(); // as high as its contents, up to the height above which the list scrolls
		dialog.setSize(PluginSizes.px(620), Math.min(PluginSizes.px(560), dialog.getHeight()));
		dialog.setLocationRelativeTo((Component) owner);
		dialog.setVisible(true);
		return message.getChoice();
	}
}
