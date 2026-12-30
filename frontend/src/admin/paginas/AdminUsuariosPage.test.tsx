import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { useAuth } from '../../comum/contextos/AuthContext';
import { adminService } from '../servicos/adminService';
import type { AdminUsuarioResponse } from '../tipos/admin.types';
import { AdminUsuariosPage } from './AdminUsuariosPage';

vi.mock('../../comum/contextos/AuthContext', () => ({
  useAuth: vi.fn(),
}));

vi.mock('../servicos/adminService', () => ({
  adminService: {
    listarUsuarios: vi.fn(),
    criarUsuario: vi.fn(),
    atualizarUsuario: vi.fn(),
    gerenciarPapeisUsuario: vi.fn(),
  },
}));

const usuarioExemplo: AdminUsuarioResponse = {
  id: 'u1',
  nome: 'Maria',
  sobrenome: 'Silva',
  email: 'maria@exemplo.com',
  status: 'ATIVO',
  papeisGlobais: ['USUARIO'],
  criadoEm: '2026-01-01T00:00:00Z',
  alteradoEm: '2026-01-01T00:00:00Z',
};

function paginaCom(usuario: AdminUsuarioResponse) {
  return {
    content: [usuario],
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
      <AdminUsuariosPage />
    </MemoryRouter>
  );
}

describe('AdminUsuariosPage (IAM embutido)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(adminService.listarUsuarios).mockResolvedValue(paginaCom(usuarioExemplo));
  });

  it('SYSADMIN ve acao de criacao, edicao e papeis; cria usuario com papeis iniciais', async () => {
    autenticarComo('SYSADMIN');
    vi.mocked(adminService.criarUsuario).mockResolvedValue({
      ...usuarioExemplo,
      id: 'u2',
      email: 'novo@exemplo.com',
    });

    renderizarPagina();
    const user = userEvent.setup();

    expect(await screen.findByRole('button', { name: 'Novo usuário' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Editar' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Papéis' })).toBeTruthy();
    // E-mail protegido por padrao na listagem (dois primeiros caracteres)
    expect(screen.getByText('ma***@exemplo.com')).toBeTruthy();

    await user.click(screen.getByRole('button', { name: 'Novo usuário' }));
    const modal = await screen.findByRole('dialog', { name: 'Criar usuário' });

    await user.type(screen.getByLabelText('Nome'), 'Novo');
    await user.type(screen.getByLabelText('Sobrenome'), 'Usuario');
    await user.type(screen.getByLabelText('E-mail'), 'novo@exemplo.com');
    await user.type(screen.getByLabelText(/Senha inicial/), 'SenhaForte123');
    await user.click(screen.getByRole('checkbox', { name: /Operador/ }));

    await user.click(screen.getByRole('button', { name: 'Criar usuário' }));

    await waitFor(() => {
      expect(adminService.criarUsuario).toHaveBeenCalledWith({
        nome: 'Novo',
        sobrenome: 'Usuario',
        email: 'novo@exemplo.com',
        senha: 'SenhaForte123',
        papeis: ['OPERADOR'],
      });
    });
    expect(await screen.findByText('Usuário criado com sucesso.')).toBeTruthy();
    expect(modal).toBeTruthy();
  });

  it('criacao sem papeis administrativos envia papeis nulos', async () => {
    autenticarComo('OPERADOR');
    vi.mocked(adminService.criarUsuario).mockResolvedValue(usuarioExemplo);

    renderizarPagina();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('button', { name: 'Novo usuário' }));
    await user.type(screen.getByLabelText('Nome'), 'Novo');
    await user.type(screen.getByLabelText('Sobrenome'), 'Usuario');
    await user.type(screen.getByLabelText('E-mail'), 'novo@exemplo.com');
    await user.type(screen.getByLabelText(/Senha inicial/), 'SenhaForte123');
    await user.click(screen.getByRole('button', { name: 'Criar usuário' }));

    await waitFor(() => {
      expect(adminService.criarUsuario).toHaveBeenCalledWith(
        expect.objectContaining({ papeis: null })
      );
    });
  });

  it('edicao pre-preenchida envia apenas nome/sobrenome', async () => {
    autenticarComo('OPERADOR');
    vi.mocked(adminService.atualizarUsuario).mockResolvedValue(usuarioExemplo);

    renderizarPagina();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('button', { name: 'Editar' }));
    const campoNome = screen.getByLabelText('Nome');
    expect((campoNome as HTMLInputElement).value).toBe('Maria');

    await user.clear(campoNome);
    await user.type(campoNome, 'Maria Nova');
    await user.click(screen.getByRole('button', { name: 'Salvar' }));

    await waitFor(() => {
      expect(adminService.atualizarUsuario).toHaveBeenCalledWith('u1', {
        nome: 'Maria Nova',
        sobrenome: 'Silva',
      });
    });
  });

  it('modal de papeis pre-marca os papeis atuais e envia o novo conjunto com USUARIO', async () => {
    autenticarComo('SYSADMIN');
    vi.mocked(adminService.gerenciarPapeisUsuario).mockResolvedValue(usuarioExemplo);

    renderizarPagina();
    const user = userEvent.setup();

    await user.click(await screen.findByRole('button', { name: 'Papéis' }));
    const dialog = await screen.findByRole('dialog', { name: 'Gerenciar papéis globais' });

    // Papel base USUARIO vem marcado e os demais desmarcados
    const checkboxes = dialog.querySelectorAll('input[type="checkbox"]');
    expect(checkboxes).toHaveLength(4);
    expect((checkboxes[0] as HTMLInputElement).checked).toBe(true); // USUARIO
    expect((checkboxes[1] as HTMLInputElement).checked).toBe(false); // OPERADOR

    await user.click(screen.getByRole('checkbox', { name: /Auditor/ }));
    await user.click(screen.getByRole('button', { name: 'Salvar papéis' }));

    await waitFor(() => {
      expect(adminService.gerenciarPapeisUsuario).toHaveBeenCalledWith('u1', {
        papeis: ['USUARIO', 'AUDITOR'],
      });
    });
  });

  it('AUDITOR nao ve acoes de criacao, edicao nem papeis', async () => {
    autenticarComo('AUDITOR');

    renderizarPagina();

    expect(await screen.findByText(/Maria Silva/)).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Novo usuário' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Editar' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Papéis' })).toBeNull();
  });
});