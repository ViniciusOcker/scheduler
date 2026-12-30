export type StatusUsuario = 'ATIVO' | 'INATIVO' | 'EXCLUIDO';

export type PapelGlobal = 'USUARIO' | 'OPERADOR' | 'AUDITOR' | 'SYSADMIN';

export interface RegistrarUsuarioRequest {
  nome: string;
  sobrenome: string;
  email: string;
  senha: string;
}

export interface LoginRequest {
  email: string;
  senha: string;
}

/** Autoedicao do perfil (PATCH /usuarios/me): apenas nome/sobrenome. */
export interface AtualizarMeuPerfilRequest {
  nome: string;
  sobrenome: string;
}

export interface TokenResponse {
  token: string;
  tipo: string;
  expiraEmSegundos: number;
}

export interface PerfilUsuario {
  id: string;
  nome: string;
  sobrenome: string;
  email: string;
  status: StatusUsuario;
  papeisGlobais: PapelGlobal[];
  criadoEm: string;
  alteradoEm: string;
}

export type TipoPunicao =
  | 'ADVERTENCIA'
  | 'LIMITACAO'
  | 'BLOQUEIO_TEMPORARIO'
  | 'BLOQUEIO_PERMANENTE';

export type TipoAlvoPunicao = 'USUARIO' | 'ORGANIZACAO';

export type RestricaoFuncional =
  | 'CRIAR_ORGANIZACAO'
  | 'ACEITAR_CONVITES'
  | 'ENVIAR_CONVITES'
  | 'EDITAR_DADOS_ORGANIZACAO'
  | 'CRIAR_NOVOS_AGENDAMENTOS';

export type StatusPunicao = 'ATIVA' | 'PERDOADA' | 'REVOGADA';

export interface PunicaoUsuarioResponse {
  id: string;
  tipoAlvo: TipoAlvoPunicao;
  alvoId: string;
  tipo: TipoPunicao;
  restricao: RestricaoFuncional | null;
  motivo: string;
  aplicadoPorId: string;
  expiraEm: string | null;
  ativa: boolean;
  status: StatusPunicao;
  revogadaEm: string | null;
  revogadaPorId: string | null;
  motivoRevogacao: string | null;
  perdoadaEm: string | null;
  perdoadaPorId: string | null;
  motivoPerdao: string | null;
  criadoEm: string;
}

/**
 * Historico de punicoes de um alvo (usuario ou organizacao) + contagem de strikes:
 * punicoes LIMITACAO/BLOQUEIO_* nao revogadas contam como strike; perdoadas continuam
 * contando; advertencias e punicoes revogadas nao contam.
 */
export interface HistoricoPunicoesResponse {
  strikes: number;
  punicoes: PunicaoUsuarioResponse[];
}

export interface UsuarioResumoResponse {
  id: string;
  nome: string;
  sobrenome: string;
  email: string;
}