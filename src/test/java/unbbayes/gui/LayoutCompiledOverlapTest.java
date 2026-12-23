package unbbayes.gui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;

import org.json.JSONObject;
import org.junit.Assume;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.draw.UShape;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * {@code layout_network} keeps nodes apart as they are really painted, compiled or not (issue
 * #2046). The layout ran before the build flow compiled, and a compiled node turns into a belief
 * card at least 250 pixels wide that grows from its top-left corner, so cards placed in 160-pixel
 * boxes overlapped. Here the layout runs, the network compiles in a real editor window, and the
 * bounds of the shapes on the canvas are compared, in edit mode and in the compiled view.
 * <p>
 * Needs a display; run it with the window-placement agent in {@code JAVA_TOOL_OPTIONS} so the
 * window stays off the main screen.
 */
public class LayoutCompiledOverlapTest {

	/** The garden network, piled on one spot, laid out, then compiled: no two cards touch. */
	@Test
	public void gardenCardsDoNotOverlapOnceCompiled() throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		NetworkSession session = new NetworkSession();
		run(session, "new_network", "{'name': 'Garden'}");
		for (String name : new String[] { "Slippery", "Wet", "Sprinkler", "Rain", "Season" }) {
			run(session, "add_node", "{'name': '" + name + "', 'states': ['yes', 'no'], 'x': 100, 'y': 100}");
		}
		arcs(session, new String[][] { { "Season", "Rain" }, { "Season", "Sprinkler" }, { "Rain", "Wet" },
				{ "Sprinkler", "Wet" }, { "Season", "Wet" }, { "Wet", "Slippery" } });
		assertApartOnceCompiled(session);
	}

	/**
	 * A six-state node above two-state ones: its card is much taller than the others, so the row
	 * below must start under the tall card, not under the short ones.
	 */
	@Test
	public void tallCardsPushTheNextRowDown() throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		NetworkSession session = new NetworkSession();
		run(session, "new_network", "{'name': 'Dice'}");
		run(session, "add_node",
				"{'name': 'Die', 'states': ['one', 'two', 'three', 'four', 'five', 'six'], 'x': 100, 'y': 100}");
		run(session, "add_node", "{'name': 'Coin', 'states': ['heads', 'tails'], 'x': 100, 'y': 100}");
		for (String name : new String[] { "Even", "High", "Win" }) {
			run(session, "add_node", "{'name': '" + name + "', 'states': ['yes', 'no'], 'x': 100, 'y': 100}");
		}
		arcs(session, new String[][] { { "Die", "Even" }, { "Die", "High" }, { "Coin", "Win" }, { "Even", "Win" },
				{ "High", "Win" } });
		assertApartOnceCompiled(session);
	}

	/** Lays the network out, then checks the painted shapes in edit mode and once compiled. */
	private static void assertApartOnceCompiled(NetworkSession session) throws Throwable {
		run(session, "layout_network", "{}");
		final ProbabilisticNetwork net = session.getNetwork();
		final AtomicReference<Map<String, Rectangle>> edit = new AtomicReference<Map<String, Rectangle>>();
		final AtomicReference<Map<String, Rectangle>> compiled = new AtomicReference<Map<String, Rectangle>>();
		onEdt(new Runnable() {
			public void run() {
				NetworkWindow window = new NetworkWindow(net);
				try {
					edit.set(bounds(window, net));
					if (!window.getController().compileNetwork()) {
						throw new IllegalStateException("Could not compile " + net);
					}
					window.changeToPNCompilationPane();
					compiled.set(bounds(window, net));
				} finally {
					window.dispose();
				}
			}
		});
		assertApart("edit mode", edit.get());
		assertApart("compiled", compiled.get());
		// the compiled shapes really are the belief cards, else the check above proves nothing
		for (Map.Entry<String, Rectangle> card : compiled.get().entrySet()) {
			assertTrue(card.getKey() + " is a card: " + card.getValue(), card.getValue().width >= 250);
		}
	}

	/** Each node's shape bounds on the window's canvas, after the canvas has redrawn. */
	private static Map<String, Rectangle> bounds(NetworkWindow window, ProbabilisticNetwork net) {
		GraphPane pane = window.getGraphPane();
		pane.update();
		pane.doLayout();
		Map<String, Rectangle> ret = new LinkedHashMap<String, Rectangle>();
		for (Node node : net.getNodes()) {
			UShape shape = pane.getNodeUShape(node);
			assertNotNull("a shape for " + node.getName(), shape);
			ret.put(node.getName(), shape.getBounds());
		}
		return ret;
	}

	private static void assertApart(String mode, Map<String, Rectangle> bounds) {
		List<String> names = new ArrayList<String>(bounds.keySet());
		for (int i = 0; i < names.size(); i++) {
			for (int j = i + 1; j < names.size(); j++) {
				Rectangle a = bounds.get(names.get(i));
				Rectangle b = bounds.get(names.get(j));
				assertFalse(mode + ": " + names.get(i) + " " + a + " overlaps " + names.get(j) + " " + b,
						a.intersects(b));
			}
		}
	}

	private static void arcs(NetworkSession session, String[][] arcs) {
		for (String[] arc : arcs) {
			run(session, "add_edge", "{'from': '" + arc[0] + "', 'to': '" + arc[1] + "'}");
		}
	}

	private static void run(NetworkSession session, String name, String args) {
		ActionResult result = ActionRegistry.standard().run(session, name, new JSONObject(args.replace('\'', '"')));
		if (!result.isOk()) {
			throw new IllegalStateException(name + " failed: " + result);
		}
	}

	private static void onEdt(Runnable task) throws Throwable {
		try {
			SwingUtilities.invokeAndWait(task);
		} catch (InvocationTargetException e) {
			throw e.getCause();
		}
	}
}
