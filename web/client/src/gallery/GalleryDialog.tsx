// "From the gallery or a URL" (#1800): the picker, the licence and credit step shown before a model opens, the
// progress and the errors, all in one dialog, so the user always sees which model and which source.

import { useCallback, useEffect, useRef, useState, type KeyboardEvent, type ReactNode } from 'react';

import { WindowNotices } from '../account/WindowNotices';
import { useAccount } from '../account/AccountProvider';
import { fileSize } from '../account/messages';
import { IMPORT_EXTENSIONS, ServiceError, explainServiceError, importNetwork, importWarnings, renameNetwork } from '../api';
import type { Messages } from '../i18n';
import {
  FetchError, GALLERY, checkPicked, checkSha256, credit, fetchBytes, fileNameOf, isHttps, origin, reportUrl,
  type FetchProblem, type GalleryModel,
} from './gallery';
import './gallery.css';

/** The largest file the service takes from anyone who is not a guest. */
const IMPORT_BYTES = 5 * 1024 * 1024;
const FORMATS = IMPORT_EXTENSIONS.join(', ');

/** What is being opened: a gallery model, a file at any address, or any file of the user's own. */
type Target =
  | { model: GalleryModel; url?: undefined; file?: undefined }
  | { url: string; model?: undefined; file?: undefined }
  | { file: string; model?: undefined; url?: undefined };

type Failure =
  | FetchProblem
  | { kind: 'picked-mismatch'; file: File }
  /** The service refused the file; `text` says why. */
  | { kind: 'refused'; text: string };

type Step =
  | { at: 'pick' }
  | { at: 'credit'; model: GalleryModel }
  /** `picked` is the name of the user's own copy; without it the file is downloaded. */
  | { at: 'working'; target: Target; bytes: number; converting: boolean; picked?: string }
  | { at: 'failed'; target: Target; failure: Failure }
  | { at: 'warned'; target: Target; networkId: string; fileName: string; warnings: string[] };

export interface GalleryDialogProps {
  messages: Messages;
  fetcher?: typeof fetch;
  /** Starts at this model's licence and credit step (a gallery link) instead of at the picker. */
  model?: GalleryModel | null;
  /** The gallery link named no model we have. */
  unknown?: boolean;
  onClose: () => void;
  /** The file is now this network. */
  onOpened: (networkId: string, model: GalleryModel | null) => void;
}

