import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { useAuth } from '../../comum/contextos/AuthContext';
import { usuarioService } from '../servicos/usuarioService';
import { PerfilPage } from './PerfilPage';

vi.mock('../../comum/contextos/AuthContext', () => ({
  useAuth: vi.fn(),
}));

vi.mock('../servicos/usuarioService', () => ({
  usuarioService: {
    atualizarMeuPerfil: vi.fn(),
  },
}));

const usuarioBase = {
  id: 'uuid-1',
  nome: 'Sofia',
  sobrenome: 'Fagundes',
  email: 'sofia.fagundes@exemplo.com',
  status: 'ATIVO' as const,
  papeisGlobais: ['USUARIO' as const],
  criadoEm: '2026-12-04T12:00:00Z',
  alteradoEm: '2026-12-04T12:00:00Z',
};

function montarAuth(overrides: Partial<ReturnType<typeof useAuth>> = {}) {
  return {
    usuario: usuarioBase,
    estaAutenticado: true,
    carregando: false,
    login: vi.fn(),
    logout: vi.fn(),
    atualizarUsuario: vi.fn(),
    ...overrides,
  } as ReturnType<typeof useAuth>;
}

describe('PerfilPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(useAuth).mockReturnValue(montarAuth());
  });

  it('deve renderizar dados do usuario autenticado com e-mail mascarado', () => {
    render(<PerfilPage />);

    // Nome/sobrenome em formularios pre-preenchidos para autoedicao
    expect((screen.getByLabelText('Nome') as HTMLInputElement).value).toBe('Sofia');
    expect((screen.getByLabelText('Sobrenome') as HTMLInputElement).value).toBe('Fagundes');
    // E-mail protegido por padrao: so os dois primeiros caracteres do local-part
    expect(screen.getByText('so***@exemplo.com')).toBeTruthy();
    expect(screen.queryByText('sofia.fagundes@exemplo.com')).toBeNull();
    expect(screen.getByText('Ativo')).toBeTruthy();
    expect(screen.getByText('Usuário padrão')).toBeTruthy();
  });

  it('botao de olho revela e oculta o e-mail real', async () => {
    const user = userEvent.setup();
    render(<PerfilPage />);

    const botao = screen.getByRole('button', { name: 'Mostrar e-mail' });
    await user.click(botao);
    expect(screen.getByText('sofia.fagundes@exemplo.com')).toBeTruthy();

    const ocultar = screen.getByRole('button', { name: 'Ocultar e-mail' });
    await user.click(ocultar);
    expect(screen.getByText('so***@exemplo.com')).toBeTruthy();
    expect(screen.queryByText('sofia.fagundes@exemplo.com')).toBeNull();
  });

  it('deve salvar nome/sobrenome, atualizar o contexto imediatamente e exibir sucesso', async () => {
    const user = userEvent.setup();
    const atualizarUsuario = vi.fn();
    vi.mocked(useAuth).mockReturnValue(montarAuth({ atualizarUsuario }));
    const atualizado = { ...usuarioBase, nome: 'Sofia Actual' };
    vi.mocked(usuarioService.atualizarMeuPerfil).mockResolvedValue(atualizado);

    render(<PerfilPage />);

    const botao = screen.getByRole('button', { name: 'Salvar alterações' }) as HTMLButtonElement;
    // Sem alteracoes pendentes, o botao comeca desabilitado
    expect(botao.disabled).toBe(true);

    await user.clear(screen.getByLabelText('Nome'));
    await user.type(screen.getByLabelText('Nome'), 'Sofia Actual');
    expect(botao.disabled).toBe(false);

    await user.click(botao);

    await waitFor(() => {
      expect(usuarioService.atualizarMeuPerfil).toHaveBeenCalledWith({
        nome: 'Sofia Actual',
        sobrenome: 'Fagundes',
      });
    });
    // Contexto atualizado na hora (header/saudacoes sem F5)
    expect(atualizarUsuario).toHaveBeenCalledWith(atualizado);
    const aviso = await screen.findByRole('status');
    expect(aviso.textContent).toContain('Perfil atualizado com sucesso.');
  });

  it('deve exibir erro da API quando o salvamento falhar', async () => {
    const user = userEvent.setup();
    vi.mocked(usuarioService.atualizarMeuPerfil).mockRejectedValue({
      isAxiosError: true,
      response: {
        status: 400,
        data: {
          title: 'Requisicao invalida',
          status: 400,
          erros: { nome: 'Nome e obrigatorio' },
        },
      },
    });

    render(<PerfilPage />);

    await user.clear(screen.getByLabelText('Nome'));
    await user.type(screen.getByLabelText('Nome'), 'X');
    await user.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    expect(await screen.findByRole('alert')).toBeTruthy();
    // Erro de campo vindo do ProblemDetail do backend
    expect(screen.getByText('Nome e obrigatorio')).toBeTruthy();
  });

  it('nao deve renderizar nada sem usuario autenticado', () => {
    vi.mocked(useAuth).mockReturnValue(montarAuth({ usuario: null, estaAutenticado: false }));

    const { container } = render(<PerfilPage />);

    expect(container.childElementCount).toBe(0);
  });
});