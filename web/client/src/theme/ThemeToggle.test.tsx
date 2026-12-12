import { fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';

import { messagesFor } from '../i18n';
import { ThemeToggle } from './ThemeToggle';

afterEach(() => {
  localStorage.clear();
  delete document.documentElement.dataset.theme;
});

describe('ThemeToggle', () => {
  it('switches the page between light and dark and keeps the choice', () => {
    document.documentElement.dataset.theme = 'light';
    render(<ThemeToggle messages={messagesFor('en')} />);
    fireEvent.click(screen.getByRole('button', { name: 'Dark theme' }));
    expect(document.documentElement.dataset.theme).toBe('dark');
    expect(localStorage.getItem('unbbayes.theme')).toBe('dark');
    fireEvent.click(screen.getByRole('button', { name: 'Light theme' }));
    expect(document.documentElement.dataset.theme).toBe('light');
  });

  it('names the switch in Portuguese', () => {
    document.documentElement.dataset.theme = 'dark';
    render(<ThemeToggle messages={messagesFor('pt')} />);
    expect(screen.getByRole('button', { name: 'Tema claro' })).toBeTruthy();
  });
});