export function GalleryDialog({ messages, fetcher = fetch, model = null, unknown = false, onClose, onOpened }: GalleryDialogProps) {
  const words = messages.gallery;
  const { account, metLimit, refused } = useAccount();
  const [step, setStep] = useState<Step>(model ? { at: 'credit', model } : { at: 'pick' });
  const frame = useRef<HTMLDivElement>(null);
  const running = useRef<AbortController | null>(null);
  const guest = account?.guest;
  const maxBytes = guest?.limits.importBytes ?? IMPORT_BYTES;
  // the most anybody may open; a guest who meets only their own limit is offered to sign in (#1348)
  const mostBytes = guest?.signedInLimits.importBytes ?? maxBytes;

  useEffect(() => {
    const opener = document.activeElement as HTMLElement | null;
    return () => {
      running.current?.abort();
      opener?.focus?.();
    };
  }, []);
  // each step starts on its main control, so Enter goes on; the live region says what changed
  useEffect(() => {
    (frame.current?.querySelector<HTMLElement>('[data-first]') ?? frame.current)?.focus();
  }, [step.at]);

  /** Runs `read` (which gets the file's bytes and name), then imports what it gave. */
  const run = useCallback(
    async (target: Target, read: (stop: AbortSignal) => Promise<{ bytes: Uint8Array<ArrayBuffer>; name: string }>, picked?: string) => {
      running.current?.abort();
      const { signal } = (running.current = new AbortController());
      const fail = (failure: Failure) => !signal.aborted && setStep({ at: 'failed', target, failure });
      setStep({ at: 'working', target, bytes: 0, converting: false, picked });
      let name = '';
      try {
        const file = await read(signal);
        const { bytes } = file;
        name = file.name;
        signal.throwIfAborted();
        setStep({ at: 'working', target, bytes: bytes.length, converting: true, picked });
        // from here on the service makes the network, so a late Cancel only leaves it unopened
        const network = await importNetwork(new File([bytes], name), fetcher);
        if (target.model) {
          // the file's own name can be "win95pts.source"; without the title the network still opens
          await renameNetwork(network.id, target.model.title, fetcher).catch(() => undefined);
        }
        if (signal.aborted) {
          return;
        }
        const warnings = importWarnings(network, messages);
        if (warnings.length > 0) {
          setStep({ at: 'warned', target, networkId: network.id, fileName: name, warnings });
        } else {
          onOpened(network.id, target.model ?? null);
        }
      } catch (error) {
        if (signal.aborted) {
          return;
        }
        const { problem } = error instanceof FetchError ? error : { problem: null };
        if (problem?.kind === 'too-large' && !problem.everyone && guest && metLimit('import')) {
          onClose();
        } else if (problem) {
          fail(problem);
        } else if (refused(error)) {
          onClose(); // a guest's limit or a wait has its own dialog or toast (#1348)
        } else if (error instanceof ServiceError) {
          const unread = error.status === 400 || error.status === 422;
          fail({ kind: 'refused', text: unread ? words.unreadable(sentence(reason(error.message, name)), FORMATS) : explainServiceError(error, messages) });
        } else {
          fail({ kind: 'refused', text: messages.unreachable });
        }
      }
    },
    [fetcher, guest, messages, metLimit, onClose, onOpened, refused, words],
  );

  const open = useCallback(
    (target: Exclude<Target, { file: string }>) =>
      void run(target, async (signal) => {
        const from = target.model ? origin(target.model) : { url: target.url, sha256: null, fileName: fileNameOf(target.url)! };
        const bytes = await fetchBytes(from.url, {
          fetcher,
          signal,
          maxBytes,
          onProgress: (size) => setStep({ at: 'working', target, bytes: size, converting: false }),
        });
        if (from.sha256) {
          await checkSha256(bytes, from.sha256);
          signal.throwIfAborted();
        }
        return { bytes, name: from.fileName };
      }),
    [fetcher, maxBytes, run],
  );

  /** A file the user downloaded because its source refuses us: for a model it must be the pinned file. */
  const openPicked = useCallback(
    (target: Target, file: File) => {
      if (!IMPORT_EXTENSIONS.some((ext) => file.name.toLowerCase().endsWith(ext)) && !target.model) {
        setStep({ at: 'failed', target, failure: { kind: 'refused', text: messages.unsupportedFile(file.name) } });
        return;
      }
      void run(target, async () => {
        if (file.size > maxBytes) {
          throw new FetchError(file.size > mostBytes ? { kind: 'too-large', everyone: true } : { kind: 'too-large' });
        }
        const bytes = new Uint8Array(await file.arrayBuffer());
        // the browser may have renamed it ("water.net (1).gz"), so a checked file goes by the model's name
        return { bytes, name: target.model ? await checkPicked(bytes, target.model) : file.name };
      }, file.name).then(() =>
        setStep((now) => (now.at === 'failed' && now.failure.kind === 'mismatch' ? { ...now, failure: { kind: 'picked-mismatch', file } } : now)),
      );
    },
    [maxBytes, messages, mostBytes, run],
  );

  const onKeyDown = (event: KeyboardEvent) => {
    event.stopPropagation(); // the editor's own shortcuts listen on the window
    if (event.key === 'Escape') {
      onClose();
    } else if (event.key === 'Tab') {
      const stops = [...(frame.current?.querySelectorAll<HTMLElement>('a[href], button:not(:disabled), input:not([hidden])') ?? [])];
      const [first, last] = [stops[0], stops[stops.length - 1]];
      const at = document.activeElement;
      if (event.shiftKey ? at === first || at === frame.current : at === last) {
        event.preventDefault();
        (event.shiftKey ? last : first)?.focus();
      }
    }
  };

  const target: Target | null = step.at === 'pick' ? null : step.at === 'credit' ? { model: step.model } : step.target;
  const title = target?.model ? words.modelTitle(target.model.title) : target ? words.modelTitle(target.file ?? fileNameOf(target.url!) ?? '') : words.open.replace('…', '');
  return (
    <div className="ub-dialog-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div ref={frame} className="ub-dialog gallery-dialog" role="dialog" aria-modal="true" aria-labelledby="gallery-title" tabIndex={-1} onKeyDown={onKeyDown}>
        <div className="gallery-head">
          <h2 id="gallery-title">{title}</h2>
          <button type="button" className="ub-icon-button" aria-label={words.close} onClick={onClose}>
            <span aria-hidden="true">✕</span>
          </button>
        </div>
        {step.at === 'pick' && (
          <Picker messages={messages} unknown={unknown} onModel={(m) => setStep({ at: 'credit', model: m })} onUrl={(url) => open({ url })} onClose={onClose} />
        )}
        {target?.model && <Credit messages={messages} model={target.model} />}
        {step.at === 'credit' && (
          <div className="ub-dialog-buttons gallery-end">
            <button type="button" className="ub-button" onClick={onClose}>
              {words.cancel}
            </button>
            <button type="button" className="ub-button primary" data-first onClick={() => open({ model: step.model })}>
              {words.openModel}
            </button>
          </div>
        )}
        {/* here before its text, so a screen reader reads each line once, as it comes; the size is left out of it */}
        <div role="status">{step.at === 'working' && <Progress messages={messages} step={step} />}</div>
        {step.at === 'working' && (
          <div className="ub-dialog-buttons gallery-end">
            <button type="button" className="ub-button" data-first onClick={onClose}>
              {words.cancel}
            </button>
          </div>
        )}
        {step.at === 'failed' && (
          <Failed
            messages={messages}
            target={step.target}
            failure={step.failure}
            maxBytes={mostBytes}
            onRetry={() => step.target.file === undefined && open(step.target)}
            onFile={(file) => openPicked(step.target, file)}
            onAnyway={(file) => openPicked({ file: file.name }, file)}
            onClose={onClose}
          />
        )}
        {step.at === 'warned' && (
          <div role="alert">
            <p>{messages.importWarnings(step.fileName)}</p>
            <ul className="gallery-warnings">
              {step.warnings.map((w, i) => (
                <li key={i}>{w}</li>
              ))}
            </ul>
            <div className="ub-dialog-buttons gallery-end">
              <button type="button" className="ub-button primary" data-first onClick={() => onOpened(step.networkId, step.target.model ?? null)}>
                {messages.openNetwork}
              </button>
            </div>
          </div>
        )}
        <WindowNotices />
      </div>
    </div>
  );
}

