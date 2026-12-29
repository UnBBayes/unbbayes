package unbbayes.prs.mebn.ssbn;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;

/**
 * The part of a node's table for one combination of its unknown links (#4173). If nobody says what {@code Goal(F1)} is, then {@code Goal(F1)} is a
 * parent, and for each airport the table is the one that the node has when the link is known: with that airport's parents, or with the default
 * distribution if the airport doesn't fit the conditions of the MFrag.
 */
public final class LinkCase {

	private final Map<SSBNNode, String> links;
	private final Map<SSBNNode, List<List<OVInstance>>> parents;
	private final boolean defaultDistribution;
	private final Combinations combinations;
	private Map<SSBNNode, List<List<OVInstance>>> before;

	/**
	 * @param links   the state of each link
	 * @param parents the parents, each with the ways in which its arguments are named in the MFrag; none for a node of the same MFrag
	 */
	LinkCase(Map<SSBNNode, String> links, Map<SSBNNode, List<List<OVInstance>>> parents, boolean defaultDistribution) {
		this(links, parents, defaultDistribution, null);
	}

	/** @param combinations which entities belong together in this case (#4192); null if all do */
	LinkCase(Map<SSBNNode, String> links, Map<SSBNNode, List<List<OVInstance>>> parents, boolean defaultDistribution, Combinations combinations) {
		this.links = links;
		this.parents = parents;
		this.defaultDistribution = defaultDistribution;
		this.combinations = combinations;
	}

	/**
	 * For the ways of building a network that don't know unknown links.
	 * @param known the arguments of the node
	 * @throws SSBNNodeGeneralException if the conditions of the node's MFrag have one, with a message for the user
	 */
	public static void refuse(String node, MFrag mfrag, List<OVInstance> known, KnowledgeBase kb) throws SSBNNodeGeneralException {
		LinkCases.Link link = LinkCases.first(mfrag, known, kb);
		if (link != null) {
			throw new SSBNNodeGeneralException(MessageFormat.format(text("LinkNeedsLaskey"), node, link));
		}
	}

	/**
	 * @param ssbn a network after it was built
	 * @throws SSBNNodeGeneralException if a node depends on itself through an unknown link, with a message for the user
	 */
	public static void checkCycles(SSBN ssbn) throws SSBNNodeGeneralException {
		Map.Entry<LinkCases.Link, SimpleSSBNNode> cycle = LinkCases.cycle(ssbn.getSimpleSsbnNodeList());
		if (cycle != null) {
			throw new SSBNNodeGeneralException(MessageFormat.format(text("LinkCycle"), cycle.getKey(), cycle.getValue().getShortName()));
		}
	}

	private static String text(String key) {
		return unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName()).getString(key);
	}

	/** @return the links that decide whether this case holds, each with its state */
	public Map<SSBNNode, String> getLinks() {
		return Collections.unmodifiableMap(links);
	}

	/** @return the parents that the script sees; a link is one of them only if the model has it as a parent */
	public Collection<SSBNNode> getParents() {
		return Collections.unmodifiableSet(parents.keySet());
	}

	public boolean isUsingDefaultDistribution() {
		return defaultDistribution;
	}

	/** @return which entities belong together in this case (#4192); null if all do, or if no set of the script has two variables */
	public Combinations getCombinations() {
		return combinations;
	}

	/** Gives the parents the names that they have in the MFrag in this case. Call {@link #leave} afterwards. */
	public void enter(MFrag mfrag) throws MEBNException {
		before = new LinkedHashMap<SSBNNode, List<List<OVInstance>>>();
		for (Map.Entry<SSBNNode, List<List<OVInstance>>> parent : parents.entrySet()) {
			if (!parent.getValue().isEmpty()) {
				before.put(parent.getKey(), new ArrayList<List<OVInstance>>(parent.getKey().getAllArgumentsForMFrag(mfrag)));
				parent.getKey().setAllArgumentsForMFrag(mfrag, parent.getValue());
			}
			parent.getKey().turnArgumentsForMFrag(mfrag);
		}
	}

	public void leave(MFrag mfrag) {
		for (Map.Entry<SSBNNode, List<List<OVInstance>>> parent : before.entrySet()) {
			parent.getKey().setAllArgumentsForMFrag(mfrag, parent.getValue());
		}
	}

	/** @return the links as in {@code Goal(F1) = A1} */
	@Override
	public String toString() {
		List<String> out = new ArrayList<String>();
		for (Map.Entry<SSBNNode, String> link : links.entrySet()) {
			out.add(unbbayes.prs.mebn.compiler.lpd.Lpd2Numbers.label(link.getKey()) + " = " + link.getValue());
		}
		return String.join(", ", out);
	}
}
