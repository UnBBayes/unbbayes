// User-visible strings in English and Portuguese (AGENTS.md rule 7). Every UI text goes here.

export type Locale = 'en' | 'pt';

/** Every text the UI shows; each locale must have all of them. */
export interface Messages {
  title: string;
  subtitle: string;
  checking: string;
  connected: (actions: number) => string;
  unreachable: string;
}

const messages: Record<Locale, Messages> = {
  en: {
    title: 'UnBBayes',
    subtitle: 'Bayesian networks in the browser',
    checking: 'Connecting to the service…',
    connected: (actions: number) => `Connected to the service: ${actions} actions available.`,
    unreachable: 'The service cannot be reached. Start it with mvn spring-boot:run in web/server.',
  },
  pt: {
    title: 'UnBBayes',
    subtitle: 'Redes bayesianas no navegador',
    checking: 'Conectando ao serviço…',
    connected: (actions: number) => `Conectado ao serviço: ${actions} ações disponíveis.`,
    unreachable: 'Não foi possível acessar o serviço. Inicie-o com mvn spring-boot:run em web/server.',
  },
};

/** The locale for a browser language such as "pt-BR"; English unless it is Portuguese. */
export function localeFor(language: string | undefined): Locale {
  return language?.toLowerCase().startsWith('pt') ? 'pt' : 'en';
}

export function messagesFor(locale: Locale): Messages {
  return messages[locale];
}
