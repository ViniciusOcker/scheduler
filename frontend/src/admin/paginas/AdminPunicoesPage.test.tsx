import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { useAuth } from '../../comum/contextos/AuthContext';
import { adminService } from '../servicos/adminService';
import type { PunicaoResponse } from '../tipos/admin.types';
import { AdminPunicoesPage } from './AdminPunicoesPage';

vi.mock('../../comum/contextos/AuthContext', () => ({
  useAuth: vi.fn(),
}));

vi.mock('../servicos/adminService', () => ({
  adminService: {
    listarHistoricoPunicoes: vi.fn(),
    aplicarPunicao: vi.fn(),
    revogarPunicao: vi.fn(),
    perdoarPunicao: vi.fn(),
  },
}));

vi.mock('../componentes/SeletorUsuarioModal', () => ({
  SeletorUsuarioModal: () => <div data-testid="seletor-usuario" />,
}));

vi.mock('../componentes/SeletorOrganizacaoModal', () => ({
  SeletorOrganizacaoModal: () => <div data-testid="seletor-organizacao" />,
}));

function punicao(overrides: Partial<PunicaoResponse> = {}): PunicaoResponse {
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

function renderizarPagina() {
  return render(
    <MemoryRouter initialEntries={['/admin/punicoes?tipoAlvo=USUARIO&alvoId=u1']}>
      <AdminPunicoesPage />
    </MemoryRouter>
  );
}

describe('AdminPunicoesPage (revogar x perdoar)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(useAuth).mockReturnValue({
      usuario: {
        id: 'admin-1',
        nome: 'Admin',
        sobrenome: 'Global',
        email: 'admin@exemplo.com',
        status: 'ATIVO',
        papeisGlobais: ['OPERADOR'],
        criadoEm: '2026-01-01T00:00:00Z',
        alteradoEm: '2026-01-01T00:00:00Z',
      },
      estaAutenticado: true,
      carregando: false,
      login: vi.fn(),
      logout: vi.fn(),
      atualizarUsuario: vi.fn(),
    });
  });

  it('advertencia ativa nao oferece revogacao nem perdao; limitacao e bloqueio permanente oferecem ambos', async () => {
    vi.mocked(adminService.listarHistoricoPunicoes).mockResolvedValue([
      punicao({ id: 'advertencia', tipo: 'ADVERTENCIA', restricao: null }),
      punicao({ id: 'limitacao', tipo: 'LIMITACAO' }),
      punicao({ id: 'bloqueio', tipo: 'BLOQUEIO_PERMANENTE', restricao: null }),
      punicao({
        id: 'revogada',
        tipo: 'BLOQUEIO_TEMPORARIO',
        restricao: null,
        ativa: false,
        status: 'REVOGADA',
        motivoRevogacao: 'Revisada',
        revogadaEm: '2026-12-29T13:00:00Z',
      }),
    ]);

    renderizarPagina();

    await waitFor(() => {
      expect(adminService.listarHistoricoPunicoes).toHaveBeenCalledWith('USUARIO', 'u1');
    });

    // Apenas a LIMITACAO e o BLOQUEIO_PERMANENTE ativos tem acoes
    // (advertencia nao possui revogacao/perdao; revogada esta inativa).
    expect(screen.getAllByRole('button', { name: 'Revogar' })).toHaveLength(2);
    expect(screen.getAllByRole('button', { name: 'Perdoar' })).toHaveLength(2);

    // Status exibidos
    expect(screen.getAllByText('Ativa')).toHaveLength(3);
    expect(screen.getByText('Revogada')).toBeTruthy();
  });

  it('fluxo de perdao: abre o campo de motivo e envia via adminService', async () => {
    vi.mocked(adminService.listarHistoricoPunicoes).mockResolvedValue([
      punicao({ id: 'limitacao', tipo: 'LIMITACAO' }),
    ]);
    vi.mocked(adminService.perdoarPunicao).mockResolvedValue(
      punicao({ id: 'limitacao', ativa: false, status: 'PERDOADA', motivoPerdao: 'Por engano' })
    );

    renderizarPagina();

    const user = userEvent.setup();
    await user.click(await screen.findByRole('button', { name: 'Perdoar' }));

    const campo = screen.getByPlaceholderText('Motivo do perdão');
    await user.type(campo, 'Por engano');
    await user.click(screen.getByRole('button', { name: 'Confirmar perdão' }));

    await waitFor(() => {
      expect(adminService.perdoarPunicao).toHaveBeenCalledWith('limitacao', {
        motivoPerdao: 'Por engano',
      });
    });
    expect(await screen.findByText(/Punição perdoada com sucesso/)).toBeTruthy();
  });

  it('auditor (sem permissao de gestao) nao ve acoes de revogar/perdoar', async () => {
    vi.mocked(useAuth).mockReturnValue({
      usuario: {
        id: 'aud-1',
        nome: 'Aud',
        sobrenome: 'itor',
        email: 'auditor@exemplo.com',
        status: 'ATIVO',
        papeisGlobais: ['AUDITOR'],
        criadoEm: '2026-01-01T00:00:00Z',
        alteradoEm: '2026-01-01T00:00:00Z',
      },
      estaAutenticado: true,
      carregando: false,
      login: vi.fn(),
      logout: vi.fn(),
      atualizarUsuario: vi.fn(),
    });
    vi.mocked(adminService.listarHistoricoPunicoes).mockResolvedValue([
      punicao({ id: 'limitacao', tipo: 'LIMITACAO' }),
    ]);

    renderizarPagina();

    await waitFor(() => {
      expect(adminService.listarHistoricoPunicoes).toHaveBeenCalled();
    });
    expect(screen.queryByRole('button', { name: 'Revogar' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Perdoar' })).toBeNull();
  });
});