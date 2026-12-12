import { localeFor, messagesFor } from './i18n';

describe('i18n', () => {
  it('names a new network with a name the service accepts, in every language (#1294)', () => {
    // the core's rule for create_network: a letter, then letters, digits or _, at most 64
    for (const locale of ['en', 'pt'] as const) {
      expect(messagesFor(locale).newNetworkName).toMatch(/^[A-Za-z][A-Za-z0-9_]{0,63}$/);
    }
  });

  it('picks Portuguese for pt languages and English otherwise', () => {
    expect(localeFor('pt-BR')).toBe('pt');
    expect(localeFor('PT')).toBe('pt');
    expect(localeFor('en-US')).toBe('en');
    expect(localeFor('es')).toBe('en');
    expect(localeFor(undefined)).toBe('en');
  });

  it('has every English text in Portuguese too', () => {
    const en = messagesFor('en');
    const pt = messagesFor('pt');
    expect(Object.keys(pt).sort()).toEqual(Object.keys(en).sort());
    for (const key of Object.keys(en) as (keyof typeof en)[]) {
      expect(typeof pt[key]).toBe(typeof en[key]);
    }
  });
});
