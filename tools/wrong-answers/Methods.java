import java.util.List;

/** All methods that the search knows (#4275). A new one gets its line here. */
final class Methods {

	private Methods() {
	}

	static List<Method> all() {
		return List.of(new JunctionTreeMethod(), new ExplanationMethods.MostProbable(), new ExplanationMethods.LeastProbable(false), new ExplanationMethods.LeastProbable(true), new ExplanationMethods.MutualInformation(), new ExplanationMethods.BayesFactor(),
				new DecisionMethod(), new IncrementalMethod(false), new IncrementalMethod(true), new NoisyMethods.JunctionTree(false), new NoisyMethods.JunctionTree(true),
				new NoisyMethods.Table(NoisyMethods.Function.MAX), new NoisyMethods.Table(NoisyMethods.Function.MIN), new NoisyMethods.Table(NoisyMethods.Function.XOR), new NoisyMethods.Table(NoisyMethods.Function.AVERAGE),
				new SectionMethod(true), new SectionMethod(false), new ObjectOrientedMethod(false), new ObjectOrientedMethod(true), new EvaluationMethods.Exact(), new EvaluationMethods.Sampled(),
				new SamplerMethods.Logic(false), new SamplerMethods.Logic(true), new SamplerMethods.LikelihoodWeighting(),
				new SamplerMethods.Gibbs(4), new SamplerMethods.Gibbs(1), new SamplerMethods.SecondOrderWeighting(true), new SamplerMethods.SecondOrderWeighting(false),
				new SamplerMethods.SecondOrderSampling(true), new SamplerMethods.SecondOrderSampling(false),
				new BoundsMethod(false, false), new BoundsMethod(true, false), new BoundsMethod(false, true), new BoundsMethod(true, true),
				new AbsorptionMethod(),
				new MebnMethod(MebnMethod.Way.DEFAULT), new MebnMethod(MebnMethod.Way.NOISY_MAX), new MebnMethod(MebnMethod.Way.GIBBS),
				new MebnMethod(MebnMethod.Way.MSBN), new MedgMethod(),
				new MinerMethod(),
				new SbnMethod(), new PrmMethod(), new PrmRuMethod(false), new PrmRuMethod(true),
				new VirtualEvidenceMethod(),
				new LearningMethod(LearningMethod.Way.FITTER, false, false),
				new LearningMethod(LearningMethod.Way.FITTER, false, true),
				new LearningMethod(LearningMethod.Way.FITTER, true, false),
				new LearningMethod(LearningMethod.Way.FITTER, true, true),
				new LearningMethod(LearningMethod.Way.PRIOR, false, false),
				new LearningMethod(LearningMethod.Way.PRIOR, false, true),
				new LearningMethod(LearningMethod.Way.PRIOR, true, false),
				new LearningMethod(LearningMethod.Way.PRIOR, true, true),
				new LearningMethod(LearningMethod.Way.WINDOW, false, false),
				new LearningMethod(LearningMethod.Way.WINDOW, false, true),
				new LearningMethod(LearningMethod.Way.WINDOW, true, false),
				new LearningMethod(LearningMethod.Way.WINDOW, true, true));
	}
}
