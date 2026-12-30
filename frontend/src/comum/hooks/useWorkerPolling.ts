import { useEffect, useRef } from 'react';

/**
 * Worker generico de polling em segundo plano: executa `tarefa` periodicamente
 * enquanto `ativo` for verdadeiro E a aba estiver visível
 * (`document.visibilityState === 'visible'`), atualiza imediatamente quando a
 * aba recupera o foco (`visibilitychange`/`focus`) e limpa timers e listeners
 * de forma limpa no unmount (ou quando `ativo` muda). Erros da tarefa sao
 * capturados para nunca propagar excecoes nao tratadas — o chamador decide
 * como falhar em silencio.
 */
export function useWorkerPolling(
  tarefa: () => Promise<void> | void,
  ativo: boolean,
  intervaloMs = 20_000
): void {
  // Mantem a referencia mais recente sem reiniciar o worker a cada render
  const tarefaRef = useRef(tarefa);
  tarefaRef.current = tarefa;

  useEffect(() => {
    if (!ativo) return;

    let intervalId: ReturnType<typeof setInterval> | null = null;

    const executar = () => {
      if (document.visibilityState === 'visible') {
        void Promise.resolve(tarefaRef.current()).catch(() => {
          // Falha transiente de rede: o chamador mantem o ultimo estado conhecido
        });
      }
    };

    const iniciarIntervalo = () => {
      if (intervalId === null) {
        intervalId = setInterval(executar, intervaloMs);
      }
    };

    const pararIntervalo = () => {
      if (intervalId !== null) {
        clearInterval(intervalId);
        intervalId = null;
      }
    };

    const aoMudarVisibilidade = () => {
      if (document.visibilityState === 'visible') {
        executar();
        iniciarIntervalo();
      } else {
        pararIntervalo();
      }
    };

    const aoObterFoco = () => executar();

    document.addEventListener('visibilitychange', aoMudarVisibilidade);
    window.addEventListener('focus', aoObterFoco);

    // Atualizacao imediata na montagem (quando a aba esta visível) + polling
    executar();
    iniciarIntervalo();

    return () => {
      pararIntervalo();
      document.removeEventListener('visibilitychange', aoMudarVisibilidade);
      window.removeEventListener('focus', aoObterFoco);
    };
  }, [ativo, intervaloMs]);
}