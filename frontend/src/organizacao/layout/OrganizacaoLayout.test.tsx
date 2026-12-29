import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { PunicaoUsuarioResponse } from '../../usuario/tipos/usuario.types';
import { organizacaoService } from '../servicos/organizacaoService';
import type { OrganizacaoDetalheResponse } from '../tipos/organizacao.types';
import { OrganizacaoLayout } from './OrganizacaoLayout';

vi.mock('../servicos/organizacaoService', () => ({
  organizacaoService: {
    buscarPorId: vi.fn(),
    buscarPunicoesOrganizacao: vi.fn(),
    sairDaOrganizacao: vi.fn(),
  },
}));

const ORG_ID = '11111111-2222-3333-4444-555555555555';

const organizacao: OrganizacaoDetalheResponse = {
  id: ORG_ID,
  nome: 'Clínica Teste',
  donoId: 'dono-1',
  donoEmail: 'dono@exemplo.com',
  status: 'ATIVA',
  meuPapel: 'GERENCIA',
  ehDono: false,
  ultimaAtividadeEm: '2026-12-29T12:00:00Z',
  criadoEm: '2026-01-01T00:00:00Z',
  alteradoEm: '2026-01-01T00:00:00Z',
};

function punicao(overrides: Partial<PunicaoUsuarioResponse> = {}): PunicaoUsuarioResponse {
  return {
    id: 'p1',
    tipoAlvo: 'ORGANIZACAO',
    alvoId: ORG_ID,
    tipo: 'LIMITACAO',
    restricao: 'ENVIAR_CONVITES',
    motivo: 'Spam de convites',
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

function renderizarLayout() {
  return render(
    <MemoryRouter initialEntries={[`/organizacoes/${ORG_ID}`]}>
      <Routes>
        <Route path="/organizacoes/:organizacaoId" element={<OrganizacaoLayout />}>
          <Route index element={<div data-testid="child">conteudo</div>} />
          <Route path="punicoes" element={<div data-testid="child">punicoes</div>} />
        </Route>
      </Routes>
    </MemoryRouter>
  );
}

describe('OrganizacaoLayout', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(organizacaoService.buscarPorId).mockResolvedValue(organizacao);
    vi.mocked(organizacaoService.buscarPunicoesOrganizacao).mockResolvedValue({
      strikes: 0,
      punicoes: [],
    });
  });

  it('carrega a organizacao, exibe as abas (inclusive Punicoes) e sem modal sem punicoes', async () => {
    renderizarLayout();

    expect(await screen.findByText('conteudo')).toBeTruthy();
    expect(screen.getByRole('link', { name: 'Punições' })).toBeTruthy();
    expect(screen.getByRole('link', { name: 'Auditoria' })).toBeTruthy();
    await waitFor(() => {
      expect(organizacaoService.buscarPunicoesOrganizacao).toHaveBeenCalledWith(ORG_ID);
    });
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('bloqueio ativo exibe modal de punicao, badge somente leitura e desabilita sair', async () => {
    vi.mocked(organizacaoService.buscarPunicoesOrganizacao).mockResolvedValue({
      strikes: 1,
      punicoes: [punicao({ tipo: 'BLOQUEIO_PERMANENTE', restricao: null, motivo: 'Irregularidade' })],
    });

    renderizarLayout();

    const modal = await screen.findByRole('dialog', { name: 'Punições ativas na organização' });
    expect(modal).toBeTruthy();
    expect(screen.getByText(/modo somente leitura/i)).toBeTruthy();
    expect(screen.getByText('Bloqueio permanente')).toBeTruthy();
    expect(screen.getByText('Somente leitura')).toBeTruthy();
    expect((screen.getByRole('button', { name: 'Sair da organização' }) as HTMLButtonElement).disabled).toBe(true);
  });

  it('limitacao ativa tambem exibe o modal (acoes restritas), sem badge de bloqueio', async () => {
    vi.mocked(organizacaoService.buscarPunicoesOrganizacao).mockResolvedValue({
      strikes: 1,
      punicoes: [punicao()],
    });

    renderizarLayout();

    expect(await screen.findByRole('dialog', { name: 'Punições ativas na organização' })).toBeTruthy();
    expect(screen.getByText(/limitações funcionais/i)).toBeTruthy();
    expect(screen.queryByText('Somente leitura')).toBeNull();
    expect((screen.getByRole('button', { name: 'Sair da organização' }) as HTMLButtonElement).disabled).toBe(false);
  });

  it('falha ao carregar punicoes (ex.: membro sem permissao) nao quebra o layout', async () => {
    vi.mocked(organizacaoService.buscarPunicoesOrganizacao).mockRejectedValue(new Error('403'));

    renderizarLayout();

    expect(await screen.findByText('conteudo')).toBeTruthy();
    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('modal pode ser dispensado', async () => {
    vi.mocked(organizacaoService.buscarPunicoesOrganizacao).mockResolvedValue({
      strikes: 1,
      punicoes: [punicao()],
    });

    renderizarLayout();

    const user = userEvent.setup();
    await user.click(await screen.findByRole('button', { name: 'Fechar' }));

    await waitFor(() => {
      expect(screen.queryByRole('dialog')).toBeNull();
    });
  });
});