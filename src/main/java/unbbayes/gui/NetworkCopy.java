package unbbayes.gui;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import unbbayes.io.BaseIO;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.io.FileExtensionIODelegator;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.INode;
import unbbayes.prs.LearnedFromFile;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.prs.bn.inference.extension.edge.AbstractEdgeStrengthAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.Debug;

/**
 * A full copy of a window's network (#2991; decision D13 of {@code docs/design/core-5.md}). It writes the network to a temporary
 * file and reads it again, because a format is the only thing that knows all of a network, a plug-in's parts too. The first format
 * that loses nothing, as {@link NetworkContent} tells, is taken. Evidence is no part of it.
 */
final class NetworkCopy {

	/** No format keeps everything. */
	static final class PartsLostException extends Exception {
		private static final long serialVersionUID = 1L;
		private final List<String> parts;

		private PartsLostException(Collection<String> parts) {
			super(String.join(", ", parts));
			this.parts = new ArrayList<String>(parts);
		}

		/** @return the names of the nodes that would lose something, or of the network if it is no node */
		List<String> getParts() {
			return parts;
		}
	}

	/** Core's own nodes. Its XML format keeps all of them. */
	private static final Set<Class<?>> CORE = new HashSet<Class<?>>(
			Arrays.<Class<?>>asList(ProbabilisticNode.class, DecisionNode.class, UtilityNode.class, ContinuousNode.class));

	private NetworkCopy() {
	}

	/**
	 * Quick for a network with only Core's nodes, so a menu can ask it each time. Only with a plug-in's node does it try the formats.
	 * @return the parts that can't be copied; empty if {@link #of} works
	 */
	static List<String> getLostParts(NetworkWindow window) {
		if (window.getSingleEntityNetwork().getNodes().stream().allMatch(node -> CORE.contains(node.getClass()))) {
			return Collections.emptyList();
		}
		try {
			of(window);
			return Collections.emptyList();
		} catch (PartsLostException e) {
			return e.getParts();
		}
	}

	/** @return a copy of the network, without its evidence */
	static SingleEntityNetwork of(NetworkWindow window) throws PartsLostException {
		SingleEntityNetwork original = window.getSingleEntityNetwork();
		Collection<? extends INode> helpers = NetworkWindow.helpers(window.getController().getInferenceAlgorithm());
		NetworkContent content;
		try {
			content = NetworkContent.of(original, helpers);
		} catch (RuntimeException e) { // a plug-in's node that can't be read: then nobody can tell what a copy would lose
			Debug.println(NetworkCopy.class, "Could not read the network to copy it", e);
			throw new PartsLostException(names(null, original));
		}
		Set<String> lost = null;
		for (BaseIO format : formats(window.getIO())) {
			try {
				SingleEntityNetwork copy = writeAndRead(format, original);
				for (INode helper : helpers) { // the nodes of uncertain evidence are written too, but they aren't the user's
					Node written = copy.getNode(helper.getName());
					if (written != null) {
						copy.removeNode(written);
					}
				}
				copy.setNodeSizeWidth(original.getNodeSizeWidth()); // the XML format rounds them
				copy.setRadius(original.getRadius());
				CountCompatibleNetIO.copyCounts(original, copy);
				LearnedFromFile.setText(copy, LearnedFromFile.textOf(original)); // a plug-in's format may not keep it
				Set<String> differences = content.differences(NetworkContent.of(copy, Collections.<INode>emptyList()));
				if (differences.isEmpty()) {
					restoreArcs(window, copy);
					return copy;
				}
				Debug.println(NetworkCopy.class, format.getName() + " would lose " + differences);
				if (lost == null || differences.size() < lost.size()) {
					lost = differences;
				}
			} catch (Exception | LinkageError e) { // a plug-in's format may fail in any way: the next one may work
				Debug.println(NetworkCopy.class, format.getName() + " can't copy this network", e);
			}
		}
		throw new PartsLostException(names(lost, original));
	}

	/** While the strengths of arcs show, the network itself has arcs turned round and other tables. The user didn't draw those. */
	private static void restoreArcs(NetworkWindow window, SingleEntityNetwork copy) {
		IInferenceAlgorithm algorithm = window.getController().getInferenceAlgorithm();
		if (window.isCompiled() && algorithm instanceof AbstractEdgeStrengthAlgorithm) {
			((AbstractEdgeStrengthAlgorithm) algorithm).restoreCopy(copy);
		}
	}

	/** @return the formats that can write, Core's XML first */
	private static List<BaseIO> formats(BaseIO io) {
		List<BaseIO> formats = new ArrayList<BaseIO>();
		formats.add(new XMLBIFIO());
		for (BaseIO each : io instanceof FileExtensionIODelegator ? ((FileExtensionIODelegator) io).getDelegators()
				: Collections.singletonList(io)) {
			String[] extensions = each.getSupportedFileExtensions(false);
			if (each.getClass() != XMLBIFIO.class && extensions != null && extensions.length > 0) {
				formats.add(each);
			}
		}
		return formats;
	}

	private static SingleEntityNetwork writeAndRead(BaseIO format, SingleEntityNetwork network) throws IOException {
		File folder = Files.createTempDirectory("unbbayes-copy").toFile();
		try {
			File file = new File(folder, "network." + format.getSupportedFileExtensions(false)[0]);
			format.save(file, network);
			return (SingleEntityNetwork) format.load(file);
		} finally {
			File[] written = folder.listFiles(); // a format may write a file beside it
			for (File each : written == null ? new File[0] : written) {
				Files.deleteIfExists(each.toPath());
			}
			Files.deleteIfExists(folder.toPath());
		}
	}

	/** @return the nodes of these parts of a {@link NetworkContent}; without any, the nodes that aren't Core's, or the network */
	private static Collection<String> names(Set<String> lost, SingleEntityNetwork network) {
		Set<String> names = new TreeSet<String>();
		for (String part : lost == null ? Collections.<String>emptySet() : lost) {
			if (part.startsWith("node/")) {
				names.add(part.substring("node/".length(), part.lastIndexOf('/')));
			}
		}
		if (names.isEmpty()) {
			names.addAll(network.getNodes().stream().filter(node -> !CORE.contains(node.getClass())).map(Node::getName)
					.collect(Collectors.toList()));
		}
		return names.isEmpty() ? Collections.singleton(String.valueOf(network.getName())) : names;
	}
}
