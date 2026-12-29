package unbbayes.gui.plugins;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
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
		/** <i>Later</i>, or the message was closed */
		LATER
	}

	private StartNotice() {
	}

	/** What a start has to say: the message's part, and what of the loader's problems is not in it. */
	static final class Plan {

		final List<PluginEntry> named;
		/** whether the message has something to say that it didn't say before */
		final boolean isNews;
		final List<RefusedPlugin> refused;
		final List<String> problems;

		private Plan(List<PluginEntry> named, boolean isNews, List<RefusedPlugin> refused, List<String> problems) {
			this.named = named;
			this.isNews = isNews;
			this.refused = refused;
			this.problems = problems;
		}

		/** @return the sentences of the loader that the message adds below its list */
		List<String> others() {
			return Stream.concat(refused.stream().map(String::valueOf), problems.stream()).collect(Collectors.toList());
		}
	}

	/**
	 * Splits what there is to say between the message and the loader's notice by plug-in, not by whether the message is shown this time: what the
	 * message covers is never repeated, and what it doesn't cover still reaches the user. It covers the plug-ins that it names, and those that the user
	 * removed, about which nothing is to be done.
	 */
	static Plan plan(PluginShelf shelf, StartMemory memory, List<RefusedPlugin> refused, List<String> problems) {
		List<PluginEntry> named = memory.named(shelf);
		Set<String> covered = new HashSet<String>();
		for (PluginEntry each : shelf.getEntries()) {
			if (named.contains(each) || memory.isRemoved(each)) {
				covered.add(each.getId());
				covered.addAll(each.getPluginIds());
			}
		}
		List<RefusedPlugin> leftRefused = refused.stream().filter(each -> !covered.contains(each.getId())).collect(Collectors.toList());
		List<String> leftProblems = problems.stream().filter(each -> covered.stream().noneMatch(id -> each.contains("plug-in " + id + " ")))
				.collect(Collectors.toList());
		return new Plan(named, memory.isNews(named), leftRefused, leftProblems);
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
			super(new BorderLayout(0, PluginSizes.px(14)));
			List<PluginEntry> named = plan.named;
			PluginWords words = new PluginWords(language);
			setBorder(BorderFactory.createEmptyBorder(PluginSizes.px(24), PluginSizes.px(28), PluginSizes.px(20), PluginSizes.px(28)));
			boolean isOnline = shelf.getConnection() == PluginShelf.Connection.READY;
			boolean isOnlyOlder = plan.others().isEmpty() && named.stream().allMatch(each -> each.getProblem() == Problem.MADE_FOR_OLDER);
			String title = words.count(isOnlyOlder ? "startNewer" : "startAttention", named.size());

			JPanel top = new JPanel(new BorderLayout(0, PluginSizes.px(10)));
			top.setOpaque(false);
			JLabel heading = new JLabel(title);
			heading.setName("title");
			heading.putClientProperty("FlatLaf.style", "font:bold +6");
			top.add(heading, BorderLayout.NORTH);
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
				at.gridx = 0;
				at.weightx = 1;
				at.anchor = GridBagConstraints.LINE_START;
				at.insets = new Insets(PluginSizes.px(5), 0, PluginSizes.px(5), PluginSizes.px(16));
				JPanel name = new JPanel(new BorderLayout(PluginSizes.px(8), PluginSizes.px(2)));
				name.setOpaque(false);
				JLabel bold = new JLabel(each.getName(language));
				bold.putClientProperty("FlatLaf.style", "font:bold");
				name.add(bold, BorderLayout.WEST);
				JLabel version = new JLabel(each.getVersion());
				version.setEnabled(false);
				name.add(version, BorderLayout.CENTER);
				if (!isOnlyOlder) {
					name.add(wrapping(words.problem(each, shelf), 340), BorderLayout.SOUTH);
				}
				rows.add(name, at);
				at.gridx = 1;
				at.weightx = 0;
				at.anchor = GridBagConstraints.LINE_END;
				at.insets = new Insets(PluginSizes.px(5), 0, PluginSizes.px(5), 0);
				String right = !isOnline ? "" : each.getNewVersion() != null && each.getState() == State.CAN_UPDATE
						? "\u2713  " + words.get("startReady", each.getNewVersion()) : "\u2014  " + words.get("startNoNewer");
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

			int updatable = isOnline ? shelf.getUpdatable().size() : 0;
			JButton later = PluginLook.button(words.get("later"));
			later.setName("later");
			later.addActionListener(e -> done.run());
			JButton main = PluginLook.button(updatable > 0 ? words.get("updateAll", updatable) : words.get("startManage"));
			main.setName(updatable > 0 ? "updateAll" : "manage");
			PluginLook.main(main);
			main.addActionListener(e -> {
				choice = updatable > 0 ? Choice.UPDATE_ALL : Choice.MANAGE;
				done.run();
			});
			JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, PluginSizes.px(8), 0));
			buttons.add(later);
			buttons.add(main);
			JPanel foot = new JPanel(new BorderLayout());
			foot.add(buttons, BorderLayout.EAST);
			if (updatable > 0) {
				JButton manage = PluginLook.link(words.get("startManage"));
				manage.setName("manage");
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
	static Choice ask(JFrame owner, PluginShelf shelf, Plan plan, Locale language) {
		JDialog dialog = new JDialog(owner, new PluginWords(language).get("title"), true);
		Message message = new Message(shelf, plan, language, dialog::dispose);
		dialog.setContentPane(message);
		dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(), javax.swing.KeyStroke.getKeyStroke("ESCAPE"),
				javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
		dialog.setSize(PluginSizes.px(620), Math.min(PluginSizes.px(560), Math.max(PluginSizes.px(300), PluginSizes.px(200 + 34 * plan.named.size() + 60 * plan.others().size()))));
		dialog.setLocationRelativeTo((Component) owner);
		dialog.setVisible(true);
		return message.getChoice();
	}
}
