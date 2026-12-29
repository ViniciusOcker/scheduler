import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { sessaoStorage } from '../api/httpClient';
import { AuthProvider } from '../contextos/AuthContext';
import { usuarioService } from '../../usuario/servicos/usuarioService';
import { RotaPrivada, RotaPublica } from './RotasControle';

vi.mock('../../usuario/servicos/usuarioService', () => ({
  usuarioService: {
    buscarMeuPerfil: vi.fn(),
    login: vi.fn(),
    registrar: vi.fn(),
  },
}));

describe('RotasControle', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it('deve redirecionar usuario anonimo de rota privada para /login', async () => {
    render(
      <AuthProvider>
        <MemoryRouter initialEntries={['/perfil']}>
          <Routes>
            <Route element={<RotaPublica />}>
              <Route path="/login" element={<h1>Tela Login</h1>} />
            </Route>
            <Route element={<RotaPrivada />}>
              <Route path="/perfil" element={<h1>Tela Perfil</h1>} />
            </Route>
          </Routes>
        </MemoryRouter>
      </AuthProvider>
    );

    expect(await screen.findByText('Tela Login')).toBeTruthy();
  });

  it('deve redirecionar usuario autenticado de rota publica para /perfil', async () => {
    sessaoStorage.salvar('token.ativo', 3600);
    vi.mocked(usuarioService.buscarMeuPerfil).mockResolvedValueOnce({
      id: 'uuid-1',
      nome: 'Sofia',
      sobrenome: 'Fagundes',
      email: 'sofia@exemplo.com',
      status: 'ATIVO',
      papeisGlobais: ['USUARIO'],
      criadoEm: '2026-12-04T12:00:00Z',
      alteradoEm: '2026-12-04T12:00:00Z',
    });

    render(
      <AuthProvider>
        <MemoryRouter initialEntries={['/login']}>
          <Routes>
            <Route element={<RotaPublica />}>
              <Route path="/login" element={<h1>Tela Login</h1>} />
            </Route>
            <Route element={<RotaPrivada />}>
              <Route path="/perfil" element={<h1>Tela Perfil</h1>} />
            </Route>
          </Routes>
        </MemoryRouter>
      </AuthProvider>
    );

    expect(await screen.findByText('Tela Perfil')).toBeTruthy();
  });
});