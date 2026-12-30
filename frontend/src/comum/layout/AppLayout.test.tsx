import { act, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { useAuth } from '../contextos/AuthContext';
import { usuarioService } from '../../usuario/servicos/usuarioService';
import { notificacaoService } from '../../notificacao/servicos/notificacaoService';
import type { HistoricoPunicoesResponse, PunicaoUsuarioResponse } from '../../usuario/tipos/usuario.types';
import { AppLayout } from './AppLayout';

vi.mock('../contextos/AuthContext', () => ({
  useAuth: vi.fn(),
}));

vi.mock('../../usuario/servicos/usuarioService', () => ({
  usuarioService: {
    buscarMinhasPunicoes: vi.fn(),
  },
}));

vi.mock('../../notificacao/servicos/notificacaoService', () => ({
  notificacaoService: {
    listarMinhas: vi.fn(),
    marcarComoLida: vi.fn(),
    marcarTodasComoLidas: vi.fn(),
  },
}));

function punicao(overrides: Partial<PunicaoUsuarioResponse> = {}): PunicaoUsuarioResponse {
  return {
    id: 'p1',
    tipoAlvo: 'USUARIO',
    alvoId: 'u1',
    tipo: 'LIMITACAO',
    restricao: 'CRIAR_ORGANIZACAO',
    motivo: 'Motivo',
    aplicadoPorId: 'a1',
    expiraEm: '2027-01-01T12:00:00Z',
    ativa: true,
    status: 'ATIVA',
    revogadaEm: null,
    revogadaPorId: null,
    motivoRevogacao: null,
    perdoadaEm: null,
    perdoadaPorId: null,
    motivoPerdao: null,
    criadoEm: '2026-12-29T12:00:00Z',
    ...overrides,
  };
}

function historico(punicoes: PunicaoUsuarioResponse[]): HistoricoPunicoesResponse {
  return { strikes: punicoes.length, punicoes };
}

function renderarLayout() {
  return render(
    <MemoryRouter>
      <AppLayout />
    </MemoryRouter>
  );
}

describe('AppLayout', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(useAuth).mockReturnValue({
      usuario: {
        id: 'u1',
        nome: 'Ana',
        sobrenome: 'Teste',
        email: 'ana@exemplo.com',
        status: 'ATIVO',
        papeisGlobais: ['USUARIO'],
        criadoEm: '2026-01-01T00:00:00Z',
        alteradoEm: '2026-01-01T00:00:00Z',
      },
      estaAutenticado: true,
      carregando: false,
      login: vi.fn(),
      logout: vi.fn(),
      atualizarUsuario: vi.fn(),
    });
    vi.mocked(notificacaoService.listarMinhas).mockResolvedValue({
      naoLidas: 0,
      notificacoes: [],
    });
  });

  it('usuario sem punicoes ve o layout normal com sino de notificacoes e aba Punicoes', async () => {
    vi.mocked(usuarioService.buscarMinhasPunicoes).mockResolvedValue(historico([]));

    renderarLayout();

    expect(await screen.findByText('Minha Conta')).toBeTruthy();
    expect(screen.getByRole('link', { name: 'Punições' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Notificações' })).toBeTruthy();
    expect(screen.queryByRole('alert')).toBeNull();
  });

  it('limitacao ativa exibe banner no topo (sem advertencias)', async () => {
    vi.mocked(usuarioService.buscarMinhasPunicoes).mockResolvedValue(
      historico([punicao()])
    );

    renderarLayout();

    expect(await screen.findByRole('alert', { name: 'Limitações ativas' })).toBeTruthy();
    expect(screen.getByText('Limitação')).toBeTruthy();
  });

  it('advertencia ativa nao exibe banner (apena historico)', async () => {
    vi.mocked(usuarioService.buscarMinhasPunicoes).mockResolvedValue(
      historico([punicao({ tipo: 'ADVERTENCIA', restricao: null, ativa: false })])
    );

    renderarLayout();

    await waitFor(() => {
      expect(usuarioService.buscarMinhasPunicoes).toHaveBeenCalled();
    });
    expect(screen.queryByRole('alert')).toBeNull();
  });

  it('bloqueio temporario/permanente ativo substitui o layout pela tela de conta bloqueada', async () => {
    const logout = vi.fn();
    vi.mocked(useAuth).mockReturnValue({
      usuario: {
        id: 'u1', nome: 'Ana', sobrenome: 'Teste', email: 'ana@exemplo.com',
        status: 'ATIVO', papeisGlobais: ['USUARIO'],
        criadoEm: '2026-01-01T00:00:00Z', alteradoEm: '2026-01-01T00:00:00Z',
      },
      estaAutenticado: true,
      carregando: false,
      login: vi.fn(),
      logout,
      atualizarUsuario: vi.fn(),
    });
    vi.mocked(usuarioService.buscarMinhasPunicoes).mockResolvedValue(
      historico([punicao({ tipo: 'BLOQUEIO_TEMPORARIO', restricao: null, motivo: 'Conduta' })])
    );

    renderarLayout();

    expect(await screen.findByRole('heading', { level: 1, name: 'Conta bloqueada' })).toBeTruthy();
    expect(screen.getByText('Bloqueio temporário')).toBeTruthy();
    expect(screen.getByText('Conduta')).toBeTruthy();
    // sem dashboard/sidebar para conta bloqueada
    expect(screen.queryByText('Minha Conta')).toBeNull();
    expect(screen.queryByText('Scheduler')).toBeNull();

    await userEvent.setup().click(screen.getByRole('button', { name: 'Sair' }));
    expect(logout).toHaveBeenCalledOnce();
  });

  it('falha ao carregar punicoes nao bloqueia o layout', async () => {
    vi.mocked(usuarioService.buscarMinhasPunicoes).mockRejectedValue(new Error('offline'));

    renderarLayout();

    expect(await screen.findByText('Minha Conta')).toBeTruthy();
    expect(screen.queryByRole('alert')).toBeNull();
  });

  it('bloqueio descoberto pelo worker troca imediatamente para a tela de conta bloqueada (sem F5)', async () => {
    vi.useFakeTimers();
    try {
      vi.mocked(usuarioService.buscarMinhasPunicoes)
        .mockResolvedValueOnce(historico([]))
        .mockResolvedValue(historico([
          punicao({
            tipo: 'BLOQUEIO_TEMPORARIO',
            restricao: null,
            motivo: 'Conduta superviniente',
          }),
        ]));

      renderarLayout();

      // estado inicial: layout normal, sem tela de bloqueio
      expect(screen.getByText('Minha Conta')).toBeTruthy();
      expect(screen.queryByRole('heading', { name: 'Conta bloqueada' })).toBeNull();

      // worker de polling: o bloqueio descoberto no tick troca a tela sem recarregar
      await act(async () => {
        await vi.advanceTimersByTimeAsync(20_000);
      });
      vi.useRealTimers();

      expect(
        await screen.findByRole('heading', { level: 1, name: 'Conta bloqueada' })
      ).toBeTruthy();
      expect(screen.getByText('Conduta superviniente')).toBeTruthy();
      expect(screen.queryByText('Minha Conta')).toBeNull();
    } finally {
      vi.useRealTimers();
    }
  });

  it('hamburger abre o drawer de navegacao e o overlay o fecha', async () => {
    vi.mocked(usuarioService.buscarMinhasPunicoes).mockResolvedValue(historico([]));
    const user = userEvent.setup();

    renderarLayout();

    const botao = await screen.findByRole('button', { name: 'Abrir menu' });
    expect(botao.getAttribute('aria-expanded')).toBe('false');
    expect(document.querySelector('.app-sidebar-overlay')).toBeNull();

    await user.click(botao);
    expect(botao.getAttribute('aria-expanded')).toBe('true');
    expect(document.querySelector('.app-sidebar-overlay')).toBeTruthy();
    expect(
      document.querySelector('.app-sidebar')?.classList.contains('app-sidebar-aberta')
    ).toBe(true);

    // Clicar no overlay fecha o drawer
    const overlay = document.querySelector('.app-sidebar-overlay') as HTMLElement;
    await user.click(overlay);
    expect(botao.getAttribute('aria-expanded')).toBe('false');
    expect(document.querySelector('.app-sidebar-overlay')).toBeNull();
  });

  it('navegar por um item do menu fecha o drawer', async () => {
    vi.mocked(usuarioService.buscarMinhasPunicoes).mockResolvedValue(historico([]));
    const user = userEvent.setup();

    renderarLayout();

    await user.click(await screen.findByRole('button', { name: 'Abrir menu' }));
    expect(document.querySelector('.app-sidebar-overlay')).toBeTruthy();

    await user.click(screen.getByRole('link', { name: 'Meu Perfil' }));

    expect(document.querySelector('.app-sidebar-overlay')).toBeNull();
    expect(
      screen.getByRole('button', { name: 'Abrir menu' }).getAttribute('aria-expanded')
    ).toBe('false');
  });
});