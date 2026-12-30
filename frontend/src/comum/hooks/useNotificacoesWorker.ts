import { useCallback, useState } from 'react';
import { notificacaoService } from '../../notificacao/servicos/notificacaoService';
import type { MinhasNotificacoesResponse } from '../../notificacao/tipos/notificacao.types';
import { useWorkerPolling } from './useWorkerPolling';
import { useAuth } from '../contextos/AuthContext';

/**
 * Worker de notificacoes: mantem `GET /usuarios/me/notificacoes` atualizado em
 * segundo plano (polling periodico + foco/visibilidade da aba) enquanto o
 * usuario estiver autenticado. O sino do header consome `naoLidas` para o badge
 * e `notificacoes` para o painel; `recarregar` e usado apos marcar leituras.
 * Falhas de rede sao silenciosas (mantem o ultimo estado conhecido).
 */
export function useNotificacoesWorker() {
  const { estaAutenticado } = useAuth();
  const [dados, setDados] = useState<MinhasNotificacoesResponse | null>(null);

  const carregar = useCallback(async () => {
    try {
      const resposta = await notificacaoService.listarMinhas();
      setDados(resposta);
    } catch {
      // silencioso: mantém o último estado conhecido
    }
  }, []);

  useWorkerPolling(carregar, estaAutenticado);

  return {
    notificacoes: dados?.notificacoes ?? [],
    naoLidas: dados?.naoLidas ?? 0,
    recarregar: carregar,
  };
}