/** What is wrong with the file: the service's message without "could not read a.net: ", which the dialog says itself. */
function reason(message: string, fileName: string): string {
  const lead = `could not read ${fileName}: `;
  return message.startsWith(lead) ? message.slice(lead.length) : message;
}

/** The service's message as a sentence, so more text can follow it. */
const sentence = (text: string) => (/[.!?]$/.test(text) ? text : `${text}.`);

function Outside({ href, words, label, children, className }: { href: string; words: Messages['gallery']; label?: string; children: ReactNode; className?: string }) {
  return (
    <a href={href} target="_blank" rel="noreferrer" className={className} aria-label={label && `${label} (${words.opensInNewTab})`}>
      {children} <span aria-hidden="true">↗</span>
      {!label && <span className="ub-visually-hidden"> ({words.opensInNewTab})</span>}
    </a>
  );
}

function Picker({ messages, unknown, onModel, onUrl, onClose }: {
  messages: Messages;
  unknown: boolean;
  onModel: (model: GalleryModel) => void;
  onUrl: (url: string) => void;
  onClose: () => void;
}) {
  const words = messages.gallery;
  const [search, setSearch] = useState('');
  const [url, setUrl] = useState('');
  const [problem, setProblem] = useState<string | null>(null);
  const wanted = search.trim().toLowerCase();
  const found = GALLERY.filter((m) => `${m.title} ${m.id} ${m.authors}`.toLowerCase().includes(wanted));
  return (
    <>
      {unknown && <p role="alert">{words.unknownModel}</p>}
      <input type="text" className="gallery-search" data-first placeholder={words.search} aria-label={words.search} value={search} onChange={(e) => setSearch(e.target.value)} />
      <ul className="gallery-models" aria-label={words.models}>
        {found.map((m) => (
          <li key={m.id}>
            <button type="button" className="gallery-model" onClick={() => onModel(m)}>
              <span>{m.title}</span>
              <span className="gallery-nodes">{words.nodes(m.nodes)}</span>
              <span className="gallery-chip">{words.chip[m.licence]}</span>
            </button>
            <Outside href={m.sourcePage} words={words} label={words.sourceOf(m.title)}>
              {words.source}
            </Outside>
          </li>
        ))}
      </ul>
      {found.length === 0 && <p className="ub-hint">{words.noMatch}</p>}
      <p className="gallery-or">{words.or}</p>
      <form
        noValidate
        onSubmit={(event) => {
          event.preventDefault();
          const address = url.trim();
          const wrong = !isHttps(address) ? words.notHttps : fileNameOf(address) === null ? words.notAFormat(FORMATS) : null;
          setProblem(wrong);
          if (!wrong) {
            onUrl(address);
          }
        }}
      >
        <label className="gallery-url">
          {words.url}
          <input type="text" inputMode="url" spellCheck={false} placeholder="https://…" value={url} aria-describedby="gallery-url-hint" aria-invalid={problem !== null} onChange={(e) => setUrl(e.target.value)} />
        </label>
        <p id="gallery-url-hint" className="ub-hint">
          {words.urlWarning}
        </p>
        {problem && <p role="alert">{problem}</p>}
        <div className="ub-dialog-buttons gallery-end">
          <button type="button" className="ub-button" onClick={onClose}>
            {words.cancel}
          </button>
          <button type="submit" className="ub-button primary" disabled={url.trim() === ''}>
            {words.urlOpen}
          </button>
        </div>
      </form>
    </>
  );
}

