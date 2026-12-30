import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.Point;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.PrintStream;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JTabbedPane;
import javax.swing.text.JTextComponent;
import javax.swing.SwingUtilities;

/**
 * The tries by hand of the new MEBN editor (issue #2967), run inside the app that people download: a Java agent that moves the
 * real mouse of one of GitHub's Windows computers. It refuses to start anywhere else.
 */
public final class HandTries {

	private static PrintStream report;
	private static File pictures;
	private static Robot robot;

	public static void premain(String folder, Instrumentation instrumentation) {
		if (!"github-hosted".equals(System.getenv("RUNNER_ENVIRONMENT")) || !"Windows".equals(System.getenv("RUNNER_OS"))) {
			System.err.println("HandTries moves the real mouse: it runs on GitHub's Windows computers only.");
			System.exit(2);
		}
		Thread script = new Thread(() -> run(new File(folder)), "hand-tries");
		script.setDaemon(true);
		script.start();
	}

	private static int failed;
	private static int shot = 1;

	/** Opens the report and the mouse, for a script of another class ({@link PluginTries}). */
	static void start(File folder) throws Exception {
		folder.mkdirs();
		pictures = folder;
		report = new PrintStream(new java.io.FileOutputStream(new File(folder, "report.txt"), true), true, "UTF-8");
		robot = new Robot();
		robot.setAutoDelay(40);
		File[] taken = folder.listFiles((where, name) -> name.endsWith(".png"));
		shot = taken == null ? 1 : taken.length + 1; // the process before took the first ones
	}

	private static void run(File folder) {
		try {
			folder.mkdirs();
			pictures = folder;
			report = new PrintStream(new File(folder, "report.txt"), "UTF-8");
			waitForFrame();
			robot = new Robot();
			robot.setAutoDelay(40);
			Thread.sleep(3000);
			say("screen: " + Toolkit.getDefaultToolkit().getScreenSize());
			script(new File(System.getProperty("user.dir")), folder);
		} catch (Throwable e) {
			failed++;
			if (report != null) {
				e.printStackTrace(report);
			}
			e.printStackTrace();
		}
		if (report != null) {
			say(failed == 0 ? "all passed" : failed + " failed");
			report.close();
		}
		Runtime.getRuntime().halt(failed == 0 ? 0 : 1);
	}

	/** One step of the list; a failure is recorded, with a picture, and the next step is still tried. */
	private interface Step {
		void run() throws Exception;
	}

	/** The short run of MEBN's own ZIP, added by a user to an app without MEBN. */
	private static final boolean ADDED = "added".equals(System.getenv("HAND_TRIES_MEBN"));

	private static final List<String> OF_THE_SHORT_RUN = java.util.Arrays.asList("opens-in-todays-editor", "options-new-editor",
			"new-editor-opens", "draw-node-and-arc", "save-what-was-drawn");

	/** How many resident nodes the model that is open has. */
	private static int residents() throws Exception {
		return onEdt(() -> {
			int count = 0;
			for (Object mfrag : (List<?>) call(model(), "getDomainMFragList")) {
				count += ((List<?>) call(mfrag, "getResidentNodeList")).size();
			}
			return count;
		});
	}

	private static void step(String name, Step step) {
		if (ADDED && !OF_THE_SHORT_RUN.contains(name)) {
			return;
		}
		try {
			step.run();
			settle();
			say("PASS " + name);
			picture(name);
		} catch (Throwable e) {
			failed++;
			say("FAIL " + name + ": " + e);
			e.printStackTrace(report);
			try {
				picture(name + "-failed");
				onEdt(() -> {
					dumpAll();
					return null;
				});
				press(KeyEvent.VK_ESCAPE);
				// a dialog left open would fail every step after this one
				onEdt(() -> {
					for (Window window : Window.getWindows()) {
						if (window instanceof java.awt.Dialog && window.isShowing()) {
							window.dispose();
						}
					}
					return null;
				});
			} catch (Throwable again) {
				again.printStackTrace(report);
			}
		}
	}

