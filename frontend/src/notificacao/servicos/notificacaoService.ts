import { httpClient } from '../../comum/api/httpClient';
import type { MinhasNotificacoesResponse } from '../tipos/notificacao.types';

export const notificacaoService = {
  async listarMinhas(): Promise<MinhasNotificacoesResponse> {
    const { data } = await httpClient.get<MinhasNotificacoesResponse>(
      '/usuarios/me/notificacoes'
    );
    return data;
  },

  async marcarComoLida(notificacaoId: string): Promise<void> {
    await httpClient.patch(`/usuarios/me/notificacoes/${notificacaoId}/ler`);
  },

  async marcarTodasComoLidas(): Promise<void> {
    await httpClient.patch('/usuarios/me/notificacoes/ler-todas');
  },
};