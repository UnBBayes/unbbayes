// What can be done on a model's page, under the top bar (#1339, docs/design/web-gallery.md §2). It can't be closed: it is
// the way to a copy.
import { useAccount } from '../account/AccountProvider';
import { START_PAGE } from '../account/account';
import { editorUrl } from '../api';
import type { Messages } from '../i18n';
import { Icon } from '../shell/Icon';
import type { ModelShown } from './model';

/** "14 January 2027, 10:05", in the reader's time. */
const when = (at: string, language: string) => {
  const date = new Date(at);
  return `${date.toLocaleDateString(language, { dateStyle: 'long' })}, ${date.toLocaleTimeString(language, { hour: '2-digit', minute: '2-digit' })}`;
};

export function ModelStrip({ messages, model }: { messages: Messages; model: ModelShown }) {
  const { state, account } = useAccount();
  const words = messages.gallery;
  const guest = state === 'on' && !account?.signedIn;
  const own = model.own;
  const sentence = !own
    ? `${words.modelWhy}${guest ? ` ${words.guestKeeps}` : ''}`
    : own.untouched
      ? guest
        ? words.browserUntouched
        : words.youUntouched
      : (guest ? words.browserChanged : words.youChanged)(when(own.lastChange, words.and === 'e' ? 'pt-BR' : 'en-GB'));
  const button = (label: string, act: () => void, main = false) => (
    <button type="button" className={main ? 'ub-button primary' : 'ub-button'} aria-disabled={model.copying || own === undefined} onClick={act}>
      {model.copying ? words.openingCopy : label}
    </button>
  );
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
        {sentence}{' '}
        {own && !own.untouched ? (
          <>
            {/* a changed copy is opened as it is; on a school computer it can be another student's */}
            <a className={guest ? 'ub-button' : 'ub-button primary'} href={`${START_PAGE}${editorUrl(own.id)}`}>
              {guest ? words.openThatCopy : words.openYourCopy}
            </a>{' '}
            {button(guest ? words.makeNewCopy : words.makeAnotherCopy, model.newCopy)}
          </>
        ) : (
          // for an untouched copy too the server is asked, so that a guest's days start again
          button(own ? (guest ? words.openThatCopy : words.openYourCopy) : words.openModelCopy, model.openCopy, !own || !guest)
        )}
      </p>
    </aside>
  );
}
