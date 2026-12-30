// What can be done on a model's page, under the top bar (#1339, docs/design/web-gallery.md §2). It can't be closed: it is
// the way to a copy.
import type { Messages } from '../i18n';
import { Icon } from '../shell/Icon';
import { useCopyChoice } from './copyChoice';
import type { ModelShown } from './model';

export function ModelStrip({ messages, model }: { messages: Messages; model: ModelShown }) {
  const words = messages.gallery;
  const { guest, sentence, buttons } = useCopyChoice(messages, model);
  return (
    <aside className="guest-banner model-strip" aria-label={words.modelStripLabel}>
      <Icon name="info" />
      <p>
        {model.retryBeliefs && (
          <>
            <span role="alert">{words.beliefsNotLoaded}</span>{' '}
            <button type="button" className="ub-button" aria-disabled={model.retrying} onClick={model.retrying ? undefined : model.retryBeliefs}>
              {words.tryAgain}
            </button>{' '}
          </>
        )}
        {sentence ?? `${words.modelWhy}${guest ? ` ${words.guestKeeps}` : ''}`} {buttons}
      </p>
    </aside>
  );
}
