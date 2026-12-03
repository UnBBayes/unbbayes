package unbbayes.util.extension.bn.inference;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.util.extension.bn.inference.ICIDistributionTypeHandler.Distribution;

/**
 * This class factorizes nodes in a network when the type of Independence of
 * Causal Influence (ICI) is the one defined in {@link SimpleICICPTConverter}.
 * 
 * It will simply delegate to {@link SimpleICICPTConverter} with
 * {@link Distribution#NOISY_MAX}, {@link Distribution#NOISY_MIN}, and
 * {@link Distribution#NOISY_XOR}.
 * 
 * @author cardialfly
 * 
 */
public class SimpleICITemporalFactorizationHandler implements ICINodeFactorizationHandler {

	private List<ICINodeFactorizationHandler> delegate;

	/**
	 * Default constructor initializing {@link #getDelegate()} with
	 * {@link SimpleICICPTConverter} with {@link Distribution#NOISY_MAX},
	 * {@link Distribution#NOISY_MIN}, and {@link Distribution#NOISY_XOR}
	 */
	public SimpleICITemporalFactorizationHandler() {
		super();
		delegate = new ArrayList<ICINodeFactorizationHandler>(3);
		delegate.add(new SimpleICICPTConverter(Distribution.NOISY_MAX));
		delegate.add(new SimpleICICPTConverter(Distribution.NOISY_MIN));
		delegate.add(new SimpleICICPTConverter(Distribution.NOISY_XOR));
	}

	/**
	 * Default constructor initializing fields.
	 * 
	 * @param delegate : list of {@link ICINodeFactorizationHandler} in which
	 *                 requests to
	 *                 {@link ICINodeFactorizationHandler#isICICompatible(INode, Graph)},
	 *                 {@link ICINodeFactorizationHandler#treatICI(INode, Graph)},
	 *                 and {@link ICINodeFactorizationHandler#undo()} will be
	 *                 delegated to.
	 * 
	 * @see #setDelegate(List)
	 */
	public SimpleICITemporalFactorizationHandler(List<ICINodeFactorizationHandler> delegate) {
		super();
		this.delegate = delegate;
	}

	/**
	 * @param node : the node to test
	 * @param net  : network containing node
	 * @return the first handler in {@link #getDelegate()} to return
	 *         {@link ICINodeFactorizationHandler#isICICompatible(INode, Graph)} ==
	 *         true.
	 */
	public Optional<ICINodeFactorizationHandler> getFirstCompatibleHandler(INode node, Graph net) {
		for (ICINodeFactorizationHandler handler : getDelegate()) {
			if (handler == null) {
				continue;
			}
			if (handler.isICICompatible(node, net)) {
				return Optional.of(handler);
			}
		}
		return Optional.empty();
	}

	/**
	 * Will simply call #getCompatibleHandler(INode, Graph) and
	 * {@link Optional#isPresent()}.
	 */
	@Override
	public boolean isICICompatible(INode node, Graph net) {
		return getFirstCompatibleHandler(node, net).isPresent();
	}

	@Override
	public void treatICI(INode node, Graph net) {
		getFirstCompatibleHandler(node, net)
				// if a compatible handler was present,
				// then invoke its treatICI
				.ifPresent(handler -> handler.treatICI(node, net));

	}

	/**
	 * Invokes {@link ICINodeFactorizationHandler#undo()} for all entries in
	 * {@link #getDelegate()}.
	 */
	@Override
	public void undo() {
		for (ICINodeFactorizationHandler handler : getDelegate()) {
			if (handler == null) {
				continue;
			}
			handler.undo();
		}
	}

	/**
	 * @return list of {@link ICINodeFactorizationHandler} in which requests to
	 *         {@link ICINodeFactorizationHandler#isICICompatible(INode, Graph)},
	 *         {@link ICINodeFactorizationHandler#treatICI(INode, Graph)}, and
	 *         {@link ICINodeFactorizationHandler#undo()} will be delegated to.
	 */
	public List<ICINodeFactorizationHandler> getDelegate() {
		if (delegate == null) {
			delegate = new ArrayList<ICINodeFactorizationHandler>();
		}
		return delegate;
	}

	/**
	 * @param delegate : list of {@link ICINodeFactorizationHandler} in which
	 *                 requests to
	 *                 {@link ICINodeFactorizationHandler#isICICompatible(INode, Graph)},
	 *                 {@link ICINodeFactorizationHandler#treatICI(INode, Graph)},
	 *                 and {@link ICINodeFactorizationHandler#undo()} will be
	 *                 delegated to.
	 */
	public void setDelegate(List<ICINodeFactorizationHandler> delegate) {
		this.delegate = delegate;
	}

}
