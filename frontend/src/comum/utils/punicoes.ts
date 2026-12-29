import type {
  PunicaoUsuarioResponse,
  RestricaoFuncional,
  StatusPunicao,
  TipoPunicao,
} from '../../usuario/tipos/usuario.types';

export const LABEL_TIPO_PUNICAO: Record<TipoPunicao, string> = {
  ADVERTENCIA: 'Advertência',
  LIMITACAO: 'Limitação',
  BLOQUEIO_TEMPORARIO: 'Bloqueio temporário',
  BLOQUEIO_PERMANENTE: 'Bloqueio permanente',
};

export const LABEL_RESTRICAO_FUNCIONAL: Record<RestricaoFuncional, string> = {
  CRIAR_ORGANIZACAO: 'Criar organizações',
  ACEITAR_CONVITES: 'Aceitar convites',
  ENVIAR_CONVITES: 'Enviar convites',
  EDITAR_DADOS_ORGANIZACAO: 'Editar dados da organização',
  CRIAR_NOVOS_AGENDAMENTOS: 'Criar novos agendamentos',
};

export const LABEL_STATUS_PUNICAO: Record<StatusPunicao, string> = {
  ATIVA: 'Ativa',
  PERDOADA: 'Perdoada',
  REVOGADA: 'Revogada',
};

export function formatarDataHoraPunicao(iso: string | null): string {
  if (!iso) return '-';
  const data = new Date(iso);
  if (Number.isNaN(data.getTime())) return 'Data inválida';
  return data.toLocaleString('pt-BR');
}

/** Bloqueios (temporário/permanente) com efeito ativo no alvo. */
export function bloqueiosAtivos(
  punicoes: PunicaoUsuarioResponse[]
): PunicaoUsuarioResponse[] {
  return punicoes.filter(
    (punicao) =>
      punicao.ativa &&
      (punicao.tipo === 'BLOQUEIO_TEMPORARIO' ||
        punicao.tipo === 'BLOQUEIO_PERMANENTE')
  );
}

/** Limitações ativas: restrições funcionais em vigor no alvo. */
export function restricoesAtivas(
  punicoes: PunicaoUsuarioResponse[]
): Set<RestricaoFuncional> {
  const restricoes = new Set<RestricaoFuncional>();
  for (const punicao of punicoes) {
    if (punicao.ativa && punicao.tipo === 'LIMITACAO' && punicao.restricao) {
      restricoes.add(punicao.restricao);
    }
  }
  return restricoes;
}

/** Punições que podem (ou não) receber revogação/perdão via admin. */
export function podeRevogarOuPerdoar(punicao: PunicaoUsuarioResponse): boolean {
  // Advertência não possui revogação nem perdão; apenas punições ativas.
  return punicao.ativa && punicao.tipo !== 'ADVERTENCIA';
}