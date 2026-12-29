import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { usuarioService } from '../../usuario/servicos/usuarioService';
import type { PunicaoUsuarioResponse } from '../../usuario/tipos/usuario.types';
import { NotificacaoPunicoes } from './NotificacaoPunicoes';

vi.mock('../../usuario/servicos/usuarioService', () => ({
  usuarioService: {
    buscarMinhasPunicoes: vi.fn(),
  },
}));

function punicao(overrides: Partial<PunicaoUsuarioResponse> = {}): PunicaoUsuarioResponse {
  return {
    id: 'punicao-1',
    tipoAlvo: 'USUARIO',
    alvoId: 'usuario-1',
    tipo: 'LIMITACAO',
    restricao: 'CRIAR_ORGANIZACAO',
    motivo: 'Uso inadequado de organizações',
    aplicadoPorId: 'admin-1',
    expiraEm: '2027-01-01T12:00:00Z',
    ativa: true,
    revogadaEm: null,
    revogadaPorId: null,
    motivoRevogacao: null,
    criadoEm: '2026-12-29T12:00:00Z',
    ...overrides,
  };
}

describe('NotificacaoPunicoes', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renderiza punição ativa com tipo, restrição, motivo e expiração', async () => {
    vi.mocked(usuarioService.buscarMinhasPunicoes).mockResolvedValue([punicao()]);

    render(<NotificacaoPunicoes />);

    expect(await screen.findByRole('alert')).toBeTruthy();
    expect(screen.getByText('Limitação')).toBeTruthy();
    expect(screen.getByText(/Criar organizações/)).toBeTruthy();
    expect(screen.getByText(/Uso inadequado de organizações/)).toBeTruthy();
    expect(screen.getByText(/Expira em:/)).toBeTruthy();
  });

  it('não renderiza nada quando não há punições ativas', async () => {
    vi.mocked(usuarioService.buscarMinhasPunicoes).mockResolvedValue([
      punicao({ ativa: false, tipo: 'ADVERTENCIA', restricao: null }),
    ]);

    const { container } = render(<NotificacaoPunicoes />);

    await waitFor(() => {
      expect(container.querySelector('[role="alert"]')).toBeNull();
    });
  });

  it('silencia erros da API e não bloqueia a navegação', async () => {
    vi.mocked(usuarioService.buscarMinhasPunicoes).mockRejectedValue(new Error('offline'));

    const { container } = render(<NotificacaoPunicoes />);

    await waitFor(() => {
      expect(container.querySelector('[role="alert"]')).toBeNull();
    });
  });

  it('permite dispensar o banner ativo', async () => {
    vi.mocked(usuarioService.buscarMinhasPunicoes).mockResolvedValue([punicao()]);

    render(<NotificacaoPunicoes />);

    const fechar = await screen.findByRole('button', { name: 'Dispensar aviso de punições' });
    await userEvent.setup().click(fechar);

    expect(screen.queryByRole('alert')).toBeNull();
  });
});
