import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { useAuth } from '../../comum/contextos/AuthContext';
import { adminService } from '../servicos/adminService';
import type {
  CheckSystemResponse,
  IntegridadeCorrecaoResponse,
  ManutencaoCicloVidaResponse,
} from '../tipos/admin.types';
import { AdminSistemaPage } from './AdminSistemaPage';

vi.mock('../../comum/contextos/AuthContext', () => ({
  useAuth: vi.fn(),
}));

vi.mock('../servicos/adminService', () => ({
  adminService: {
    checkSystem: vi.fn(),
    corrigirIntegridade: vi.fn(),
    executarManutencaoUsuarios: vi.fn(),
    executarManutencaoOrganizacoes: vi.fn(),
  },
}));

function checkResposta(overrides: Partial<CheckSystemResponse> = {}): CheckSystemResponse {
  return {
    status: 'ALERTA',
    timestamp: '2026-12-30T12:00:00Z',
    migracoes: {
      status: 'EM_DIA',
      totalChangesets: 12,
      ultimoChangeset: {
        id: 'v3-0-0-create-notificacoes',
        autor: 'viniciusocker',
        arquivo: 'db/changelog/v3_notificacoes.yaml',
        dataExecucao: '2026-12-29T10:00:00Z',
        md5: '3:abc123',
      },
      bloqueado: false,
      pendentes: [],
      checksumMensagem: null,
      mensagem: 'Migracoes em dia (12 changesets aplicados)',
    },
    integridade: {
      status: 'ALERTA',
      verificadaEm: '2026-12-30T12:00:00Z',
      totalAnomalias: 2,
      anomalias: [
        {
          tipo: 'EMAIL_DUPLICADO',
          descricao: 'E-mail duplicado entre contas não excluídas',
          quantidade: 1,
          alvos: ['duplicado@exemplo.com (2 contas)'],
        },
        {
          tipo: 'PUNICAO_EXPIRADA_ATIVA',
          descricao: 'Punição com expiração vencida ainda marcada como ativa',
          quantidade: 1,
          alvos: ['punicao-1 USUARIO alvo=u1 expirou em 2026-12-29'],
        },
      ],
    },
    estatisticas: {
      usuariosAtivos: 10,
      usuariosInativos: 2,
      usuariosExcluidos: 1,
      organizacoesAtivas: 5,
      organizacoesExcluidas: 0,
    },
    ...overrides,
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
  } as ReturnType<typeof useAuth>);
}

