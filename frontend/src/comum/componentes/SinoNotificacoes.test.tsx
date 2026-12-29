import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { notificacaoService } from '../../notificacao/servicos/notificacaoService';
import type {
  MinhasNotificacoesResponse,
  NotificacaoResponse,
} from '../../notificacao/tipos/notificacao.types';
import { SinoNotificacoes } from './SinoNotificacoes';

vi.mock('../../notificacao/servicos/notificacaoService', () => ({
  notificacaoService: {
    listarMinhas: vi.fn(),
    marcarComoLida: vi.fn(),
    marcarTodasComoLidas: vi.fn(),
  },
}));

function resposta(overrides: Partial<MinhasNotificacoesResponse> = {}): MinhasNotificacoesResponse {
  return {
    naoLidas: 0,
    notificacoes: [],
    ...overrides,
  };
}

function notificacao(overrides: Partial<NotificacaoResponse> = {}): NotificacaoResponse {
  return {
    id: 'notif-1',
    tipo: 'PUNICAO_LIMITACAO',
    titulo: 'Limitação aplicada a sua conta',
    mensagem: 'Tipo: LIMITACAO. Motivo:spam.',
    referenciaId: 'punicao-1',
    lida: false,
    lidaEm: null,
    criadoEm: '2026-12-29T12:00:00Z',
    ...overrides,
  };
}

describe('SinoNotificacoes', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('exibe badge com a contagem de não lidas', async () => {
    vi.mocked(notificacaoService.listarMinhas).mockResolvedValue(
      resposta({ naoLidas: 3, notificacoes: [notificacao()] })
    );

    render(<SinoNotificacoes />);

    const botao = await screen.findByRole('button', { name: /Notificações, 3 não lidas/ });
    expect(botao.textContent).toContain('3');
  });

  it('não exibe badge quando não há não lidas', async () => {
    vi.mocked(notificacaoService.listarMinhas).mockResolvedValue(resposta());

    render(<SinoNotificacoes />);

    const botao = await screen.findByRole('button', { name: 'Notificações' });
    expect(botao.querySelector('.sino-notificacoes-badge')).toBeNull();
  });

  it('abre o painel, lista notificações e marca uma como lida ("Já li")', async () => {
    vi.mocked(notificacaoService.listarMinhas).mockResolvedValue(
      resposta({ naoLidas: 1, notificacoes: [notificacao()] })
    );
    vi.mocked(notificacaoService.marcarComoLida).mockResolvedValue(undefined);

    render(<SinoNotificacoes />);
    const user = userEvent.setup();

    await user.click(await screen.findByRole('button', { name: /Notificações, 1 não lidas/ }));
    expect(screen.getByRole('dialog', { name: 'Notificações' })).toBeTruthy();
    expect(screen.getByText('Limitação aplicada a sua conta')).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Marcar todas como lidas' })).toBeTruthy();

    await user.click(screen.getByRole('button', { name: 'Já li' }));

    await waitFor(() => {
      expect(notificacaoService.marcarComoLida).toHaveBeenCalledWith('notif-1');
    });
    // recarrega a lista após a ação
    await waitFor(() => {
      expect(notificacaoService.listarMinhas).toHaveBeenCalledTimes(2);
    });
  });

  it('"Marcar todas como lidas" zera a contagem após recarregar', async () => {
    vi.mocked(notificacaoService.listarMinhas)
      .mockResolvedValueOnce(resposta({ naoLidas: 2, notificacoes: [notificacao(), notificacao({ id: 'notif-2' })] }))
      .mockResolvedValue(resposta());
    vi.mocked(notificacaoService.marcarTodasComoLidas).mockResolvedValue(undefined);

    render(<SinoNotificacoes />);
    const user = userEvent.setup();

    await user.click(await screen.findByRole('button', { name: /Notificações, 2 não lidas/ }));
    await user.click(screen.getByRole('button', { name: 'Marcar todas como lidas' }));

    await waitFor(() => {
      expect(notificacaoService.marcarTodasComoLidas).toHaveBeenCalledOnce();
    });
    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Notificações' })).toBeTruthy();
    });
  });

  it('silencia erros da API sem quebrar a interface', async () => {
    vi.mocked(notificacaoService.listarMinhas).mockRejectedValue(new Error('offline'));

    render(<SinoNotificacoes />);

    const botao = await screen.findByRole('button', { name: 'Notificações' });
    expect(botao.querySelector('.sino-notificacoes-badge')).toBeNull();
  });
});