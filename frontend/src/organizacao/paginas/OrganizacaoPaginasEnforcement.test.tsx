import { render, screen } from '@testing-library/react';
import type { ReactElement } from 'react';
import { MemoryRouter, Outlet, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { RestricaoFuncional } from '../../usuario/tipos/usuario.types';
import { organizacaoService } from '../servicos/organizacaoService';
import type { OrganizacaoOutletContext } from '../layout/OrganizacaoLayout';
import type { OrganizacaoDetalheResponse } from '../tipos/organizacao.types';
import { OrganizacaoDetalhesPage } from './OrganizacaoDetalhesPage';
import { OrganizacaoConvitesPage } from './OrganizacaoConvitesPage';
import { OrganizacaoMembrosPage } from './OrganizacaoMembrosPage';

vi.mock('../servicos/organizacaoService', () => ({
  organizacaoService: {
    listarConvitesDaOrganizacao: vi.fn(),
    listarMembros: vi.fn(),
  },
}));

const organizacao: OrganizacaoDetalheResponse = {
  id: 'org-1',
  nome: 'Clínica Teste',
  donoId: 'dono-1',
  donoEmail: 'dono@exemplo.com',
  status: 'ATIVA',
  meuPapel: 'GERENCIA',
  ehDono: true,
  ultimaAtividadeEm: '2026-12-29T12:00:00Z',
  criadoEm: '2026-01-01T00:00:00Z',
  alteradoEm: '2026-01-01T00:00:00Z',
};

function LayoutComOutlet({ contexto }: { contexto: OrganizacaoOutletContext }) {
  return <Outlet context={contexto} />;
}

function renderizarPagina(
  element: ReactElement,
  enforcement: { bloqueioAtivo?: boolean; restricoesAtivas?: Set<RestricaoFuncional> } = {}
) {
  const contexto: OrganizacaoOutletContext = {
    organizacao,
    recarregar: vi.fn().mockResolvedValue(undefined),
    bloqueioAtivo: false,
    restricoesAtivas: new Set<RestricaoFuncional>(),
    ...enforcement,
  };

  return render(
    <MemoryRouter initialEntries={['/org']}>
      <Routes>
        <Route path="/org" element={<LayoutComOutlet contexto={contexto} />}>
          <Route index element={element} />
        </Route>
      </Routes>
    </MemoryRouter>
  );
}

describe('Enforcement de punições nas páginas da organização', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(organizacaoService.listarConvitesDaOrganizacao).mockResolvedValue({
      content: [],
      totalElements: 0,
      totalPages: 0,
      size: 20,
      number: 0,
      first: true,
      last: true,
      empty: true,
    });
    vi.mocked(organizacaoService.listarMembros).mockResolvedValue({
      content: [],
      totalElements: 0,
      totalPages: 0,
      size: 20,
      number: 0,
      first: true,
      last: true,
      empty: true,
    });
  });

  describe('OrganizacaoDetalhesPage', () => {
    it('LIMITACAO/EDITAR_DADOS_ORGANIZACAO desabilita a renomeação', async () => {
      renderizarPagina(<OrganizacaoDetalhesPage />, {
        restricoesAtivas: new Set<RestricaoFuncional>(['EDITAR_DADOS_ORGANIZACAO']),
      });

      expect(await screen.findByText('Renomear organização')).toBeTruthy();
      const botao = screen.getByRole('button', { name: 'Salvar nome' }) as HTMLButtonElement;
      expect(botao.disabled).toBe(true);
      expect(screen.getByText(/Edição de dados da organização restringida/)).toBeTruthy();
    });

    it('bloqueio ativo desabilita renomeação e exclusão (modo somente leitura)', async () => {
      renderizarPagina(<OrganizacaoDetalhesPage />, { bloqueioAtivo: true });

      expect(await screen.findByText('Renomear organização')).toBeTruthy();
      expect((screen.getByRole('button', { name: 'Salvar nome' }) as HTMLButtonElement).disabled).toBe(true);
      expect((screen.getByRole('button', { name: 'Excluir organização' }) as HTMLButtonElement).disabled).toBe(true);
      expect(screen.getByText(/modo somente leitura/i)).toBeTruthy();
    });

    it('sem punição ativa as ações de dono permanecem habilitadas', async () => {
      renderizarPagina(<OrganizacaoDetalhesPage />);

      expect(await screen.findByText('Renomear organização')).toBeTruthy();
      expect((screen.getByRole('button', { name: 'Salvar nome' }) as HTMLButtonElement).disabled).toBe(true);
      // desabilitado apenas porque o nome ainda não foi alterado (não por punição)
      expect(screen.getByRole('button', { name: 'Excluir organização' })).toBeTruthy();
      expect((screen.getByRole('button', { name: 'Excluir organização' }) as HTMLButtonElement).disabled).toBe(false);
    });
  });

  describe('OrganizacaoConvitesPage', () => {
    it('LIMITACAO/ENVIAR_CONVITES desabilita o envio de convites', async () => {
      renderizarPagina(<OrganizacaoConvitesPage />, {
        restricoesAtivas: new Set<RestricaoFuncional>(['ENVIAR_CONVITES']),
      });

      expect(await screen.findByText('Convites')).toBeTruthy();
      const botao = screen.getByRole('button', { name: 'Enviar Convite' }) as HTMLButtonElement;
      expect(botao.disabled).toBe(true);
      expect((screen.getByLabelText('E-mail do convidado') as HTMLInputElement).disabled).toBe(true);
      expect(screen.getByText(/Envio de convites restrito/)).toBeTruthy();
    });

    it('bloqueio ativo desabilita envio e cancelamento', async () => {
      vi.mocked(organizacaoService.listarConvitesDaOrganizacao).mockResolvedValue({
        content: [
          {
            id: 'c1',
            organizacaoId: 'org-1',
            organizacaoNome: 'Clínica Teste',
            emailConvidado: 'convidado@exemplo.com',
            papel: 'ATENDENTE',
            status: 'PENDENTE',
            expiraEm: '2027-01-01T12:00:00Z',
            criadoEm: '2026-12-29T12:00:00Z',
          },
        ],
        totalElements: 1,
        totalPages: 1,
        size: 20,
        number: 0,
        first: true,
        last: true,
        empty: false,
      });

      renderizarPagina(<OrganizacaoConvitesPage />, { bloqueioAtivo: true });

      expect(await screen.findByText('convidado@exemplo.com')).toBeTruthy();
      expect((screen.getByRole('button', { name: 'Enviar Convite' }) as HTMLButtonElement).disabled).toBe(true);
      expect((screen.getByRole('button', { name: 'Cancelar' }) as HTMLButtonElement).disabled).toBe(true);
    });
  });

  describe('OrganizacaoMembrosPage', () => {
    it('bloqueio ativo desabilita a gestão de membros', async () => {
      vi.mocked(organizacaoService.listarMembros).mockResolvedValue({
        content: [
          {
            usuarioId: 'm1',
            nome: 'Maria',
            sobrenome: 'Silva',
            email: 'maria@exemplo.com',
            papel: 'ATENDENTE',
            ehDono: false,
            criadoEm: '2026-01-01T00:00:00Z',
          },
        ],
        totalElements: 1,
        totalPages: 1,
        size: 20,
        number: 0,
        first: true,
        last: true,
        empty: false,
      });

      renderizarPagina(<OrganizacaoMembrosPage />, { bloqueioAtivo: true });

      expect(await screen.findByText(/Maria/)).toBeTruthy();
      expect((screen.getByRole('button', { name: 'Remover' }) as HTMLButtonElement).disabled).toBe(true);
      expect((screen.getByRole('button', { name: 'Transferir posse' }) as HTMLButtonElement).disabled).toBe(true);
      expect(screen.getByText(/modo somente leitura/i)).toBeTruthy();
    });
  });
});