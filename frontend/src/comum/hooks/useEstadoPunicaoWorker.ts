import { useCallback, useMemo, useState } from 'react';
import { usuarioService } from '../../usuario/servicos/usuarioService';
import type {
  HistoricoPunicoesResponse,
  PunicaoUsuarioResponse,
} from '../../usuario/tipos/usuario.types';
import { bloqueiosAtivos } from '../utils/punicoes';
import { useWorkerPolling } from './useWorkerPolling';
import { useAuth } from '../contextos/AuthContext';

/**
 * Worker de estado de punicao: mantem `GET /usuarios/me/punicoes` atualizado em
 * segundo plano (polling periodico + foco/visibilidade da aba) enquanto o
 * usuario estiver autenticado. Deriva `bloqueioAtivo` (BLOQUEIO_TEMPORARIO/
 * BLOQUEIO_PERMANENTE ativos -> tela exclusiva de conta bloqueada) e
 * `limitacoesAtivas` (banner de LIMITACAO no topo), sem exigir F5. Falhas de
 * rede sao silenciosas (mantem o ultimo estado conhecido).
 */
export function useEstadoPunicaoWorker() {
  const { estaAutenticado } = useAuth();
  const [historico, setHistorico] = useState<HistoricoPunicoesResponse | null>(null);

  const carregar = useCallback(async () => {
    try {
      const resposta = await usuarioService.buscarMinhasPunicoes();
      setHistorico(resposta);
    } catch {
      // silencioso: nao bloqueia a navegacao
    }
  }, []);

  useWorkerPolling(carregar, estaAutenticado);

  const punicoesAtivas = useMemo(
    () => (historico?.punicoes ?? []).filter((punicao: PunicaoUsuarioResponse) => punicao.ativa),
    [historico]
  );

  const bloqueioAtivo = useMemo<PunicaoUsuarioResponse | null>(
    () => bloqueiosAtivos(punicoesAtivas)[0] ?? null,
    [punicoesAtivas]
  );

  const limitacoesAtivas = useMemo(
    () => punicoesAtivas.filter((punicao) => punicao.tipo === 'LIMITACAO'),
    [punicoesAtivas]
  );

  return {
    historico,
    bloqueioAtivo,
    limitacoesAtivas,
    recarregar: carregar,
  };
}