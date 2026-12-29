import { render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { useAuth } from '../../comum/contextos/AuthContext';
import { PerfilPage } from './PerfilPage';

vi.mock('../../comum/contextos/AuthContext', () => ({
  useAuth: vi.fn(),
}));

describe('PerfilPage', () => {
  it('deve renderizar dados do usuario autenticado', () => {
    vi.mocked(useAuth).mockReturnValue({
      usuario: {
        id: 'uuid-1',
        nome: 'Sofia',
        sobrenome: 'Fagundes',
        email: 'sofia@exemplo.com',
        status: 'ATIVO',
        papeisGlobais: ['USUARIO'],
        criadoEm: '2026-12-04T12:00:00Z',
        alteradoEm: '2026-12-04T12:00:00Z',
      },
      estaAutenticado: true,
      carregando: false,
      login: vi.fn(),
      logout: vi.fn(),
    });

    render(<PerfilPage />);

    expect(screen.getByText('Sofia Fagundes')).toBeTruthy();
    expect(screen.getByText('sofia@exemplo.com')).toBeTruthy();
    expect(screen.getByText('ATIVO')).toBeTruthy();
    expect(screen.getByText('Usuário padrão')).toBeTruthy();
  });
});