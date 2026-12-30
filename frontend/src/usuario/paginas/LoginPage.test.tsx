import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { AxiosError, AxiosHeaders } from 'axios';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { useAuth } from '../../comum/contextos/AuthContext';
import { LoginPage } from './LoginPage';

vi.mock('../../comum/contextos/AuthContext', () => ({
  useAuth: vi.fn(),
}));

describe('LoginPage', () => {
  it('deve validar campos obrigatorios antes de chamar login', async () => {
    const user = userEvent.setup();
    const loginMock = vi.fn();
    vi.mocked(useAuth).mockReturnValue({
      usuario: null,
      estaAutenticado: false,
      carregando: false,
      login: loginMock,
      logout: vi.fn(),
      atualizarUsuario: vi.fn(),
    });

    render(
      <MemoryRouter initialEntries={['/login']}>
        <LoginPage />
      </MemoryRouter>
    );

    await user.click(screen.getByRole('button', { name: 'Entrar' }));

    expect(await screen.findByText('E-mail e obrigatorio')).toBeTruthy();
    expect(screen.getByText('Senha e obrigatoria')).toBeTruthy();
    expect(loginMock).not.toHaveBeenCalled();
  });

  it('deve exibir erro RFC 7807 quando login falhar na API', async () => {
    const user = userEvent.setup();
    const erroApi = new AxiosError('Unauthorized', 'ERR_BAD_REQUEST', undefined, undefined, {
      status: 401,
      statusText: 'Unauthorized',
      headers: {},
      config: { headers: new AxiosHeaders() },
      data: {
        detail: 'E-mail ou senha invalidos',
      },
    });
    const loginMock = vi.fn().mockRejectedValueOnce(erroApi);

    vi.mocked(useAuth).mockReturnValue({
      usuario: null,
      estaAutenticado: false,
      carregando: false,
      login: loginMock,
      logout: vi.fn(),
      atualizarUsuario: vi.fn(),
    });

    render(
      <MemoryRouter initialEntries={['/login']}>
        <LoginPage />
      </MemoryRouter>
    );

    await user.type(screen.getByLabelText('E-mail'), 'sofia@exemplo.com');
    await user.type(screen.getByLabelText('Senha'), 'SenhaErrada');
    await user.click(screen.getByRole('button', { name: 'Entrar' }));

    const alerta = await screen.findByRole('alert');
    expect(alerta.textContent).toBe('E-mail ou senha invalidos');
  });

  it('deve redirecionar para /perfil apos login bem-sucedido', async () => {
    const user = userEvent.setup();
    const loginMock = vi.fn().mockResolvedValueOnce(undefined);

    vi.mocked(useAuth).mockReturnValue({
      usuario: null,
      estaAutenticado: false,
      carregando: false,
      login: loginMock,
      logout: vi.fn(),
      atualizarUsuario: vi.fn(),
    });

    render(
      <MemoryRouter initialEntries={['/login']}>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/perfil" element={<h1>Pagina de Perfil</h1>} />
        </Routes>
      </MemoryRouter>
    );

    await user.type(screen.getByLabelText('E-mail'), 'sofia@exemplo.com');
    await user.type(screen.getByLabelText('Senha'), 'SenhaForte123');
    await user.click(screen.getByRole('button', { name: 'Entrar' }));

    expect(await screen.findByText('Pagina de Perfil')).toBeTruthy();
  });
});