import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { InternalAxiosRequestConfig } from 'axios';
import { AxiosHeaders } from 'axios';
import { httpClient, sessaoStorage } from './httpClient';

describe('sessaoStorage e httpClient', () => {
  beforeEach(() => {
    localStorage.clear();
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-12-04T12:00:00Z'));
  });

  afterEach(() => {
    vi.useRealTimers();
    localStorage.clear();
  });

  it('deve salvar e recuperar token valido dentro da janela de expiracao', () => {
    sessaoStorage.salvar('jwt.valido', 3600);

    expect(sessaoStorage.obterToken()).toBe('jwt.valido');
  });

  it('deve limpar e retornar null quando o token estiver expirado', () => {
    sessaoStorage.salvar('jwt.expirado', 3600);

    // Avanca 1 hora + 1 segundo
    vi.advanceTimersByTime(3601 * 1000);

    expect(sessaoStorage.obterToken()).toBeNull();
    expect(localStorage.getItem('scheduler.auth.token')).toBeNull();
  });

  it('deve limpar explicitamente token e expiracao no logout', () => {
    sessaoStorage.salvar('jwt.valido', 3600);
    sessaoStorage.limpar();

    expect(sessaoStorage.obterToken()).toBeNull();
  });

  it('deve injetar header Authorization Bearer via interceptor quando houver token ativo', async () => {
    sessaoStorage.salvar('jwt.interceptor', 3600);

    const handlers = (httpClient.interceptors.request as unknown as {
      handlers: Array<{ fulfilled: (cfg: InternalAxiosRequestConfig) => InternalAxiosRequestConfig }>;
    }).handlers;

    const configInicial: InternalAxiosRequestConfig = {
      headers: new AxiosHeaders(),
    };

    const configProcessada = handlers[0].fulfilled(configInicial);

    expect(configProcessada.headers.Authorization).toBe('Bearer jwt.interceptor');
  });
});