// What a model's page says of the copy there is, and its buttons: for the strip and for the question "Open a copy?"
// (#1339, docs/design/web-gallery.md §2 and §3).
import { useAccount } from '../account/AccountProvider';
import { START_PAGE } from '../account/account';
import { editorUrl } from '../api';
import type { Messages } from '../i18n';
import type { ModelShown } from './model';

/** "14 January 2027, 10:05", in the reader's time. */
const when = (at: string, language: string) => {
  const date = new Date(at);
  return `${date.toLocaleDateString(language, { dateStyle: 'long' })}, ${date.toLocaleTimeString(language, { hour: '2-digit', minute: '2-digit' })}`;
};

/** `sentence` is null when there is no copy to speak of. */
export function useCopyChoice(messages: Messages, model: ModelShown) {
  const { state, account } = useAccount();
  const words = messages.gallery;
  const guest = state === 'on' && !account?.signedIn;
  const own = model.own;
  const sentence = !own
    ? null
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
  const buttons =
    own && !own.untouched ? (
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
    );
  return { guest, sentence, buttons };
}
