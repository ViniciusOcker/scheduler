import { httpClient } from '../../comum/api/httpClient';
import type {
  LoginRequest,
  PerfilUsuario,
  RegistrarUsuarioRequest,
  TokenResponse,
  PunicaoUsuarioResponse,
} from '../tipos/usuario.types';

export const usuarioService = {
  async registrar(dados: RegistrarUsuarioRequest): Promise<PerfilUsuario> {
    const { data } = await httpClient.post<PerfilUsuario>('/auth/registrar', dados);
    return data;
  },

  async login(dados: LoginRequest): Promise<TokenResponse> {
    const { data } = await httpClient.post<TokenResponse>('/auth/login', dados);
    return data;
  },

  async buscarMeuPerfil(): Promise<PerfilUsuario> {
    const { data } = await httpClient.get<PerfilUsuario>('/usuarios/me');
    return data;
  },

  async buscarMinhasPunicoes(): Promise<PunicaoUsuarioResponse[]> {
    const { data } = await httpClient.get<PunicaoUsuarioResponse[]>('/usuarios/me/punicoes');
    return data;
  },
};