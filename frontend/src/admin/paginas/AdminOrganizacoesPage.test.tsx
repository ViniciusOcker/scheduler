import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { useAuth } from '../../comum/contextos/AuthContext';
import { adminService } from '../servicos/adminService';
import type { AdminOrganizacaoResponse } from '../tipos/admin.types';
import { AdminOrganizacoesPage } from './AdminOrganizacoesPage';

vi.mock('../../comum/contextos/AuthContext', () => ({
  useAuth: vi.fn(),
}));

vi.mock('../servicos/adminService', () => ({
  adminService: {
    listarOrganizacoes: vi.fn(),
    restaurarOrganizacao: vi.fn(),
    renomearOrganizacao: vi.fn(),
  },
}));

const organizacaoExemplo: AdminOrganizacaoResponse = {
  id: 'org1',
  nome: 'Clínica Vida',
  donoId: 'dono-1',
  donoEmail: 'dono@exemplo.com',
  status: 'ATIVA',
  ultimaAtividadeEm: '2026-12-01T00:00:00Z',
  excluidaEm: null,
  exclusaoFisicaPrevistaPara: null,
  criadoEm: '2026-01-01T00:00:00Z',
  alteradoEm: '2026-01-01T00:00:00Z',
};

function paginaCom(org: AdminOrganizacaoResponse) {
  return {
    content: [org],
    totalElements: 1,
    totalPages: 1,
    size: 20,
    number: 0,
    first: true,
    last: true,
    empty: false,
  };
}

function autenticarComo(...papeis: Array<'USUARIO' | 'OPERADOR' | 'AUDITOR' | 'SYSADMIN'>) {
  vi.mocked(useAuth).mockReturnValue({
    usuario: {
      id: 'admin-1',
      nome: 'Admin',
      sobrenome: 'Global',
      email: 'admin@exemplo.com',
      status: 'ATIVO',
      papeisGlobais: papeis,
      criadoEm: '2026-01-01T00:00:00Z',
      alteradoEm: '2026-01-01T00:00:00Z',
    },
    estaAutenticado: true,
    carregando: false,
    login: vi.fn(),
    logout: vi.fn(),
    atualizarUsuario: vi.fn(),
  });
}

function renderizarPagina() {
  return render(
    <MemoryRouter>
      <AdminOrganizacoesPage />
    </MemoryRouter>
  );
}

describe('AdminOrganizacoesPage (IAM embutido)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(adminService.listarOrganizacoes).mockResolvedValue(paginaCom(organizacaoExemplo));
  });

  it('OPERADOR renomeia a organizacao pelo modal', async () => {
    autenticarComo('OPERADOR');
    vi.mocked(adminService.renomearOrganizacao).mockResolvedValue({
      ...organizacaoExemplo,
      nome: 'Clínica Nova',
    });

    renderizarPagina();
    const user = userEvent.setup();

    const botao = await screen.findByRole('button', { name: 'Renomear' });
    await user.click(botao);

    const dialog = await screen.findByRole('dialog', { name: 'Renomear organização' });
    const campo = screen.getByLabelText('Novo nome');
    expect((campo as HTMLInputElement).value).toBe('Clínica Vida');

    await user.clear(campo);
    await user.type(campo, 'Clínica Nova');
    await user.click(screen.getByRole('button', { name: 'Salvar nome' }));

    await waitFor(() => {
      expect(adminService.renomearOrganizacao).toHaveBeenCalledWith('org1', {
        nome: 'Clínica Nova',
      });
    });
    expect(await screen.findByText('Organização renomeada com sucesso.')).toBeTruthy();
    expect(dialog).toBeTruthy();
  });

  it('nao oferece renomeacao para organizacoes excluidas', async () => {
    autenticarComo('SYSADMIN');
    vi.mocked(adminService.listarOrganizacoes).mockResolvedValue(
      paginaCom({ ...organizacaoExemplo, status: 'EXCLUIDA' })
    );

    renderizarPagina();

    expect(await screen.findByText('Clínica Vida')).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Renomear' })).toBeNull();
    // acao de restauracao permanece disponivel para EXCLUIDA
    expect(screen.getByRole('button', { name: 'Restaurar' })).toBeTruthy();
  });

  it('AUDITOR nao ve acao de renomeacao', async () => {
    autenticarComo('AUDITOR');

    renderizarPagina();

    expect(await screen.findByText('Clínica Vida')).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Renomear' })).toBeNull();
  });
});