	private static void script(File unused, File folder) throws Exception {
		File example = new File(System.getenv("HAND_TRIES_EXAMPLE"));
		// the steps below save over the example, with nodes of their own: questions are asked of a copy made before that. A .ubf
		// keeps its model in the .owl beside it, so the whole folder is copied
		File untouched = new File(folder.getParentFile(), "StarTrek-fresh");
		untouched.mkdirs();
		for (File one : example.getParentFile().listFiles()) {
			java.nio.file.Files.copy(one.toPath(), new File(untouched, one.getName()).toPath());
		}
		File fresh = new File(untouched, example.getName());

		onEdt(() -> { // the app's window in front, as large as the screen
			for (java.awt.Frame one : java.awt.Frame.getFrames()) {
				if (one.isShowing()) {
					one.setExtendedState(java.awt.Frame.MAXIMIZED_BOTH);
					one.toFront();
				}
			}
			return null;
		});
		settle();
		// Windows gives the keys to a window that is clicked, not to one that asks: the title bar, right of the menus. The
		// bottom corner of the start page has a link, which opens a browser over the app
		clickAt(onEdt(() -> {
			for (java.awt.Frame one : java.awt.Frame.getFrames()) {
				if (one.isShowing()) {
					Point at = one.getLocationOnScreen();
					return new Point(at.x + one.getWidth() * 72 / 100, at.y + 20);
				}
			}
			throw new AssertionError("no window of the app");
		}));

		step("opens-in-todays-editor", () -> {
			open(example);
			waitFor("today's editor", () -> find(c -> "Open MEBN Options".equals(tip(c))));
		});

		step("options-new-editor", () -> {
			chooseNewEditor(true);
			closeEditor(); // or its window stays behind the next one
		});

		step("new-editor-opens", () -> {
			open(example);
			waitFor("the new editor", () -> named("mfragCanvas"));
			check(mfrag() != null, "an MFrag is shown");
			String from = onEdt(() -> named("mebnEditor").getClass().getProtectionDomain().getCodeSource().getLocation().toString());
			say("MEBN's editor was loaded from " + from);
			check(from.contains("/plugins/") && from.contains(".unbbayes") == ADDED,
					ADDED ? "from the user's own plug-ins folder" : "from the app's own plug-ins");
		});

		String[] drawn = new String[2]; // the names at the two ends of the arc that is drawn
		step("draw-node-and-arc", () -> {
			Object mfrag = mfrag();
			int nodes = nodes(mfrag).size();
			int edges = edges(mfrag).size();
			click(waitFor("the resident tool", () -> named("toolResident")));
			clickAt(emptySpot(mfrag));
			waitFor("one node more", () -> nodes(mfrag()).size() == nodes + 1 ? Boolean.TRUE : null);
			Object made = nodes(mfrag()).get(nodes);
			Object from = nodes(mfrag()).get(0);
			say("made " + call(made, "getName") + ", arc from " + call(from, "getName"));
			press(KeyEvent.VK_ESCAPE);
			click(waitFor("the arc tool", () -> named("toolArc")));
			Point[] ends = centres(from, made);
			drag(ends[0], ends[1]);
			waitFor("one arc more", () -> edges(mfrag()).size() == edges + 1 ? Boolean.TRUE : null);
			drawn[0] = (String) call(from, "getName");
			drawn[1] = (String) call(made, "getName");
			check(hasArc(mfrag(), drawn[0], drawn[1]), "the arc goes from " + drawn[0] + " to " + drawn[1]);
			press(KeyEvent.VK_ESCAPE);
		});

		step("save-what-was-drawn", () -> {
			int count = nodes(mfrag()).size();
			int arcs = edges(mfrag()).size();
			String shown = (String) call(mfrag(), "getName");
			press(KeyEvent.VK_CONTROL, KeyEvent.VK_S);
			click(waitFor("File saved, OK", () -> find(c -> c instanceof AbstractButton && "OK".equals(((AbstractButton) c).getText()))));
			closeEditor();
			open(example);
			waitFor("the new editor", () -> named("mfragCanvas"));
			Object mfrag = null;
			for (Object one : (List<?>) call(model(), "getDomainMFragList")) {
				if (shown.equals(call(one, "getName"))) {
					mfrag = one;
				}
			}
			check(mfrag != null, shown + " is read again");
			check(nodes(mfrag).size() == count, "it has " + count + " nodes: " + nodes(mfrag).size());
			check(edges(mfrag).size() == arcs, "it has " + arcs + " arcs: " + edges(mfrag).size());
			check(hasArc(mfrag, drawn[0], drawn[1]), "the arc still goes from " + drawn[0] + " to " + drawn[1]);
			// a model opened again may show another MFrag first: what follows goes on in this one
			Object again = mfrag;
			Component editor = named("mebnEditor");
			onEdt(() -> call(editor, "showMFrag", again));
			settle();
		});

		step("cut-and-paste", () -> {
			int nodes = nodes(mfrag()).size();
			// the node that was drawn: after a save and a new reading, the last of the list may be another, and cutting a variable asks
			clickAt(centre(node(drawn[1])));
			press(KeyEvent.VK_CONTROL, KeyEvent.VK_X);
			waitFor("the node cut", () -> nodes(mfrag()).size() == nodes - 1 ? Boolean.TRUE : null);
			press(KeyEvent.VK_CONTROL, KeyEvent.VK_V);
			waitFor("the node pasted", () -> nodes(mfrag()).size() == nodes ? Boolean.TRUE : null);
		});

		// Adding a node or an arc is not a step of Undo in this editor; moving a node and Arrange are
		step("move-arrange-undo", () -> {
			Object node = nodes(mfrag()).get(nodes(mfrag()).size() - 1);
			String loaded = places();
			Point from = centre(node);
			drag(from, new Point(from.x + 60, from.y + 20));
			waitFor("the node moved", () -> places().equals(loaded) ? null : Boolean.TRUE);
			String moved = places();
			click(waitFor("Arrange", () -> named("arrange")));
			waitFor("the nodes arranged", () -> places().equals(moved) ? null : Boolean.TRUE);
			String arranged = places();
			press(KeyEvent.VK_CONTROL, KeyEvent.VK_Z);
			waitFor("Arrange undone", () -> places().equals(moved) ? Boolean.TRUE : null);
			press(KeyEvent.VK_CONTROL, KeyEvent.VK_SHIFT, KeyEvent.VK_Z);
			waitFor("Arrange done again", () -> places().equals(arranged) ? Boolean.TRUE : null);
		});

		step("map-and-back", () -> {
			click(waitFor("Map", () -> named("viewMap")));
			waitFor("the map", () -> named("mapCanvas"));
			picture("map");
			click(waitFor("Model", () -> named("viewModel")));
			waitFor("the model view", () -> named("mfragCanvas"));
		});

		step("zoom-buttons-and-wheel", () -> {
			Component canvas = waitFor("the canvas", () -> named("mfragCanvas"));
			Supplier<Double> zoom = () -> ((Number) call(canvas, "getZoom")).doubleValue();
			double before = zoom.get();
			click(waitFor("zoom in", () -> named("zoomIn")));
			check(zoom.get() > before, "zoom in zooms in");
			click(waitFor("zoom out", () -> named("zoomOut")));
			double back = zoom.get();
			move(onEdt(() -> { // the middle of what is in sight: the canvas itself runs off a small screen
				java.awt.Rectangle seen = ((JComponent) canvas).getVisibleRect();
				Point at = canvas.getLocationOnScreen();
				return new Point(at.x + (int) seen.getCenterX(), at.y + (int) seen.getCenterY());
			}));
			robot.keyPress(KeyEvent.VK_CONTROL);
			robot.mouseWheel(-1);
			robot.keyRelease(KeyEvent.VK_CONTROL);
			settle();
			check(zoom.get() > back, "Ctrl and the wheel zoom in");
			click(waitFor("Fit", () -> named("zoomFit")));
		});

		Object[] made = new Object[1];
		int[] states = new int[1];
		step("inspector-new-resident", () -> {
			int count = nodes(mfrag()).size();
			click(waitFor("the resident tool", () -> named("toolResident")));
			clickAt(emptySpot(mfrag()));
			waitFor("one node more", () -> nodes(mfrag()).size() == count + 1 ? Boolean.TRUE : null);
			press(KeyEvent.VK_ESCAPE);
			Object node = nodes(mfrag()).get(count);
			made[0] = call(node, "getName");
			clickAt(centre(node));
			inspector("nodeName");
		});

		step("inspector-states", () -> {
			click(inspector("editStates"));
			// a new node is True or false, which has no states of its own to type
			click(waitFor("A list of states", () -> named("valuesLIST")));
			waitFor("the field for a new state", () -> named("newState"));
			int had = ((List<?>) call(node(made[0]), "getPossibleValueLinkList")).size();
			for (String state : new String[] { "low", "high" }) {
				Component field = waitFor("the new state's field", () -> {
					Component found = named("newState");
					return found == null ? null : find(found, c -> c instanceof JTextComponent);
				});
				click(field);
				type(state);
				click(waitFor("Add", () -> named("addState")));
			}
			waitFor("two states more",
					() -> ((List<?>) call(node(made[0]), "getPossibleValueLinkList")).size() == had + 2 ? Boolean.TRUE : null);
			states[0] = had + 2;
			picture("states-page");
			click(waitFor("back", () -> named("back")));
		});

		step("inspector-arguments", () -> {
			int before = ((List<?>) call(node(made[0]), "getOrdinaryVariableList")).size();
			click(inspector("editArguments"));
			click(waitFor("Add argument", () -> named("addArgument")));
			// a list opens below the box: the keys choose its first variable
			press(java.awt.event.KeyEvent.VK_DOWN);
			press(java.awt.event.KeyEvent.VK_ENTER);
			waitFor("one argument more",
					() -> ((List<?>) call(node(made[0]), "getOrdinaryVariableList")).size() == before + 1 ? Boolean.TRUE : null);
			picture("arguments-page");
			click(waitFor("back", () -> named("back")));
		});

		step("inspector-description", () -> {
			select(made[0]);
			click(inspector("description"));
			type("tried by hand");
			say("in the field: " + onEdt(() -> named("description") == null ? "(no field)"
					: ((JTextComponent) named("description")).getText()));
			press(KeyEvent.VK_TAB); // leaving the field writes it
			waitFor("the description",
					() -> "tried by hand".equals(call(node(made[0]), "getDescription")) ? Boolean.TRUE : null);
		});

		step("inspector-appearance", () -> {
			select(made[0]);
			click(inspector("colour"));
			click(inspector("colourBlue"));
		});

		step("inspector-copies", () -> {
			Object mfrag = mfrag();
			int inputs = ((List<?>) call(mfrag, "getInputNodeList")).size();
			click(waitFor("the input tool", () -> named("toolInput")));
			clickAt(emptySpot(mfrag));
			waitFor("one input more", () -> ((List<?>) call(mfrag, "getInputNodeList")).size() == inputs + 1 ? Boolean.TRUE : null);
			Object input = ((List<?>) call(mfrag, "getInputNodeList")).get(inputs);
			click(inspector("chooseCopied"));
			click(waitFor("the filter", () -> named("filterResidents")));
			type("CloakMode");
			press(KeyEvent.VK_ENTER);
			waitFor("a copy of CloakMode", () -> {
				Object copied = call(input, "getInputInstanceOf");
				return copied != null && "CloakMode".equals(call(copied, "getName")) ? Boolean.TRUE : null;
			});
		});

		step("save-and-read-again", () -> {
			int count = nodes(mfrag()).size();
			int arcs = edges(mfrag()).size();
			String shown = (String) call(mfrag(), "getName");
			press(KeyEvent.VK_CONTROL, KeyEvent.VK_S);
			click(waitFor("File saved, OK", () -> find(c -> c instanceof AbstractButton && "OK".equals(((AbstractButton) c).getText()))));
			closeEditor();
			open(example);
			waitFor("the new editor", () -> named("mfragCanvas"));
			Object mfrag = null;
			for (Object one : (List<?>) call(model(), "getDomainMFragList")) {
				if (shown.equals(call(one, "getName"))) {
					mfrag = one;
				}
			}
			check(mfrag != null, shown + " is read again");
			check(nodes(mfrag).size() == count, "it has " + count + " nodes: " + nodes(mfrag).size());
			check(edges(mfrag).size() == arcs, "it has " + arcs + " arcs: " + edges(mfrag).size());
			Object node = null;
			for (Object one : nodes(mfrag)) {
				if (made[0].equals(call(one, "getName"))) {
					node = one;
				}
			}
			check(node != null, made[0] + " is read again");
			check(((List<?>) call(node, "getPossibleValueLinkList")).size() == states[0], "with its " + states[0] + " states");
			check("tried by hand".equals(call(node, "getDescription")), "with its description");
		});

		step("to-todays-editor-and-back", () -> {
			click(waitFor("More", () -> named("more")));
			click(waitFor("Options", () -> named("options")));
			click(waitFor("Miscellaneous", () -> named("tabMiscellaneous")));
			picture("mebn-options");
			click(waitFor("the classic editor's box", () -> named("optionClassicEditor")));
			Component ok = waitFor("OK", () -> named("ok"));
			if (onEdt(() -> ok.getLocationOnScreen().y + ok.getHeight() > java.awt.Toolkit.getDefaultToolkit().getScreenSize().height)) {
				say("FOUND: the OK button of MEBN options is below the screen; Enter is pressed instead");
				press(KeyEvent.VK_ENTER);
			} else {
				click(ok);
			}
			waitFor("the options to close", () -> named("ok") == null ? Boolean.TRUE : null);
			closeEditor();
			open(example);
			waitFor("today's editor", () -> find(c -> "Open MEBN Options".equals(tip(c))));
			picture("todays-editor-again");
			chooseNewEditor(false);
			closeEditor();
			open(example);
			waitFor("the new editor", () -> named("mfragCanvas"));
		});

		step("save-picture", () -> {
			click(waitFor("More", () -> named("more")));
			click(waitFor("Save as picture", () -> menuItem("Save as picture\u2026")));
			javax.swing.JFileChooser chooser = (javax.swing.JFileChooser) waitFor("the chooser",
					() -> find(c -> c instanceof javax.swing.JFileChooser));
			File[] chosen = new File[1];
			Component field = waitFor("its name field", () -> find(chooser, c -> c instanceof JTextComponent));
			String name = onEdt(() -> ((JTextComponent) field).getText());
			chosen[0] = new File(onEdt(() -> chooser.getCurrentDirectory()), name);
			click(field);
			press(KeyEvent.VK_ENTER);
			waitFor("the picture " + chosen[0], () -> chosen[0].length() > 0 ? Boolean.TRUE : null);
			say("picture saved: " + chosen[0] + ", " + chosen[0].length() + " bytes");
			java.nio.file.Files.copy(chosen[0].toPath(), new File(pictures, "saved-as-picture.png").toPath(),
					java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		});

		step("open-the-example-again", () -> {
			closeEditor();
			open(fresh);
			waitFor("the new editor", () -> named("mfragCanvas"));
		});

		step("load-evidence", () -> {
			click(waitFor("Knowledge base", () -> named("knowledgeBase")));
			click(waitFor("Load evidence", () -> menuItem("Load evidence\u2026")));
			choose(new File(untouched, "KnowledgeBase_Situation1.plm"));
			waitFor("observations", () -> findings() > 0 ? Boolean.TRUE : null);
			say("observations: " + findings());
		});

		step("ask", () -> {
			click(waitFor("Ask", () -> named("ask")));
			waitFor("what to ask", () -> named("queryNodes"));
		});

		for (String asked : new String[] { "HarmPotential", "DangerToSelf" }) {
			step("answer-" + asked, () -> {
				ask(asked);
				long start = System.currentTimeMillis();
				boolean cancel = false;
				while (onEdt(() -> named("beliefsView") == null && named("queryMessage") == null)) {
					cancel = cancel || onEdt(() -> named("queryStop") != null);
					check(System.currentTimeMillis() - start < 180_000, "no answer in 3 minutes");
					Thread.sleep(50);
				}
				say(asked + " answered in " + (System.currentTimeMillis() - start) + " ms; Cancel was " + (cancel ? "" : "not ") + "seen");
				check(onEdt(() -> named("beliefsView") != null), "the beliefs show");
			});
		}

		step("beliefs-and-back", () -> {
			click(waitFor("Model", () -> named("viewModel")));
			waitFor("the model", () -> named("mfragCanvas"));
			click(waitFor("Beliefs", () -> {
				Component button = named("viewBeliefs");
				return button != null && button.isEnabled() ? button : null;
			}));
			waitFor("the beliefs", () -> named("beliefsView"));
			picture("beliefs-again");
			click(waitFor("Model", () -> named("viewModel")));
			waitFor("the model", () -> named("mfragCanvas"));
		});

		step("ask-and-cancel", () -> {
			atOnce = true; // the answer may take less than the pauses of an ordinary click
			try {
				askAtTheLastTime("DangerToSelf");
				Component stop = waitFor("Cancel", () -> named("queryStop"));
				move(middle(stop));
				robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
				robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
			} finally {
				atOnce = false;
			}
			waitFor("Ask again", () -> {
				Component button = named("askNow");
				return button != null && button.isEnabled() && named("queryStop") == null ? button : null;
			});
			check(onEdt(() -> named("beliefsView") == null), "no answer shows after Cancel");
		});

		step("save-and-close-while-asking", () -> {
			int residents = residents();
			atOnce = true;
			try {
				askAtTheLastTime("DangerToSelf");
				robot.keyPress(KeyEvent.VK_CONTROL);
				robot.keyPress(KeyEvent.VK_S);
				robot.keyRelease(KeyEvent.VK_S);
				robot.keyRelease(KeyEvent.VK_CONTROL);
				say("still answering at the save: " + onEdt(() -> named("queryStop") != null));
				picture("saved-while-asking");
				click(waitFor("File saved, OK", () -> find(c -> c instanceof AbstractButton && "OK".equals(((AbstractButton) c).getText()))));
				// the first question's answer would take the panel's place under the second
				waitFor("the first answer", () -> named("queryStop") == null ? Boolean.TRUE : null);
				settle();
				askAtTheLastTime("DangerToSelf");
				say("still answering at the close: " + onEdt(() -> named("queryStop") != null));
				closeEditor();
			} finally {
				atOnce = false;
			}
			open(fresh);
			waitFor("the new editor", () -> named("mfragCanvas"));
			check(residents() == residents, "the saved file has " + residents + " resident nodes: " + residents());
		});
	}

	/** In today's editor: unticks <i>Open models in the classic editor</i> in its options. */
	private static void chooseNewEditor(boolean first) throws Exception {
		click(waitFor("the MEBN Options button", () -> find(c -> "Open MEBN Options".equals(tip(c)))));
		JTabbedPane tabs = (JTabbedPane) waitFor("the options' tabs",
				() -> find(c -> c instanceof JTabbedPane && ((JTabbedPane) c).indexOfTab("Miscellaneous") >= 0));
		Point tab = onEdt(() -> {
			java.awt.Rectangle r = tabs.getBoundsAt(tabs.indexOfTab("Miscellaneous"));
			Point at = tabs.getLocationOnScreen();
			return new Point(at.x + r.x + r.width / 2, at.y + r.y + r.height / 2);
		});
		clickAt(tab);
		Component box = waitFor("the classic editor's box",
				() -> find(c -> c instanceof AbstractButton && "Open models in the classic editor".equals(((AbstractButton) c).getText())));
		check(((AbstractButton) box).isSelected(), first ? "the classic editor is the default" : "the box is on");
		click(box);
		check(!((AbstractButton) box).isSelected(), "the box is off");
		click(waitFor("Confirm", () -> find(c -> c instanceof AbstractButton && "Confirm".equals(((AbstractButton) c).getText()))));
	}

	/** Clicks the node on the canvas, closing first a panel that lies over it in a narrow window. */
	private static void select(Object name) throws Exception {
		if (onEdt(() -> named("details") != null && ((AbstractButton) named("details")).isSelected())) {
			click(waitFor("Details", () -> named("details")));
		}
		clickAt(centre(node(name)));
	}

	/** If <b>Ask now</b> is clicked without the pause after it. */
	private static boolean atOnce;

	/** As {@link #ask}, but of the last time step, which the answer takes longest for. */
	private static void askAtTheLastTime(String asked) throws Exception {
		ask(asked, true);
	}

	private static void ask(String asked) throws Exception {
		ask(asked, false);
	}

	/** Opens the question's panel if it is not open, chooses the node in it and presses Ask. */
	private static void ask(String asked, boolean last) throws Exception {
		if (onEdt(() -> named("queryNodes") == null)) {
			click(waitFor("Model", () -> named("viewModel")));
			click(waitFor("Ask", () -> named("ask")));
		}
		javax.swing.JTree tree = (javax.swing.JTree) waitFor("what to ask", () -> named("queryNodes"));
		// the filter leaves one row: on a small screen the list shows few, and lies partly out of the panel
		// focused from inside: a click on it went to the box that had the focus, which the panel had been scrolled to
		Component filter = waitFor("the filter", () -> named("queryFilter"));
		onEdt(() -> filter.requestFocusInWindow());
		settle();
		press(KeyEvent.VK_CONTROL, KeyEvent.VK_A);
		type(asked);
		// Home chooses the only row, wherever the panel is scrolled to
		onEdt(() -> tree.requestFocusInWindow());
		settle();
		press(KeyEvent.VK_HOME);
		check(onEdt(() -> tree.getSelectionPath() != null && asked.equals(call(
				((javax.swing.tree.DefaultMutableTreeNode) tree.getSelectionPath().getLastPathComponent()).getUserObject(), "getName"))),
				asked + " is chosen in the list");
		if (last) { // the second box is the time step
			Component time = waitFor("the time step's box", () -> {
				List<Component> boxes = all("argument");
				return boxes.size() > 1 ? boxes.get(1) : null;
			});
			onEdt(() -> {
				javax.swing.JComboBox<?> box = (javax.swing.JComboBox<?>) (time instanceof javax.swing.JComboBox ? time
						: find(time, c -> c instanceof javax.swing.JComboBox));
				box.setSelectedIndex(box.getItemCount() - 1); // the list's popup has no names to click
				say("asked at " + box.getSelectedItem());
				return null;
			});
			settle();
		}
		onEdt(() -> { // it may be below the fold of the panel
			JComponent below = (JComponent) named("askNow");
			if (below != null) {
				below.scrollRectToVisible(new java.awt.Rectangle(below.getSize()));
			}
			return null;
		});
		settle();
		Component now = waitFor("Ask now", () -> {
			Component button = named("askNow");
			return button != null && button.isEnabled() ? button : null;
		});
		if (atOnce) { // no pause: what comes next is to be done while the answer is being made
			move(middle(now));
			robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
			robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
		} else {
			click(now);
		}
	}

	/** Makes the editor's window as large as the app. */
	/** Closes the editor's tab with Ctrl+W: the window has no inner title bar. */
	private static void closeEditor() throws Exception {
		press(KeyEvent.VK_CONTROL, KeyEvent.VK_W);
		waitFor("the editor to close",
				() -> named("mebnEditor") == null && find(c -> "Open MEBN Options".equals(tip(c))) == null ? Boolean.TRUE : null);
	}

	private static Component menuItem(String words) {
		return find(c -> c instanceof javax.swing.JMenuItem && words.equals(((javax.swing.JMenuItem) c).getText()));
	}

	/** A control of the inspector, brought into sight; the panel is opened first if it is folded. */
	private static Component inspector(String name) throws Exception {
		if (onEdt(() -> named("details") != null)) { // the window is narrow and the panel folds
			if (onEdt(() -> !((AbstractButton) named("details")).isSelected())) {
				click(waitFor("Details", () -> named("details")));
			}
		} else if (onEdt(() -> named("nodeName") == null && named("back") == null && named(name) == null)) {
			// it was closed: Enter on the selected node opens it
			onEdt(() -> named("mfragCanvas").requestFocusInWindow());
			press(java.awt.event.KeyEvent.VK_ENTER);
		}
		// a step that failed may have left one of the node's pages open
		if (onEdt(() -> named("back") != null && named(name) == null)) {
			click(waitFor("back", () -> named("back")));
		}
		Component[] found = new Component[1];
		onEdt(() -> {
			// hidden below the fold counts too: scrolled to before it is looked for in sight
			for (Window window : Window.getWindows()) {
				found[0] = found[0] != null || !window.isShowing() ? found[0] : find(window, c -> name.equals(c.getName()));
			}
			if (found[0] != null) {
				((JComponent) found[0]).scrollRectToVisible(new java.awt.Rectangle(found[0].getSize()));
			}
			return null;
		});
		settle();
		return waitFor(name, () -> named(name));
	}

	// ---- the model, by reflection: the plug-in's classes are not the agent's

	static Object call(Object target, String method, Object... arguments) {
		for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
			for (Method candidate : type.getDeclaredMethods()) {
				if (candidate.getName().equals(method) && candidate.getParameterCount() == arguments.length) {
					try {
						candidate.setAccessible(true);
						return candidate.invoke(target, arguments);
					} catch (ReflectiveOperationException e) {
						throw new AssertionError(method + " on " + type.getName(), e);
					}
				}
			}
		}
		throw new AssertionError("no " + method + " on " + target.getClass().getName());
	}

