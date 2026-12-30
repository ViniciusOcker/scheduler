import type { PapelGlobal, StatusUsuario } from '../../usuario/tipos/usuario.types';

/** Papeis globais na ordem de exibicao (UI administrativa). */
export const PAPEIS_GLOBAIS: PapelGlobal[] = ['USUARIO', 'OPERADOR', 'AUDITOR', 'SYSADMIN'];

/** Rotulos pt-BR dos papeis globais (evita expor o ENUM cru na interface). */
export const LABEL_PAPEL_GLOBAL: Record<PapelGlobal, string> = {
  USUARIO: 'Usuário padrão',
  OPERADOR: 'Operador',
  AUDITOR: 'Auditor',
  SYSADMIN: 'Administrador do sistema',
};

/** Rotulos pt-BR do status da conta (evita expor o ENUM cru na interface). */
export const LABEL_STATUS_USUARIO: Record<StatusUsuario, string> = {
  ATIVO: 'Ativo',
  INATIVO: 'Inativo',
  EXCLUIDO: 'Excluído',
};

export function formatarPapelGlobal(papel: PapelGlobal): string {
  return LABEL_PAPEL_GLOBAL[papel] ?? papel;
}

/** Alterna um papel numa lista (usado pelos grupos de checkbox do IAM admin). */
export function alternarPapel(
  papeis: PapelGlobal[],
  papel: PapelGlobal
): PapelGlobal[] {
  return papeis.includes(papel)
    ? papeis.filter((p) => p !== papel)
    : [...papeis, papel];
}