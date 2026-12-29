import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { AxiosError, AxiosHeaders } from 'axios';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { usuarioService } from '../servicos/usuarioService';
import { RegistroPage } from './RegistroPage';

vi.mock('../servicos/usuarioService', () => ({
  usuarioService: {
    registrar: vi.fn(),
  },
}));

describe('RegistroPage', () => {
  it('deve cadastrar usuario e redirecionar para /login com mensagem de sucesso', async () => {
    const user = userEvent.setup();
    vi.mocked(usuarioService.registrar).mockResolvedValueOnce({
      id: 'uuid-1',
      nome: 'Vinicius',
      sobrenome: 'Ocker',
      email: 'vinicius@exemplo.com',
      status: 'ATIVO',
      papeisGlobais: ['USUARIO'],
      criadoEm: '2026-12-04T12:00:00Z',
      alteradoEm: '2026-12-04T12:00:00Z',
    });

    render(
      <MemoryRouter initialEntries={['/registrar']}>
        <Routes>
          <Route path="/registrar" element={<RegistroPage />} />
          <Route path="/login" element={<h1>Tela Login</h1>} />
        </Routes>
      </MemoryRouter>
    );

    await user.type(screen.getByLabelText('Nome'), 'Vinicius');
    await user.type(screen.getByLabelText('Sobrenome'), 'Ocker');
    await user.type(screen.getByLabelText('E-mail'), 'vinicius@exemplo.com');
    await user.type(screen.getByLabelText('Senha'), 'SenhaForte123');
    await user.click(screen.getByRole('button', { name: 'Criar conta' }));

    expect(await screen.findByText('Tela Login')).toBeTruthy();
  });

  it('deve exibir erro de conflito (409) e erros de campos retornados pela API', async () => {
    const user = userEvent.setup();
    const erroConflito = new AxiosError('Conflict', 'ERR_BAD_REQUEST', undefined, undefined, {
      status: 409,
      statusText: 'Conflict',
      headers: {},
      config: { headers: new AxiosHeaders() },
      data: {
        detail: 'Ja existe um usuario cadastrado com o e-mail: vinicius@exemplo.com',
        erros: {
          email: 'E-mail ja utilizado',
        },
      },
    });
    vi.mocked(usuarioService.registrar).mockRejectedValueOnce(erroConflito);

    render(
      <MemoryRouter initialEntries={['/registrar']}>
        <RegistroPage />
      </MemoryRouter>
    );

    await user.type(screen.getByLabelText('Nome'), 'Vinicius');
    await user.type(screen.getByLabelText('Sobrenome'), 'Ocker');
    await user.type(screen.getByLabelText('E-mail'), 'vinicius@exemplo.com');
    await user.type(screen.getByLabelText('Senha'), 'SenhaForte123');
    await user.click(screen.getByRole('button', { name: 'Criar conta' }));

    const alerta = await screen.findByRole('alert');
    expect(alerta.textContent).toContain('vinicius@exemplo.com');
    expect(screen.getByText('E-mail ja utilizado')).toBeTruthy();
  });
});