	private static Object mfrag() {
		Component editor = named("mebnEditor");
		return editor == null ? null : call(call(editor, "getController"), "getCurrentMFrag");
	}

	/** Where the shown MFrag's nodes are, to tell whether any moved. */
	private static String places() {
		StringBuilder places = new StringBuilder();
		for (Object node : nodes(mfrag())) {
			places.append(call(node, "getName")).append(call(node, "getPosition")).append(' ');
		}
		return places.toString();
	}

	private static Object model() {
		Component editor = named("mebnEditor");
		return editor == null ? null : call(editor, "getModel");
	}

	private static Object node(Object name) {
		for (Object node : nodes(mfrag())) {
			if (name.equals(call(node, "getName"))) {
				return node;
			}
		}
		throw new AssertionError("no node " + name);
	}

	private static int findings() {
		int count = 0;
		for (Object mfrag : (List<?>) call(model(), "getDomainMFragList")) {
			for (Object resident : (List<?>) call(mfrag, "getResidentNodeList")) {
				count += ((List<?>) call(resident, "getRandomVariableFindingList")).size();
			}
		}
		return count;
	}

	private static List<?> nodes(Object mfrag) {
		return new ArrayList<Object>((List<?>) call(mfrag, "getNodeList"));
	}

	private static List<?> edges(Object mfrag) {
		return new ArrayList<Object>((List<?>) call(mfrag, "getEdges"));
	}