/** The licence and credit, shown before the model is fetched and for as long as the dialog is about it. */
function Credit({ messages, model }: { messages: Messages; model: GalleryModel }) {
  const words = messages.gallery;
  const { ours } = origin(model);
  const language = words.and === 'e' ? 'pt' : 'en';
  return (
    <>
      <dl className="gallery-credit">
        <dt>{words.modelBy}</dt>
        <dd>
          {credit(model, words.and)}
          {model.doi && (
            <>
              <br />
              <Outside href={`https://doi.org/${model.doi}`} words={words}>
                doi:{model.doi}
              </Outside>
            </>
          )}
        </dd>
        <dt>{words.source}</dt>
        <dd>
          <Outside href={model.sourcePage} words={words}>
            {model.licence === 'own' ? words.ownExample : words.bnlearn}
          </Outside>
        </dd>
        <dt>{words.licence}</dt>
        <dd>{words.licenceText[model.licence]}</dd>
      </dl>
      <p className="ub-hint">
        {ours ? (model.licence === 'own' ? words.comesWithUs : words.opensOurCopy) : words.fromSource} {words.cite}
      </p>
      {/* after the line that says whose copy opens: it begins with "This copy" */}
      {model.differs && <p>{model.differs[language]}</p>}
    </>
  );
}

function Progress({ messages, step }: { messages: Messages; step: Extract<Step, { at: 'working' }> }) {
  const words = messages.gallery;
  const { target, converting, bytes, picked } = step;
  const ours = target.model && origin(target.model).ours;
  if (ours) {
    return <p>{words.opening}</p>;
  }
  const from = target.model ? target.model.url : target.url;
  return (
    <>
      <p>
        {picked === undefined && from ? words.downloading(new URL(from).host) : words.reading(picked ?? '')}
        {bytes > 0 && <span aria-hidden="true"> {fileSize(Math.max(bytes, 1024))}</span>}
      </p>
      {converting && target.model && <p>{words.checked}</p>}
      {converting && <p>{words.converting}</p>}
    </>
  );
}

