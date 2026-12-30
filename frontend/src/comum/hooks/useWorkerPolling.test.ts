import { act, fireEvent, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useWorkerPolling } from './useWorkerPolling';

function definirVisibilidade(valor: string) {
  Object.defineProperty(document, 'visibilityState', {
    value: valor,
    configurable: true,
  });
}

describe('useWorkerPolling', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });

  afterEach(() => {
    vi.useRealTimers();
    // remove o shadow da propriedade definida nos testes de visibilidade
    delete (document as { visibilityState?: string }).visibilityState;
  });

  it('executa a tarefa imediatamente na montagem e a cada intervalo', () => {
    const tarefa = vi.fn().mockResolvedValue(undefined);
    renderHook(() => useWorkerPolling(tarefa, true, 20_000));

    expect(tarefa).toHaveBeenCalledTimes(1);

    vi.advanceTimersByTime(20_000);
    expect(tarefa).toHaveBeenCalledTimes(2);

    vi.advanceTimersByTime(40_000);
    expect(tarefa).toHaveBeenCalledTimes(4);
  });

  it('nao executa nada quando inativo (logout/desautenticado)', () => {
    const tarefa = vi.fn().mockResolvedValue(undefined);
    renderHook(() => useWorkerPolling(tarefa, false, 20_000));

    vi.advanceTimersByTime(120_000);
    fireEvent(window, new Event('focus'));
    expect(tarefa).not.toHaveBeenCalled();
  });

  it('atualiza imediatamente ao recuperar o foco da janela', () => {
    const tarefa = vi.fn().mockResolvedValue(undefined);
    renderHook(() => useWorkerPolling(tarefa, true, 20_000));

    expect(tarefa).toHaveBeenCalledTimes(1);

    fireEvent(window, new Event('focus'));
    expect(tarefa).toHaveBeenCalledTimes(2);
  });

  it('pausa o intervalo com a aba oculta, executa ao voltar e retoma o polling', () => {
    const tarefa = vi.fn().mockResolvedValue(undefined);
    renderHook(() => useWorkerPolling(tarefa, true, 20_000));

    expect(tarefa).toHaveBeenCalledTimes(1);

    definirVisibilidade('hidden');
    fireEvent(document, new Event('visibilitychange'));
    vi.advanceTimersByTime(120_000);
    expect(tarefa).toHaveBeenCalledTimes(1); // pausado enquanto oculta

    definirVisibilidade('visible');
    fireEvent(document, new Event('visibilitychange'));
    expect(tarefa).toHaveBeenCalledTimes(2); // execucao imediata ao voltar

    vi.advanceTimersByTime(20_000);
    expect(tarefa).toHaveBeenCalledTimes(3); // polling retomado
  });

  it('limpa timers e listeners no unmount', () => {
    const tarefa = vi.fn().mockResolvedValue(undefined);
    const { unmount } = renderHook(() => useWorkerPolling(tarefa, true, 20_000));

    unmount();

    vi.advanceTimersByTime(120_000);
    fireEvent(window, new Event('focus'));
    definirVisibilidade('visible');
    fireEvent(document, new Event('visibilitychange'));

    expect(tarefa).toHaveBeenCalledTimes(1); // apenas a chamada da montagem
  });

  it('engole erros da tarefa sem propagar excecoes nao tratadas', async () => {
    const tarefa = vi.fn().mockRejectedValue(new Error('offline'));
    renderHook(() => useWorkerPolling(tarefa, true, 20_000));

    await act(async () => {
      await vi.advanceTimersByTimeAsync(40_000);
    });

    expect(tarefa).toHaveBeenCalledTimes(3); // montagem + 2 ticks, sem crash
  });
});