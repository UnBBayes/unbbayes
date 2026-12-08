package unbbayes.actions;

import org.junit.Test;

/**
 * Issue #789: remove_node, and query, failed with ArrayIndexOutOfBoundsException after set_states,
 * because state left from a compile before the edits still had the old number of states.
 */
public class RemoveNodeAfterSetStatesTest extends ActionTestSupport {

	@Test
	public void theReportedSequence() {
		ok("new_network", "{'name': 'Garden'}");
		ok("add_node", "{'name': 'Rain', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'Sprinkler', 'states': ['on', 'off']}");
		ok("add_node", "{'name': 'WetGrass', 'states': ['yes', 'no']}");
		ok("add_edge", "{'from': 'Rain', 'to': 'WetGrass'}");
		ok("add_edge", "{'from': 'Sprinkler', 'to': 'WetGrass'}");
		ok("set_cpt", "{'node': 'Rain', 'probabilities': [0.2, 0.8]}");
		ok("set_cpt", "{'node': 'WetGrass', 'probabilities': [[0.99, 0.01], [0.9, 0.1], [0.8, 0.2], [0, 1]]}");
		ok("set_cpt", "{'node': 'Sprinkler', 'probabilities': [0.25, 0.75]}");
		ok("set_evidence", "{'evidence': {'WetGrass': 'yes', 'Rain': {'not': 'no'}}}");
		ok("rename_node", "{'name': 'Rain', 'new_name': 'Storm'}");
		ok("clear_evidence", "{'nodes': ['Storm']}");
		ok("remove_edge", "{'from': 'Sprinkler', 'to': 'WetGrass'}");
		ok("set_states", "{'name': 'Sprinkler', 'states': ['on', 'off', 'broken']}");
		ok("remove_node", "{'name': 'WetGrass'}");
		ok("query", "{'targets': ['Storm', 'Sprinkler']}");
	}

	@Test
	public void removeAfterTheStatesOfAFormerCoParentChange() {
		ok("new_network", "{'name': 'Small'}");
		ok("add_node", "{'name': 'A', 'states': ['a', 'b']}");
		ok("add_node", "{'name': 'B', 'states': ['a', 'b']}");
		ok("add_node", "{'name': 'C', 'states': ['a', 'b']}");
		ok("add_edge", "{'from': 'A', 'to': 'C'}");
		ok("add_edge", "{'from': 'B', 'to': 'C'}");
		ok("set_evidence", "{'evidence': {'C': 'a'}}"); // compiles
		ok("remove_edge", "{'from': 'B', 'to': 'C'}");
		ok("set_states", "{'name': 'B', 'states': ['a', 'b', 'c']}");
		ok("remove_node", "{'name': 'C'}");
		ok("query", "{'targets': ['A', 'B']}");
		ok("undo", "{}");
		ok("query", "{'targets': ['A', 'B', 'C']}");
	}

	@Test
	public void queryAfterSetStatesOnACompiledNetwork() {
		ok("new_network", "{'name': 'Small'}");
		ok("add_node", "{'name': 'A', 'states': ['a', 'b']}");
		ok("add_node", "{'name': 'B', 'states': ['a', 'b']}");
		ok("add_edge", "{'from': 'A', 'to': 'B'}");
		ok("query", "{'targets': ['A', 'B']}"); // compiles
		ok("set_states", "{'name': 'B', 'states': ['a', 'b', 'c']}");
		ok("query", "{'targets': ['A', 'B']}");
		ok("set_states", "{'name': 'A', 'states': ['a', 'b', 'c']}");
		ok("query", "{'targets': ['A', 'B']}");
	}
}
