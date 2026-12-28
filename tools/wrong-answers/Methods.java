import java.util.List;

/** All methods that the search knows (#4275). A new one gets its line here. */
final class Methods {

	private Methods() {
	}

	static List<Method> all() {
		return List.of(new JunctionTreeMethod(), new SamplerMethods.Logic(false), new SamplerMethods.Logic(true), new SamplerMethods.LikelihoodWeighting(),
				new SamplerMethods.Gibbs(4), new SamplerMethods.Gibbs(1), new SamplerMethods.SecondOrderWeighting(true), new SamplerMethods.SecondOrderWeighting(false),
				new SamplerMethods.SecondOrderSampling(true), new SamplerMethods.SecondOrderSampling(false));
	}
}
