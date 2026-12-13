import { localeFor, messagesFor } from './i18n';

describe('i18n', () => {
  it('names a new network with a name the service accepts, in every language (#1294, #1296)', () => {
    // the rule of rename_network, which create_network and new_network share: 1 to 100 characters, trimmed,
    // no control characters
    for (const locale of ['en', 'pt'] as const) {
      const name = messagesFor(locale).newNetworkName;
      expect(name).toBe(name.trim());
      expect(name.length).toBeGreaterThanOrEqual(1);
      expect(name.length).toBeLessThanOrEqual(100);
      // eslint-disable-next-line no-control-regex
      expect(name).not.toMatch(/[\u0000-\u001f\u007f-\u009f]/);
    }
    expect(messagesFor('pt').newNetworkName).toBe('Sem título');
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
