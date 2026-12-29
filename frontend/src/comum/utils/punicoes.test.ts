import { describe, expect, it } from 'vitest';
import type { PunicaoUsuarioResponse } from '../../usuario/tipos/usuario.types';
import {
  bloqueiosAtivos,
  formatarDataHoraPunicao,
  podeRevogarOuPerdoar,
  restricoesAtivas,
} from './punicoes';

function punicao(overrides: Partial<PunicaoUsuarioResponse> = {}): PunicaoUsuarioResponse {
  return {
    id: 'p1',
    tipoAlvo: 'USUARIO',
    alvoId: 'u1',
    tipo: 'ADVERTENCIA',
    restricao: null,
    motivo: 'Motivo',
    aplicadoPorId: 'a1',
    expiraEm: null,
    ativa: true,
    status: 'ATIVA',
    revogadaEm: null,
    revogadaPorId: null,
    motivoRevogacao: null,
    perdoadaEm: null,
    perdoadaPorId: null,
    motivoPerdao: null,
    criadoEm: '2026-12-29T12:00:00Z',
    ...overrides,
  };
}

describe('punicoes utils', () => {
  it('bloqueiosAtivos retorna apenas BLOQUEIO_* ativas', () => {
    const bloqueioTemporario = punicao({ id: 'b1', tipo: 'BLOQUEIO_TEMPORARIO' });
    const bloqueioPermanente = punicao({ id: 'b2', tipo: 'BLOQUEIO_PERMANENTE' });
    const bloqueioInativo = punicao({ id: 'b3', tipo: 'BLOQUEIO_PERMANENTE', ativa: false });
    const limitacao = punicao({ id: 'l1', tipo: 'LIMITACAO' });
    const advertencia = punicao({ id: 'a1', tipo: 'ADVERTENCIA' });

    expect(bloqueiosAtivos([bloqueioTemporario, bloqueioPermanente, bloqueioInativo, limitacao, advertencia]))
      .toEqual([bloqueioTemporario, bloqueioPermanente]);
  });

  it('restricoesAtivas coleta restricoes de LIMITACOES ativas', () => {
    const limitacao1 = punicao({ id: 'l1', tipo: 'LIMITACAO', restricao: 'ENVIAR_CONVITES' });
    const limitacao2 = punicao({ id: 'l2', tipo: 'LIMITACAO', restricao: 'EDITAR_DADOS_ORGANIZACAO' });
    const limitacaoInativa = punicao({ id: 'l3', tipo: 'LIMITACAO', restricao: 'CRIAR_ORGANIZACAO', ativa: false });
    const bloqueio = punicao({ id: 'b1', tipo: 'BLOQUEIO_PERMANENTE' });

    const restricoes = restricoesAtivas([limitacao1, limitacao2, limitacaoInativa, bloqueio]);

    expect(restricoes.has('ENVIAR_CONVITES')).toBe(true);
    expect(restricoes.has('EDITAR_DADOS_ORGANIZACAO')).toBe(true);
    expect(restricoes.has('CRIAR_ORGANIZACAO')).toBe(false);
    expect(restricoes.size).toBe(2);
  });

  it('podeRevogarOuPerdoar: advertência nunca; punição inativa nunca; demais ativas sim', () => {
    expect(podeRevogarOuPerdoar(punicao({ tipo: 'ADVERTENCIA' }))).toBe(false);
    expect(podeRevogarOuPerdoar(punicao({ tipo: 'LIMITACAO', ativa: false }))).toBe(false);
    expect(podeRevogarOuPerdoar(punicao({ tipo: 'ADVERTENCIA', ativa: false }))).toBe(false);
    expect(podeRevogarOuPerdoar(punicao({ tipo: 'LIMITACAO' }))).toBe(true);
    expect(podeRevogarOuPerdoar(punicao({ tipo: 'BLOQUEIO_TEMPORARIO' }))).toBe(true);
    expect(podeRevogarOuPerdoar(punicao({ tipo: 'BLOQUEIO_PERMANENTE' }))).toBe(true);
  });

  it('formatarDataHoraPunicao trata nulo e datas inválidas', () => {
    expect(formatarDataHoraPunicao(null)).toBe('-');
    expect(formatarDataHoraPunicao('data-invalida')).toBe('Data inválida');
    expect(formatarDataHoraPunicao('2026-12-29T12:00:00Z')).toBe(
      new Date('2026-12-29T12:00:00Z').toLocaleString('pt-BR')
    );
  });
});