package unbbayes.gui.mebn.plugin.ontology;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.gui.mebn.plugin.EditorContextListener;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.exception.MEBNException;

/** An editor without a window: it keeps what a tab asks of it, and refuses one name. */
class FakeEditor {

	final List<ResidentNode> added = new ArrayList<ResidentNode>();
	final List<EditorContextListener> listeners = new ArrayList<EditorContextListener>();
	String refused;
	String said;
	/** Both parts; null if there is none. */
	String note;
	Node selected;
	boolean paused;
	int edits;
	unbbayes.prs.mebn.MFrag current;

	EditorContext context(MultiEntityBayesianNetwork model) {
		return (EditorContext) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {EditorContext.class},
				(proxy, method, args) -> {
					switch (method.getName()) {
					case "getModel":
						return model;
					case "getCurrentMFrag":
						return current == null ? model.getDomainMFragList().get(0) : current;
					case "showMFrag":
						current = (unbbayes.prs.mebn.MFrag) args[0];
						return null;
					case "addNode":
						Node node = (Node) args[0];
						if (node.getName().equals(refused)) {
							throw new MEBNException("taken");
						}
						if (args.length == 3) {
							node.setPosition((Double) args[1], (Double) args[2]);
						}
						added.add((ResidentNode) node);
						return null;
					case "edit":
						edits++;
						((Runnable) args[0]).run();
						listeners.forEach(EditorContextListener::modelChanged);
						return null;
					case "addListener":
						listeners.add((EditorContextListener) args[0]);
						return null;
					case "getSelectedNodes":
						return selected == null ? Collections.emptyList() : Collections.singletonList(selected);
					case "selectNode":
						selected = (Node) args[0];
						return null;
					case "say":
						said = (String) args[0];
						return null;
					case "showNote":
						note = args[0] == null ? null : args[0] + " " + args[1];
						return null;
					case "isEditingPaused":
						return paused;
					default:
						return null;
					}
				});
	}
}
