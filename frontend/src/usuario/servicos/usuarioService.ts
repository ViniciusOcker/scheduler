import { httpClient } from '../../comum/api/httpClient';
import type {
  AtualizarMeuPerfilRequest,
  LoginRequest,
  HistoricoPunicoesResponse,
  PerfilUsuario,
  RegistrarUsuarioRequest,
  TokenResponse,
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

  /** Autoedicao do perfil proprio: apenas nome/sobrenome (PATCH /usuarios/me). */
  async atualizarMeuPerfil(dados: AtualizarMeuPerfilRequest): Promise<PerfilUsuario> {
    const { data } = await httpClient.patch<PerfilUsuario>('/usuarios/me', dados);
    return data;
  },

  /** Historico de punicoes do usuario autenticado + contagem de strikes. */
  async buscarMinhasPunicoes(): Promise<HistoricoPunicoesResponse> {
    const { data } = await httpClient.get<HistoricoPunicoesResponse>('/usuarios/me/punicoes');
    return data;
  },
};