function Failed({ messages, target, failure, maxBytes, onRetry, onFile, onAnyway, onClose }: {
  messages: Messages;
  target: Target;
  failure: Failure;
  maxBytes: number;
  onRetry: () => void;
  onFile: (file: File) => void;
  /** Opens a file that is not the model's as any file of the user's own. */
  onAnyway: (file: File) => void;
  onClose: () => void;
}) {
  const words = messages.gallery;
  const picker = useRef<HTMLInputElement>(null);
  const { model } = target;
  const ours = !!model && origin(model).ours;
  // our own copy is a file of this page: whatever stops it from loading, the user can only try again
  const retry = ['down', 'offline', 'broken'].includes(failure.kind) || (ours && failure.kind === 'blocked');
  const text = (): string => {
    if (ours && failure.kind === 'mismatch') {
      return words.oursDamaged;
    }
    if (ours && retry) {
      return words.oursNotLoaded;
    }
    switch (failure.kind) {
      case 'mismatch':
        return words.mismatch;
      case 'picked-mismatch':
        return words.pickedMismatch(model?.title ?? '');
      case 'down':
        return words.down(String(failure.status));
      case 'offline':
        return words.offline;
      case 'broken':
        return words.broken;
      case 'blocked':
        return model ? words.blocked : words.blockedUrl;
      case 'too-large':
        return words.tooLarge(fileSize(maxBytes));
      case 'cannot-check':
        return words.cannotCheck;
      case 'refused':
        return failure.text;
    }
  };
  const other = failure.kind === 'picked-mismatch';
  const byHand = other || (failure.kind === 'blocked' && !ours);
  // a mismatch is the only case about safety, so only it has the warning colour
  return (
    <>
      <p role="alert" className={failure.kind === 'mismatch' || other ? 'gallery-mismatch' : undefined}>
        {text()}
      </p>
      <div className="ub-dialog-buttons gallery-end">
        {failure.kind === 'mismatch' && model && (
          <>
            {!ours && (
              <Outside className="ub-button" href={model.sourcePage} words={words}>
                {words.viewSource}
              </Outside>
            )}
            <Outside className="ub-button" href={reportUrl(model)} words={words}>
              {words.report}
            </Outside>
          </>
        )}
        {(failure.kind === 'down' || failure.kind === 'blocked') && model && !ours && (
          <Outside className="ub-button" href={model.sourcePage} words={words}>
            {words.sourcePage}
          </Outside>
        )}
        {failure.kind === 'blocked' && target.url && (
          <Outside className="ub-button" href={target.url} words={words}>
            {words.download}
          </Outside>
        )}
        <button type="button" className="ub-button" onClick={onClose}>
          {other ? words.cancel : words.close}
        </button>
        {retry && (
          <button type="button" className="ub-button primary" data-first onClick={onRetry}>
            {words.tryAgain}
          </button>
        )}
        {other && (
          <button type="button" className="ub-button" onClick={() => onAnyway(failure.file)}>
            {words.openAnyway}
          </button>
        )}
        {byHand && (
          <>
            <input
              ref={picker}
              type="file"
              hidden
              // some systems know only the last part of ".net.gz"
              accept={[...IMPORT_EXTENSIONS, '.gz'].join(',')}
              aria-label={words.openFile}
              onChange={(event) => {
                const file = event.target.files?.[0];
                event.target.value = ''; // so that choosing the same file again fires a change
                if (file) {
                  onFile(file);
                }
              }}
            />
            <button type="button" className="ub-button primary" data-first onClick={() => picker.current?.click()}>
              {other ? words.anotherFile : words.openFile}
            </button>
          </>
        )}
      </div>
    </>
  );
}
