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

export interface UsuarioResumoResponse {
  id: string;
  nome: string;
  sobrenome: string;
  email: string;
}