	private static boolean hasArc(Object mfrag, String from, String to) {
		for (Object arc : edges(mfrag)) {
			if (from.equals(call(call(arc, "getOriginNode"), "getName")) && to.equals(call(call(arc, "getDestinationNode"), "getName"))) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Where on the screen two nodes are drawn, both at once: the canvas is scrolled to hold the two before either point is
	 * worked out, since a scroll between them would leave the first one old.
	 */
	private static Point[] centres(Object first, Object second) throws Exception {
		Component canvas = named("mfragCanvas");
		boolean tooFar = onEdt(() -> {
			java.awt.Rectangle both = toView(canvas, bounds(canvas, first).union(bounds(canvas, second)));
			java.awt.Rectangle seen = ((JComponent) canvas).getVisibleRect();
			return both.width > seen.width || both.height > seen.height;
		});
		if (tooFar) {
			click(waitFor("Fit", () -> named("zoomFit")));
		}
		onEdt(() -> {
			((JComponent) canvas).scrollRectToVisible(toView(canvas, bounds(canvas, first).union(bounds(canvas, second))));
			return null;
		});
		settle();
		return onEdt(() -> {
			Point[] points = new Point[2];
			Object[] both = { first, second };
			for (int i = 0; i < 2; i++) {
				java.awt.Rectangle view = toView(canvas, bounds(canvas, both[i]));
				check(((JComponent) canvas).getVisibleRect().contains(view.getCenterX(), view.getCenterY()),
						call(both[i], "getName") + " is in view with the other end");
				points[i] = screen(canvas, view);
			}
			return points;
		});
	}

	private static java.awt.Rectangle bounds(Component canvas, Object node) {
		Object shape = call(canvas, "getNodeUShape", node);
		check(shape != null, call(node, "getName") + " is drawn");
		return ((Component) shape).getBounds();
	}

	/** Where on the screen a node of the model is drawn. */
	private static Point centre(Object node) throws Exception {
		Component canvas = named("mfragCanvas");
		return onEdt(() -> {
			Object shape = call(canvas, "getNodeUShape", node);
			check(shape != null, call(node, "getName") + " is drawn");
			java.awt.Rectangle bounds = ((Component) shape).getBounds();
			((JComponent) canvas).scrollRectToVisible(toView(canvas, bounds));
			return screen(canvas, toView(canvas, bounds));
		});
	}

	private static java.awt.Rectangle toView(Component canvas, java.awt.Rectangle model) {
		double zoom = ((Number) call(canvas, "getZoom")).doubleValue();
		return new java.awt.Rectangle((int) (model.x * zoom), (int) (model.y * zoom), (int) (model.width * zoom),
				(int) (model.height * zoom));
	}

	private static Point screen(Component canvas, java.awt.Rectangle view) {
		Point at = canvas.getLocationOnScreen();
		return new Point(at.x + view.x + view.width / 2, at.y + view.y + view.height / 2);
	}

	/** A spot of the canvas in sight with no node near it. */
	private static Point emptySpot(Object mfrag) throws Exception {
		Point spot = freeSpot(mfrag);
		if (spot == null) { // a small canvas is full of nodes: Fit, as a user would, shows room around them
			click(waitFor("Fit", () -> named("zoomFit")));
			spot = freeSpot(mfrag);
		}
		check(spot != null, "the canvas has an empty spot");
		return spot;
	}

	private static Point freeSpot(Object mfrag) throws Exception {
		JComponent canvas = (JComponent) named("mfragCanvas");
		return onEdt(() -> {
			java.awt.Rectangle seen = canvas.getVisibleRect();
			for (int y = seen.y + 40; y < seen.y + seen.height - 40; y += 10) {
				for (int x = seen.x + 70; x < seen.x + seen.width - 70; x += 10) {
					java.awt.Rectangle room = new java.awt.Rectangle(x - 65, y - 30, 130, 60);
					boolean free = true;
					for (Object node : nodes(mfrag)) {
						Object shape = call(canvas, "getNodeUShape", node);
						free &= shape == null || !toView(canvas, ((Component) shape).getBounds()).intersects(room);
					}
					Point at = canvas.getLocationOnScreen();
					Component top = javax.swing.SwingUtilities.getDeepestComponentAt(javax.swing.SwingUtilities.getWindowAncestor(canvas),
							at.x + x - javax.swing.SwingUtilities.getWindowAncestor(canvas).getX(),
							at.y + y - javax.swing.SwingUtilities.getWindowAncestor(canvas).getY());
					if (free && top == canvas) {
						say("empty spot " + x + "," + y + " of " + seen + " at zoom " + call(canvas, "getZoom") + ": " + top.getClass().getName());
						return new Point(at.x + x, at.y + y);
					}
				}
			}
			return null;
		});
	}

	private static void open(File file) throws Exception {
		press(KeyEvent.VK_CONTROL, KeyEvent.VK_O);
		choose(file);
	}

	/** Types a file's path into the chooser that is up and confirms it. */
	private static void choose(File file) throws Exception {
		Component field = waitFor("the file chooser's name field", () -> {
			Component chooser = find(c -> c instanceof javax.swing.JFileChooser);
			return chooser == null ? null : find(chooser, c -> c instanceof JTextComponent);
		});
		click(field);
		press(KeyEvent.VK_CONTROL, KeyEvent.VK_A);
		type(file.getAbsolutePath());
		press(KeyEvent.VK_ENTER);
		waitFor("the chooser to close", () -> find(c -> c instanceof javax.swing.JFileChooser) == null ? Boolean.TRUE : null);
		settle();
	}

	// ---- finding components

	private static String tip(Component component) {
		return component instanceof JComponent ? ((JComponent) component).getToolTipText() : null;
	}

	/** Every component of this name that shows. */
	private static List<Component> all(String name) {
		List<Component> found = new java.util.ArrayList<Component>();
		for (Window window : Window.getWindows()) {
			find(window, c -> {
				if (name.equals(c.getName())) {
					found.add(c);
				}
				return false;
			});
		}
		return found;
	}

	private static Component named(String name) {
		return find(c -> name.equals(c.getName()));
	}

	/** The first component in sight that matches, the newest windows first: a dialog before what is under it. */
	private static Component find(Predicate<Component> matches) {
		Window[] windows = Window.getWindows();
		for (int i = windows.length - 1; i >= 0; i--) {
			if (windows[i].isShowing()) {
				Component found = find(windows[i], matches);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static Component find(Component component, Predicate<Component> matches) {
		if (!component.isShowing()) {
			return null;
		}
		if (matches.test(component)) {
			return component;
		}
		if (component instanceof Container) {
			for (Component child : ((Container) component).getComponents()) {
				Component found = find(child, matches);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	static <T> T waitFor(String what, Supplier<T> supplier) throws Exception {
		for (int i = 0; i < 150; i++) {
			T value = onEdt(() -> supplier.get());
			if (value != null) {
				return value;
			}
			Thread.sleep(100);
		}
		throw new AssertionError("waited 15 s for " + what);
	}

	interface OnEdt<T> {
		T get() throws Exception;
	}

	static <T> T onEdt(OnEdt<T> work) throws Exception {
		List<T> value = new ArrayList<T>();
		Throwable[] thrown = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				value.add(work.get());
			} catch (Throwable e) {
				thrown[0] = e;
			}
		});
		if (thrown[0] != null) {
			throw new AssertionError(thrown[0].toString(), thrown[0]);
		}
		return value.get(0);
	}

	private static void check(boolean passed, String what) {
		if (!passed) {
			throw new AssertionError("not so: " + what);
		}
	}

	// ---- the mouse and the keys

	static void settle() throws InterruptedException {
		robot.waitForIdle();
		Thread.sleep(400);
	}

	private static void move(Point at) throws InterruptedException {
		robot.mouseMove(at.x, at.y);
		Thread.sleep(150);
	}

	static void clickAt(Point at) throws InterruptedException {
		move(at);
		robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
		robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
		settle();
	}

	static Point middle(Component component) throws Exception {
		return onEdt(() -> {
			Point at = component.getLocationOnScreen();
			return new Point(at.x + component.getWidth() / 2, at.y + component.getHeight() / 2);
		});
	}

	static void click(Component component) throws Exception {
		onEdt(() -> {
			reveal(component, new java.awt.Rectangle(component.getSize()));
			return null;
		});
		settle();
		clickAt(middle(component));
	}

	/**
	 * Scrolls every scroll pane around a part of a component until it shows: a panel that scrolls may hold a list or a field that
	 * scrolls too, and one call to scrollRectToVisible stops at the innermost.
	 */
	static void reveal(Component component, java.awt.Rectangle part) {
		for (Container up = component.getParent(); up != null; up = up.getParent()) {
			if (up instanceof javax.swing.JViewport) {
				Component view = ((javax.swing.JViewport) up).getView();
				if (view instanceof JComponent && view != component) {
					((JComponent) view).scrollRectToVisible(javax.swing.SwingUtilities.convertRectangle(component, part, view));
				}
			}
		}
	}

	private static void drag(Point from, Point to) throws InterruptedException {
		move(from);
		robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
		for (int i = 1; i <= 10; i++) {
			robot.mouseMove(from.x + (to.x - from.x) * i / 10, from.y + (to.y - from.y) * i / 10);
		}
		robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
		settle();
	}

	private static void press(int... keys) throws InterruptedException {
		for (int key : keys) {
			robot.keyPress(key);
		}
		for (int i = keys.length - 1; i >= 0; i--) {
			robot.keyRelease(keys[i]);
		}
		settle();
	}

	/** Types letters, digits and what a path has, as on the US keyboard of GitHub's computers. */
	private static void type(String text) throws InterruptedException {
		for (char c : text.toCharArray()) {
			boolean shift = Character.isUpperCase(c) || c == ':' || c == '_';
			int key = c == ':' ? KeyEvent.VK_SEMICOLON : c == '_' ? KeyEvent.VK_MINUS : c == '\\' ? KeyEvent.VK_BACK_SLASH
					: KeyEvent.getExtendedKeyCodeForChar(c);
			if (shift) {
				robot.keyPress(KeyEvent.VK_SHIFT);
			}
			robot.keyPress(key);
			robot.keyRelease(key);
			if (shift) {
				robot.keyRelease(KeyEvent.VK_SHIFT);
			}
		}
		settle();
	}

	// ---- the record

	private static void dumpAll() {
		for (Window window : Window.getWindows()) {
			if (window.isShowing()) {
				dump(window, 0);
			}
		}
	}

	static Window waitForFrame() throws InterruptedException {
		for (int i = 0; i < 600; i++) {
			if (!GraphicsEnvironment.isHeadless()) {
				for (Window window : Window.getWindows()) {
					if (window.isShowing() && window.getClass().getName().equals("unbbayes.gui.UnBBayesFrame")) {
						return window;
					}
				}
			}
			Thread.sleep(200);
		}
		throw new AssertionError("UnBBayes' window didn't show in two minutes");
	}

	private static void dump(Component component, int depth) {
		String name = component.getName();
		String words = component instanceof AbstractButton ? ((AbstractButton) component).getText() : null;
		if (component.isShowing() && (depth < 2 || name != null || words != null || tip(component) != null)) {
			say(new String(new char[depth]).replace('\0', ' ') + component.getClass().getName() + " name=" + name + " text=" + words
					+ " tip=" + tip(component) + " " + component.getBounds());
		}
		if (component instanceof Container) {
			for (Component child : ((Container) component).getComponents()) {
				dump(child, depth + 1);
			}
		}
	}

	static void say(String line) {
		report.println(line);
		report.flush();
		System.out.println(line);
	}

	static void picture(String name) throws Exception {
		Rectangle screen = new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
		ImageIO.write(robot.createScreenCapture(screen), "png", new File(pictures, String.format("%02d-%s.png", shot++, name)));
	}
}
