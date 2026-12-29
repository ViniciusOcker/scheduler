import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { sessaoStorage } from '../api/httpClient';
import { usuarioService } from '../../usuario/servicos/usuarioService';
import type { PerfilUsuario } from '../../usuario/tipos/usuario.types';
import { AuthProvider, useAuth } from './AuthContext';

vi.mock('../../usuario/servicos/usuarioService', () => ({
  usuarioService: {
    login: vi.fn(),
    buscarMeuPerfil: vi.fn(),
    registrar: vi.fn(),
  },
}));

const perfilMock: PerfilUsuario = {
  id: 'uuid-1',
  nome: 'Sofia',
  sobrenome: 'Fagundes',
  email: 'sofia@exemplo.com',
  status: 'ATIVO',
  papeisGlobais: ['USUARIO'],
  criadoEm: '2026-12-04T12:00:00Z',
  alteradoEm: '2026-12-04T12:00:00Z',
};

function ConsumidorTeste() {
  const { usuario, estaAutenticado, carregando, login, logout } = useAuth();

  if (carregando) return <span>Carregando</span>;

  return (
    <div>
      <span>Status: {estaAutenticado ? 'Autenticado' : 'Anonimo'}</span>
      {usuario && <span>Usuario: {usuario.email}</span>}
      <button onClick={() => login({ email: 'sofia@exemplo.com', senha: 'SenhaForte123' })}>
        Entrar
      </button>
      <button onClick={logout}>Sair</button>
    </div>
  );
}

describe('AuthContext', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it('deve iniciar como anonimo quando nao houver token salvo', async () => {
    render(
      <AuthProvider>
        <ConsumidorTeste />
      </AuthProvider>
    );

    expect(await screen.findByText('Status: Anonimo')).toBeTruthy();
    expect(usuarioService.buscarMeuPerfil).not.toHaveBeenCalled();
  });

  it('deve restaurar sessao automaticamente quando houver token valido no storage', async () => {
    sessaoStorage.salvar('token.existente', 3600);
    vi.mocked(usuarioService.buscarMeuPerfil).mockResolvedValueOnce(perfilMock);

    render(
      <AuthProvider>
        <ConsumidorTeste />
      </AuthProvider>
    );

    expect(await screen.findByText('Status: Autenticado')).toBeTruthy();
    expect(screen.getByText('Usuario: sofia@exemplo.com')).toBeTruthy();
  });

  it('deve limpar token invalido quando buscarMeuPerfil falhar na inicializacao', async () => {
    sessaoStorage.salvar('token.invalido', 3600);
    vi.mocked(usuarioService.buscarMeuPerfil).mockRejectedValueOnce(new Error('403'));

    render(
      <AuthProvider>
        <ConsumidorTeste />
      </AuthProvider>
    );

    expect(await screen.findByText('Status: Anonimo')).toBeTruthy();
    expect(sessaoStorage.obterToken()).toBeNull();
  });

  it('deve autenticar no login, salvar token e limpar estado no logout', async () => {
    const user = userEvent.setup();
    vi.mocked(usuarioService.login).mockResolvedValueOnce({
      token: 'novo.jwt',
      tipo: 'Bearer',
      expiraEmSegundos: 14400,
    });
    vi.mocked(usuarioService.buscarMeuPerfil).mockResolvedValueOnce(perfilMock);

    render(
      <AuthProvider>
        <ConsumidorTeste />
      </AuthProvider>
    );

    await screen.findByText('Status: Anonimo');
    await user.click(screen.getByText('Entrar'));

    await waitFor(() => {
      expect(screen.getByText('Status: Autenticado')).toBeTruthy();
    });
    expect(sessaoStorage.obterToken()).toBe('novo.jwt');

    await user.click(screen.getByText('Sair'));
    expect(screen.getByText('Status: Anonimo')).toBeTruthy();
    expect(sessaoStorage.obterToken()).toBeNull();
  });
});