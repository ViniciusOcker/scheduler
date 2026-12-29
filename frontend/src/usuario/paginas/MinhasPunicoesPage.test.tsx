import { render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { usuarioService } from '../servicos/usuarioService';
import type { PunicaoUsuarioResponse } from '../tipos/usuario.types';
import { MinhasPunicoesPage } from './MinhasPunicoesPage';

vi.mock('../servicos/usuarioService', () => ({
  usuarioService: {
    buscarMinhasPunicoes: vi.fn(),
  },
}));

function punicao(overrides: Partial<PunicaoUsuarioResponse> = {}): PunicaoUsuarioResponse {
  return {
    id: 'p1',
    tipoAlvo: 'USUARIO',
    alvoId: 'u1',
    tipo: 'LIMITACAO',
    restricao: 'CRIAR_ORGANIZACAO',
    motivo: 'Motivo da limitação',
    aplicadoPorId: 'a1',
    expiraEm: '2027-01-01T12:00:00Z',
    ativa: false,
    status: 'PERDOADA',
    revogadaEm: null,
    revogadaPorId: null,
    motivoRevogacao: null,
    perdoadaEm: '2026-12-29T13:00:00Z',
    perdoadaPorId: 'a1',
    motivoPerdao: 'Aplicada por engano',
    criadoEm: '2026-12-28T12:00:00Z',
    ...overrides,
  };
}

describe('MinhasPunicoesPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('exibe contador de strikes e historico com status/perdao', async () => {
    vi.mocked(usuarioService.buscarMinhasPunicoes).mockResolvedValue({
      strikes: 2,
      punicoes: [
        punicao(),
        punicao({
          id: 'p2',
          tipo: 'BLOQUEIO_TEMPORARIO',
          restricao: null,
          ativa: false,
          status: 'REVOGADA',
          motivo: 'Bloqueio revogado',
          motivoRevogacao: 'Revisada',
          revogadaEm: '2026-12-29T14:00:00Z',
        }),
      ],
    });

    render(<MinhasPunicoesPage />);

    expect(await screen.findByText('2')).toBeTruthy();
    expect(screen.getByText(/Limitações e bloqueios não revogados/)).toBeTruthy();
    expect(screen.getByText('Motivo da limitação')).toBeTruthy();
    expect(screen.getByText('Perdoada')).toBeTruthy();
    expect(screen.getByText(/Aplicada por engano/)).toBeTruthy();
    expect(screen.getByText('Revogada')).toBeTruthy();
    expect(screen.getByText(/Revisada/)).toBeTruthy();
  });

  it('exibe mensagem de historico vazio', async () => {
    vi.mocked(usuarioService.buscarMinhasPunicoes).mockResolvedValue({
      strikes: 0,
      punicoes: [],
    });

    render(<MinhasPunicoesPage />);

    expect(await screen.findByText('0')).toBeTruthy();
    expect(screen.getByText('Nenhuma punição registrada.')).toBeTruthy();
  });

  it('exibe erro da API', async () => {
    vi.mocked(usuarioService.buscarMinhasPunicoes).mockRejectedValue({
      isAxiosError: true,
      response: { status: 500, data: { detail: 'Falha interna' } },
    });

    render(<MinhasPunicoesPage />);

    expect(await screen.findByText('Falha interna')).toBeTruthy();
  });
});