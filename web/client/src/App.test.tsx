import { render, screen } from '@testing-library/react';

import { App } from './App';
import { messagesFor } from './i18n';

function answering(response: Response): typeof fetch {
  return (() => Promise.resolve(response)) as unknown as typeof fetch;
}

describe('App', () => {
  it('says how many actions the service offers', async () => {
    const info = { service: 'unbbayes-web-server', actions: ['query', 'add_node', 'set_evidence'], staticBuffersOff: true };
    render(<App messages={messagesFor('en')} fetcher={answering(Response.json(info))} />);

    expect(screen.getByRole('status').textContent).toBe('Connecting to the service…');
    expect(await screen.findByText('Connected to the service: 3 actions available.')).toBeTruthy();
  });

  it('says when the service cannot be reached', async () => {
    render(<App messages={messagesFor('en')} fetcher={answering(new Response('down', { status: 503 }))} />);

    expect(await screen.findByText(/The service cannot be reached/)).toBeTruthy();
  });

  it('speaks Portuguese', async () => {
    const failing = (() => Promise.reject(new Error('offline'))) as unknown as typeof fetch;
    render(<App messages={messagesFor('pt')} fetcher={failing} />);

    expect(screen.getByRole('heading').textContent).toBe('UnBBayes');
    expect(await screen.findByText(/Não foi possível acessar o serviço/)).toBeTruthy();
  });
});
