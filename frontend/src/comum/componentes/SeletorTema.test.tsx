import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { CHAVE_TEMA } from '../utils/tema';
import { SeletorTema } from './SeletorTema';

describe('SeletorTema', () => {
  beforeEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
  });

  afterEach(() => {
    document.documentElement.removeAttribute('data-theme');
  });

  it('comeca em "Sistema" quando nao ha preferencia salva', () => {
    render(<SeletorTema />);

    const seletor = screen.getByLabelText('Tema') as HTMLSelectElement;
    expect(seletor.value).toBe('sistema');
    expect(screen.getByRole('option', { name: 'Claro' })).toBeTruthy();
    expect(screen.getByRole('option', { name: 'Escuro' })).toBeTruthy();
    expect(screen.getByRole('option', { name: 'Sistema' })).toBeTruthy();
  });

  it('trocar o tema aplica data-theme no <html> e persiste em localStorage', async () => {
    const user = userEvent.setup();
    render(<SeletorTema />);

    await user.selectOptions(screen.getByLabelText('Tema'), 'escuro');

    expect(document.documentElement.getAttribute('data-theme')).toBe('escuro');
    expect(localStorage.getItem(CHAVE_TEMA)).toBe('escuro');

    await user.selectOptions(screen.getByLabelText('Tema'), 'claro');
    expect(document.documentElement.getAttribute('data-theme')).toBe('claro');
    expect(localStorage.getItem(CHAVE_TEMA)).toBe('claro');
  });

  it('carrega a preferencia salva na montagem', () => {
    localStorage.setItem(CHAVE_TEMA, 'escuro');

    render(<SeletorTema />);

    expect((screen.getByLabelText('Tema') as HTMLSelectElement).value).toBe('escuro');
  });
});