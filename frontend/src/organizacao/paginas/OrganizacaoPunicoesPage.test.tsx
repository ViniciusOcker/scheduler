import { render, screen } from '@testing-library/react';
import { MemoryRouter, Outlet, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { organizacaoService } from '../servicos/organizacaoService';
import type { OrganizacaoOutletContext } from '../layout/OrganizacaoLayout';
import type { OrganizacaoDetalheResponse } from '../tipos/organizacao.types';
import { OrganizacaoPunicoesPage } from './OrganizacaoPunicoesPage';

vi.mock('../servicos/organizacaoService', () => ({
  organizacaoService: {
    buscarPunicoesOrganizacao: vi.fn(),
  },
}));

const organizacao: OrganizacaoDetalheResponse = {
  id: 'org-1',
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

function renderizarPagina() {
  const contexto: OrganizacaoOutletContext = {
    organizacao,
    recarregar: vi.fn().mockResolvedValue(undefined),
    bloqueioAtivo: false,
    restricoesAtivas: new Set(),
  };

  return render(
    <MemoryRouter initialEntries={['/org/punicoes']}>
      <Routes>
        <Route path="/org" element={<Outlet context={contexto} />}>
          <Route path="punicoes" element={<OrganizacaoPunicoesPage />} />
        </Route>
      </Routes>
    </MemoryRouter>
  );
}

describe('OrganizacaoPunicoesPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('exibe strikes e historico de punicoes da organizacao', async () => {
    vi.mocked(organizacaoService.buscarPunicoesOrganizacao).mockResolvedValue({
      strikes: 1,
      punicoes: [
        {
          id: 'p1',
          tipoAlvo: 'ORGANIZACAO',
          alvoId: 'org-1',
          tipo: 'BLOQUEIO_TEMPORARIO',
          restricao: null,
          motivo: 'Irregularidade cadastral',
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
        },
      ],
    });

    renderizarPagina();

    expect(await screen.findByText('Irregularidade cadastral')).toBeTruthy();
    expect(screen.getByText('1')).toBeTruthy();
    expect(screen.getByText('Bloqueio temporário')).toBeTruthy();
    expect(screen.getByText('Ativa')).toBeTruthy();
    expect(organizacaoService.buscarPunicoesOrganizacao).toHaveBeenCalledWith('org-1');
  });

  it('exibe erro quando o membro nao tem permissao de leitura', async () => {
    vi.mocked(organizacaoService.buscarPunicoesOrganizacao).mockRejectedValue({
      isAxiosError: true,
      response: { status: 403, data: { detail: 'Acesso negado' } },
    });

    renderizarPagina();

    expect(await screen.findByText('Acesso negado')).toBeTruthy();
  });
});