package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Locale;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.actions.AbstractAction;
import unbbayes.actions.Action;
import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.Args;
import unbbayes.actions.NetworkSession;
import unbbayes.actions.Schema;

/**
 * The assistant's tool lists come from the registry and {@link Action#isReadOnly()}, not from
 * hand-typed lists (#862), so an action added later (as {@code move_node} was, in #615) reaches
 * the assistant without anyone remembering to list it.
 */
public class AssistantToolListsTest {

	/** Every standard action is a read tool, an edit tool, or deliberately not offered: one of them. */
	@Test
	public void everyActionIsOfferedOrDeliberatelyNot() {
		for (Action action : ActionRegistry.standard().getActions()) {
			String name = action.getName();
			int lists = (Assistant.READ_TOOLS.contains(name) ? 1 : 0) + (Assistant.EDIT_TOOLS.contains(name) ? 1 : 0)
					+ (Assistant.NOT_OFFERED.contains(name) ? 1 : 0);
			assertEquals(name, 1, lists);
			if (Assistant.READ_TOOLS.contains(name)) {
				assertTrue(name, action.isReadOnly());
			}
			if (Assistant.EDIT_TOOLS.contains(name)) {
				assertFalse(name, action.isReadOnly());
			}
		}
	}

	/** The deny list names only real actions, so a renamed action can't slip past it. */
	@Test
	public void notOfferedNamesRealActions() {
		ActionRegistry registry = ActionRegistry.standard();
		for (String name : Assistant.NOT_OFFERED) {
			assertTrue(name, registry.get(name) != null);
		}
	}

	/** move_node, missing from the old hand-typed lists, is now an edit tool the model sees. */
	@Test
	public void offersMoveNode() {
		assertTrue(Assistant.EDIT_TOOLS.contains("move_node"));
		Set<String> names = Assistant.names(assistant(ActionRegistry.standard()).tools());
		assertTrue(names.toString(), names.contains("move_node"));
	}

	/**
	 * layout_network (#1729) is an edit tool the model sees, and the prompt asks for it once a
	 * build's edges are in, instead of placing nodes one by one.
	 */
	@Test
	public void offersLayoutNetworkAfterABuild() {
		assertTrue(Assistant.EDIT_TOOLS.contains("layout_network"));
		Set<String> names = Assistant.names(assistant(ActionRegistry.standard()).tools());
		assertTrue(names.toString(), names.contains("layout_network"));
		for (boolean askFirst : new boolean[] { false, true }) {
			String prompt = Assistant.systemPrompt(java.util.Locale.ENGLISH, askFirst, false, false);
			assertTrue(prompt, prompt.contains("Once the edges are in, call layout_network once"));
			assertTrue(prompt, prompt.contains("don't place nodes one by one with move_node"));
		}
	}

	/** The tools offered before #862 are all still offered. */
	@Test
	public void keepsTheToolsOfferedBefore() {
		for (String read : new String[] { "describe_network", "get_cpt", "query", "d_separated", "expected_utilities",
				"check_network", "evidence_impact", "suggest_cpt" }) {
			assertTrue(read, Assistant.READ_TOOLS.contains(read));
		}
		for (String edit : new String[] { "add_node", "remove_node", "rename_node", "set_states", "add_edge",
				"remove_edge", "set_cpt", "set_cpt_noisy_or" }) {
			assertTrue(edit, Assistant.EDIT_TOOLS.contains(edit));
		}
	}

	/** An action a plug-in registers is offered too, as a read or an edit tool by its own flag. */
	@Test
	public void offersActionsAPlugInRegisters() {
		ActionRegistry registry = ActionRegistry.standard();
		registry.register(new Extra("count_nodes", true));
		registry.register(new Extra("shuffle_nodes", false));
		assertTrue(Assistant.readTools(registry).contains("count_nodes"));
		assertTrue(Assistant.editTools(registry).contains("shuffle_nodes"));
		JSONArray tools = assistant(registry).tools();
		Set<String> names = Assistant.names(tools);
		assertTrue(names.toString(), names.contains("count_nodes"));
		assertTrue(names.toString(), names.contains("shuffle_nodes"));
		for (int i = 0; i < tools.length(); i++) {
			JSONObject function = tools.getJSONObject(i).getJSONObject("function");
			if (function.getString("name").equals("shuffle_nodes")) {
				// told it is an edit, like the core's edit tools
				assertTrue(function.getString("description"), function.getString("description").contains("(Proposed"));
			}
		}
		// the standard lists are not changed by another registry
		assertFalse(Assistant.READ_TOOLS.contains("count_nodes"));
	}

	private static Assistant assistant(ActionRegistry registry) {
		return new Assistant(new ChatClient(AssistantSettings.of(Provider.OLLAMA, null), new FakeTransport()),
				new SessionWorkspace(new NetworkSession(), registry), registry, null, Locale.ENGLISH);
	}

	/** A stand-in for a plug-in's action. */
	private static final class Extra extends AbstractAction {
		Extra(String name, boolean readOnly) {
			super(name, "A plug-in's action, used to test that the assistant offers it.", Schema.object(), readOnly);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) {
			return ok("Done.", new JSONObject(), false);
		}
	}
}
