package unbbayes.web.network;

/** {@link InMemoryOpLog} keeps the op log rules (issue #746). */
class InMemoryOpLogContractTest extends OpLogContract {

	private final InMemoryOpLog log = new InMemoryOpLog();

	@Override
	protected OpLog log() {
		return log;
	}
}
