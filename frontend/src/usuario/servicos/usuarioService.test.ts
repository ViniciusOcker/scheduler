import { describe, expect, it, vi } from 'vitest';
import { httpClient } from '../../comum/api/httpClient';
import { usuarioService } from './usuarioService';

vi.mock('../../comum/api/httpClient', () => ({
  httpClient: {
    post: vi.fn(),
    get: vi.fn(),
  },
}));

describe('usuarioService', () => {
  it('deve enviar POST para /auth/registrar e retornar o perfil criado', async () => {
    const payload = {
      nome: 'Sofia',
      sobrenome: 'Fagundes',
      email: 'sofia@exemplo.com',
      senha: 'SenhaForte123',
    };
    const perfilMock = { id: 'uuid-1', ...payload, status: 'ATIVO', papeisGlobais: ['USUARIO'] };
    vi.mocked(httpClient.post).mockResolvedValueOnce({ data: perfilMock });

    const resultado = await usuarioService.registrar(payload);

    expect(httpClient.post).toHaveBeenCalledWith('/auth/registrar', payload);
    expect(resultado).toEqual(perfilMock);
  });

  it('deve enviar POST para /auth/login e retornar o TokenResponse', async () => {
    const credenciais = { email: 'sofia@exemplo.com', senha: 'SenhaForte123' };
    const tokenMock = { token: 'jwt.token', tipo: 'Bearer', expiraEmSegundos: 14400 };
    vi.mocked(httpClient.post).mockResolvedValueOnce({ data: tokenMock });

    const resultado = await usuarioService.login(credenciais);

    expect(httpClient.post).toHaveBeenCalledWith('/auth/login', credenciais);
    expect(resultado).toEqual(tokenMock);
  });

  it('deve enviar GET para /usuarios/me e retornar o perfil autenticado', async () => {
    const perfilMock = { id: 'uuid-1', nome: 'Sofia', email: 'sofia@exemplo.com' };
    vi.mocked(httpClient.get).mockResolvedValueOnce({ data: perfilMock });

    const resultado = await usuarioService.buscarMeuPerfil();

    expect(httpClient.get).toHaveBeenCalledWith('/usuarios/me');
    expect(resultado).toEqual(perfilMock);
  });
});