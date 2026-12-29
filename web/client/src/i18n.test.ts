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

  it('names one or two nodes whose evidence matters, and not more (#3528)', () => {
    const en = messagesFor('en');
    const pt = messagesFor('pt');
    const two = { decide: 'E', enter: ['X', 'Y'], remove: ['F', 'G'] };
    const three = { decide: 'E', enter: ['X', 'Y', 'Z'], remove: ['F', 'G', 'H'] };
    expect(en.missingUtilities('D', two)).toBe('No expected utilities for D yet. Decide E, add evidence on X and Y, or remove the evidence on F and G.');
    expect(pt.missingUtilities('D', two)).toBe('Ainda não há utilidades esperadas para D. Decida E, adicione uma evidência em X e Y ou remova a evidência de F e G.');
    expect(en.missingUtilities('D', three)).toBe('No expected utilities for D yet. Decide E, add evidence on everything that is known at E, or remove the evidence that depends on E.');
    expect(pt.missingUtilities('D', three)).toBe('Ainda não há utilidades esperadas para D. Decida E, adicione evidências em tudo o que se sabe em E ou remova as evidências que dependem de E.');
    expect(pt.missingUtilities('D', { decide: 'E', enter: [], remove: [] })).toBe('Ainda não há utilidades esperadas para D. Esta rede é grande demais para calculá-las enquanto E estiver em aberto, por isso decida E primeiro.');
    expect(en.noBestOption('D', three.remove)).toContain('No best option for D: some of the evidence depends on this decision.');
    expect(pt.noBestOption('D', three.remove)).toContain('Sem melhor opção para D: parte das evidências depende desta decisão.');
    expect(pt.noBestOption('D', two.remove)).toBe('Sem melhor opção para D: a evidência de F e G depende desta decisão. Os números respondem a um "e se". Eles não dizem qual opção escolher.');
  });
});
