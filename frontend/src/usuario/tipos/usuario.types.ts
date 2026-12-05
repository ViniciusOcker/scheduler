export type StatusUsuario = 'ATIVO' | 'INATIVO' | 'BLOQUEADO';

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
  admin: boolean;
  criadoEm: string;
  alteradoEm: string;
}