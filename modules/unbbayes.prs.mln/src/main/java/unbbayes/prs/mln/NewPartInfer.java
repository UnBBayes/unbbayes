package unbbayes.prs.mln;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import tuffy.ground.partition.PartitionScheme;
import tuffy.infer.InferBucket;
import tuffy.infer.InferPartitioned;
import tuffy.parse.CommandOptions;
import tuffy.util.Settings;
import tuffy.util.TuffyThrownError;
import tuffy.util.Config;
import tuffy.util.UIMan;


/**
 * Tuffy's inference in parts, as Infer runs it by default. An error in the files or in the database is a
 * {@link TuffyThrownError}, whose message says what is wrong; the process goes on (#654).
 */
public class NewPartInfer extends NewInfer{

	/**
	 * @param opt the files and the kind of inference
	 * @return the answers, as the window shows them
	 * @throws TuffyThrownError if Tuffy finds an error; there is no answer then
	 */
	public String run(CommandOptions opt){
		if (!opt.dual) {
			return runOnce(opt);
		}
		// Dual is two runs: MAP as Tuffy does it, then marginal with every query atom (#4932). In one grounding, the
		// atoms added for the marginals would also join the MAP search, whose answer then gets worse.
		boolean marginal = opt.marginal;
		int maxFlips = opt.maxFlips;
		int maxTries = opt.maxTries;
		String fout = opt.fout;
		try {
			opt.dual = false;
			opt.marginal = false;
			opt.fout = fout + ".map";
			String map = new NewPartInfer().runOnce(opt);
			opt.marginal = true;
			opt.maxFlips = maxFlips; // a run that finds 0 here sets it from its own number of atoms
			opt.maxTries = maxTries;
			opt.fout = fout + ".marginal";
			return map + new NewPartInfer().runOnce(opt);
		} finally {
			opt.dual = true;
			opt.marginal = marginal;
			opt.maxFlips = maxFlips;
			opt.maxTries = maxTries;
			opt.fout = fout;
		}
	}

	/**
	 * One grounding and one answer: MAP, or marginal if {@code opt.marginal}.
	 *
	 * @param opt the run's options, not {@code dual}
	 * @return the answer as the Inference tab shows it
	 */
	private String runOnce(CommandOptions opt){
		TuffyCompatibility.startRun();
		// Marginal answers need every query atom: without this, Tuffy leaves out, without a word, the atoms that no
		// formula can make true from the evidence, although their probability is not 0 (#4932). It is Tuffy's
		// -activateAll option, a static setting, so it is put back for the next run (MAP, learning).
		boolean activateAll = Config.mark_all_atoms_active;
		Config.mark_all_atoms_active = activateAll || opt.marginal;
		boolean finished = false;
		try {
			String result = infer(opt);
			finished = true;
			return result;
		} finally {
			Config.mark_all_atoms_active = activateAll;
			if (!finished && db != null) {
				db.close(); // else each failed run keeps a connection
			}
		}
	}

	/**
	 * Runs a part of the inference that Tuffy does on threads of its own. An error there, such as too little memory, ends
	 * only that thread; Tuffy waits for it and goes on, and the answer would be incomplete without a message (#654).
	 * Such a thread has no handler for its errors, so this method is the default one while the work runs.
	 *
	 * @param work the work; it returns when Tuffy's threads have ended
	 * @return what the work returns
	 * @throws TuffyThrownError if one of Tuffy's threads failed, with the first such error as its cause
	 */
	static <T> T withTuffysThreads(Supplier<T> work) {
		final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
		final Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
			if (thread instanceof InferBucket.CompWorker) {
				failure.compareAndSet(null, error);
			} else if (before != null) {
				before.uncaughtException(thread, error);
				return;
			}
			System.err.print("Exception in thread \"" + thread.getName() + "\" "); // as Java does without a handler
			error.printStackTrace();
		});
		T result;
		try {
			result = work.get();
		} finally {
			Thread.setDefaultUncaughtExceptionHandler(before);
		}
		if (failure.get() != null) {
			TuffyThrownError stopped = new TuffyThrownError(Texts.get("inferPartFailed", failure.get()));
			stopped.initCause(failure.get());
			throw stopped;
		}
		return result;
	}

	private String infer(CommandOptions opt){
		String result = "";
		
		UIMan.println(">>> Running partition-aware inference.");
		setUp(opt);

		ground();
		
		InferPartitioned ip = new InferPartitioned(grounding, dmover);
		
		if(options.maxFlips == 0){
			options.maxFlips = 10 * grounding.getNumAtoms();
		}
		if(options.maxTries == 0){
			options.maxTries = 1;
		}
		
		PartitionScheme pmap = ip.getPartitionScheme();
		int ncomp = pmap.numComponents();
		int nbuck = ip.getNumBuckets();
		String sdata = UIMan.comma(ncomp) + (ncomp > 1 ? " components" : "component");
		sdata += " (grouped into ";
		sdata += UIMan.comma(nbuck) + (nbuck > 1 ? " buckets" : " bucket)");
		
		
		Settings settings = new Settings(); 
		Double fpa = ((double)options.maxFlips)/grounding.getNumAtoms();
		
		if(!opt.marginal){
			UIMan.println(">>> Running MAP inference on " + sdata);
			String mapfout = options.fout;
			
			settings.put("task", "MAP");
			settings.put("ntries", Integer.valueOf(options.maxTries));
			settings.put("flipsPerAtom", fpa);
			double lowCost = withTuffysThreads(() -> ip.infer(settings));
			
			UIMan.println("### Best answer has cost " + UIMan.decimalRound(2,lowCost));
			UIMan.println(">>> Writing answer to file: " + mapfout);
			result += dmover.newDumpTruthToFile(mln.relAtoms, mapfout);
		}
		
		if(opt.marginal){
			UIMan.println(">>> Running marginal inference on " + sdata);
			String mfout = options.fout;
			
			settings.put("task", "MARGINAL");
			settings.put("nsamples", Integer.valueOf(options.mcsatSamples));
			settings.put("flipsPerAtom", fpa);
			withTuffysThreads(() -> ip.infer(settings));
			
			UIMan.println(">>> Writing answer to file: " + mfout);
			result += dmover.newDumpProbsToFile(mln.relAtoms, mfout);
		}

		cleanUp();
		return result;
	}
}
