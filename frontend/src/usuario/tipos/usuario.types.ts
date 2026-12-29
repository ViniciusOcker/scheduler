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
  revogadaEm: string | null;
  revogadaPorId: string | null;
  motivoRevogacao: string | null;
  criadoEm: string;
}

export interface UsuarioResumoResponse {
  id: string;
  nome: string;
  sobrenome: string;
  email: string;
}