describe('AdminSistemaPage (CheckSystem — três pilares)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(adminService.checkSystem).mockResolvedValue(checkResposta());
  });

  it('SYSADMIN vê os três pilares: migrações, integridade e manutenção', async () => {
    autenticarComo('SYSADMIN');

    render(<AdminSistemaPage />);

    expect(await screen.findByRole('heading', { name: 'Status do Sistema' })).toBeTruthy();
    // Pilar 1 — migrações
    expect(screen.getByRole('region', { name: 'Migrações e schema' })).toBeTruthy();
    expect(screen.getByText('Em dia')).toBeTruthy();
    expect(screen.getByText('12')).toBeTruthy();
    expect(screen.getByText(/v3-0-0-create-notificacoes/)).toBeTruthy();
    // Pilar 2 — integridade
    expect(screen.getByRole('region', { name: 'Integridade de dados' })).toBeTruthy();
    expect(screen.getByText('E-mail duplicado entre contas não excluídas')).toBeTruthy();
    expect(screen.getByText('Atenção')).toBeTruthy();
    // Pilar 3 — manutenção
    expect(screen.getByRole('region', { name: 'Manutenção' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Ciclo de vida de usuários' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Ciclo de vida de organizações' })).toBeTruthy();
    // Estatísticas mantidas
    expect(screen.getByText('Usuários Ativos')).toBeTruthy();
    expect(screen.getByText('10')).toBeTruthy();
    // Métricas de disponibilidade/uptime removidas da UI
    expect(screen.queryByText(/Uptime/)).toBeNull();
    expect(screen.queryByText(/Latência/)).toBeNull();
  });

  it('não-SYSADMIN vê apenas o aviso de acesso restrito', () => {
    autenticarComo('OPERADOR');

    render(<AdminSistemaPage />);

    expect(screen.getByText('Acesso restrito a administradores do sistema (SYSADMIN).')).toBeTruthy();
    expect(adminService.checkSystem).not.toHaveBeenCalled();
  });

  it('dry-run diagnostica sem aplicar correções', async () => {
    autenticarComo('SYSADMIN');
    const resposta: IntegridadeCorrecaoResponse = {
      dryRun: true,
      executadaEm: '2026-12-30T12:05:00Z',
      antes: checkResposta().integridade,
      correcoesAplicadas: {},
      depois: null,
    };
    vi.mocked(adminService.corrigirIntegridade).mockResolvedValue(resposta);

    render(<AdminSistemaPage />);
    const user = userEvent.setup();

    await user.click(await screen.findByRole('button', { name: 'Dry-run' }));

    await waitFor(() => {
      expect(adminService.corrigirIntegridade).toHaveBeenCalledWith(true);
    });
    expect(await screen.findByRole('status')).toHaveProperty('textContent');
    expect(screen.getByText(/Nenhuma correção foi aplicada \(dry-run\)/)).toBeTruthy();
    expect(screen.getByText(/2 anomalia\(s\) encontradas/)).toBeTruthy();
  });

  it('aplicar correções executa a correção real e recarrega o check', async () => {
    autenticarComo('SYSADMIN');
    const resposta: IntegridadeCorrecaoResponse = {
      dryRun: false,
      executadaEm: '2026-12-30T12:06:00Z',
      antes: checkResposta().integridade,
      correcoesAplicadas: { USUARIO_SEM_PAPEL_BASE: 1 },
      depois: checkResposta({ integridade: { status: 'OK', verificadaEm: '2026-12-30T12:06:00Z', totalAnomalias: 0, anomalias: [] } }).integridade,
    };
    vi.mocked(adminService.corrigirIntegridade).mockResolvedValue(resposta);

    render(<AdminSistemaPage />);
    const user = userEvent.setup();

    await user.click(await screen.findByRole('button', { name: 'Aplicar correções' }));

    await waitFor(() => {
      expect(adminService.corrigirIntegridade).toHaveBeenCalledWith(false);
      expect(adminService.checkSystem).toHaveBeenCalledTimes(2); // carregamento inicial + recarga
    });
    expect(screen.getByText(/Correções aplicadas: 1 item\(ns\) corrigido\(s\)/)).toBeTruthy();
    expect(screen.getByText(/USUARIO_SEM_PAPEL_BASE: 1/)).toBeTruthy();
  });

  it('manutenção manual exibe o resumo dos jobs executados', async () => {
    autenticarComo('SYSADMIN');
    const resumo: ManutencaoCicloVidaResponse = {
      tipo: 'USUARIOS',
      executadaEm: '2026-12-30T12:07:00Z',
      itensProcessados: 3,
      resumo: { inativados: 1, purgados: 2 },
    };
    vi.mocked(adminService.executarManutencaoUsuarios).mockResolvedValue(resumo);

    render(<AdminSistemaPage />);
    const user = userEvent.setup();

    await user.click(await screen.findByRole('button', { name: 'Ciclo de vida de usuários' }));

    await waitFor(() => {
      expect(adminService.executarManutencaoUsuarios).toHaveBeenCalled();
    });
    expect(screen.getByText(/3 item\(ns\) processado\(s\)/)).toBeTruthy();
    expect(screen.getByText(/Inativados: 1/)).toBeTruthy();
    expect(screen.getByText(/Purgados: 2/)).toBeTruthy();
  });

  it('exibe erro da API quando o check falha', async () => {
    autenticarComo('SYSADMIN');
    vi.mocked(adminService.checkSystem).mockRejectedValue({
      isAxiosError: true,
      response: { status: 500, data: { detail: 'Falha interna' } },
    });

    render(<AdminSistemaPage />);

    expect(await screen.findByRole('alert')).toBeTruthy();
    expect(screen.getByText('Falha interna')).toBeTruthy();
  });
});