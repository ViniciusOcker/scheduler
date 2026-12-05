import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { useAuth } from '../../comum/contextos/AuthContext';
import { PerfilPage } from './PerfilPage';

vi.mock('../../comum/contextos/AuthContext', () => ({
  useAuth: vi.fn(),
}));

describe('PerfilPage', () => {
  it('deve renderizar dados do usuario autenticado e acionar logout ao clicar em Sair', async () => {
    const user = userEvent.setup();
    const logoutMock = vi.fn();

    vi.mocked(useAuth).mockReturnValue({
      usuario: {
        id: 'uuid-1',
        nome: 'Sofia',
        sobrenome: 'Fagundes',
        email: 'sofia@exemplo.com',
        status: 'ATIVO',
        admin: false,
        criadoEm: '2026-12-04T12:00:00Z',
        alteradoEm: '2026-12-04T12:00:00Z',
      },
      estaAutenticado: true,
      carregando: false,
      login: vi.fn(),
      logout: logoutMock,
    });

    render(<PerfilPage />);

    expect(screen.getByText('Sofia Fagundes')).toBeTruthy();
    expect(screen.getByText('sofia@exemplo.com')).toBeTruthy();
    expect(screen.getByText('ATIVO')).toBeTruthy();
    expect(screen.getByText('Usuario padrao')).toBeTruthy();

    await user.click(screen.getByRole('button', { name: 'Sair' }));
    expect(logoutMock).toHaveBeenCalledTimes(1);
  });
});