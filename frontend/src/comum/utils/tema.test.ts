import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import {
  CHAVE_TEMA,
  aplicarTema,
  obterTema,
  salvarTema,
} from './tema';

describe('tema', () => {
  beforeEach(() => {
    localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
  });

  afterEach(() => {
    document.documentElement.removeAttribute('data-theme');
  });

  it('obterTema retorna "sistema" como padrao (sem preferencia salva)', () => {
    expect(obterTema()).toBe('sistema');
  });

  it('obterTema retorna a preferencia salva e ignora valores invalidos', () => {
    localStorage.setItem(CHAVE_TEMA, 'escuro');
    expect(obterTema()).toBe('escuro');

    localStorage.setItem(CHAVE_TEMA, 'rosa');
    expect(obterTema()).toBe('sistema');
  });

  it('salvarTema persiste a preferencia e aplicarTema define data-theme no <html>', () => {
    salvarTema('claro');
    expect(localStorage.getItem(CHAVE_TEMA)).toBe('claro');

    aplicarTema('claro');
    expect(document.documentElement.getAttribute('data-theme')).toBe('claro');

    aplicarTema('escuro');
    expect(document.documentElement.getAttribute('data-theme')).toBe('escuro');
  });
});