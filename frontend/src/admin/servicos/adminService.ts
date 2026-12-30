import { httpClient } from '../../comum/api/httpClient';
import type { PageResponse } from '../../comum/api/paginacao.types';
import type {
  AdminUsuarioResponse,
  AplicarPunicaoRequest,
  AtualizarUsuarioRequest,
  CriarUsuarioRequest,
  FiltrosAdminUsuarios,
  GerenciarPapeisRequest,
  PerdoarPunicaoRequest,
  PunicaoResponse,
  RenomearOrganizacaoAdminRequest,
  RevogarPunicaoRequest,
  TipoAlvoPunicao,
  FiltrosAdminOrganizacoes,
  AdminOrganizacaoResponse,
  CheckSystemResponse,
  IntegridadeCorrecaoResponse,
  ManutencaoCicloVidaResponse
} from '../tipos/admin.types';

export const adminService = {
  async listarUsuarios(
    filtros: FiltrosAdminUsuarios = {}
  ): Promise<PageResponse<AdminUsuarioResponse>> {
    const params = new URLSearchParams();
    if (filtros.termo?.trim()) params.append('termo', filtros.termo.trim());
    if (filtros.status) params.append('status', filtros.status);
    if (filtros.papel) params.append('papel', filtros.papel);
    params.append('page', String(filtros.page ?? 0));
    params.append('size', String(filtros.size ?? 20));
    params.append('sort', filtros.sort ?? 'nome');

    const { data } = await httpClient.get<PageResponse<AdminUsuarioResponse>>(
      `/admin/usuarios?${params.toString()}`
    );
    return data;
  },

  // --- IAM administrativo embutido (temporario — ver ADR/docs) ---

  async criarUsuario(payload: CriarUsuarioRequest): Promise<AdminUsuarioResponse> {
    const { data } = await httpClient.post<AdminUsuarioResponse>('/admin/usuarios', payload);
    return data;
  },

  async atualizarUsuario(usuarioId: string, payload: AtualizarUsuarioRequest): Promise<AdminUsuarioResponse> {
    const { data } = await httpClient.patch<AdminUsuarioResponse>(
      `/admin/usuarios/${usuarioId}`,
      payload
    );
    return data;
  },

  async gerenciarPapeisUsuario(usuarioId: string, payload: GerenciarPapeisRequest): Promise<AdminUsuarioResponse> {
    const { data } = await httpClient.patch<AdminUsuarioResponse>(
      `/admin/usuarios/${usuarioId}/papeis`,
      payload
    );
    return data;
  },

  async listarHistoricoPunicoes(
    tipoAlvo: TipoAlvoPunicao,
    alvoId: string
  ): Promise<PunicaoResponse[]> {
    const params = new URLSearchParams({ tipoAlvo, alvoId });
    const { data } = await httpClient.get<PunicaoResponse[]>(
      `/admin/punicoes?${params.toString()}`
    );
    return data;
  },

  async aplicarPunicao(
    payload: AplicarPunicaoRequest
  ): Promise<PunicaoResponse> {
    const { data } = await httpClient.post<PunicaoResponse>(
      '/admin/punicoes',
      payload
    );
    return data;
  },

  async revogarPunicao(
    punicaoId: string,
    payload: RevogarPunicaoRequest
  ): Promise<PunicaoResponse> {
    const { data } = await httpClient.post<PunicaoResponse>(
      `/admin/punicoes/${punicaoId}/revogar`,
      payload
    );
    return data;
  },

  async perdoarPunicao(
    punicaoId: string,
    payload: PerdoarPunicaoRequest
  ): Promise<PunicaoResponse> {
    const { data } = await httpClient.post<PunicaoResponse>(
      `/admin/punicoes/${punicaoId}/perdoar`,
      payload
    );
    return data;
  },

  async listarOrganizacoes(
    filtros: FiltrosAdminOrganizacoes = {}
  ): Promise<PageResponse<AdminOrganizacaoResponse>> {
    const params = new URLSearchParams();
    if (filtros.nome?.trim()) params.append('nome', filtros.nome.trim());
    if (filtros.status) params.append('status', filtros.status);
    params.append('page', String(filtros.page ?? 0));
    params.append('size', String(filtros.size ?? 20));
    params.append('sort', filtros.sort ?? 'nome');

    const { data } = await httpClient.get<PageResponse<AdminOrganizacaoResponse>>(
      `/admin/organizacoes?${params.toString()}`
    );
    return data;
  },

  async restaurarOrganizacao(
    organizacaoId: string
  ): Promise<AdminOrganizacaoResponse> {
    const { data } = await httpClient.post<AdminOrganizacaoResponse>(
      `/admin/organizacoes/${organizacaoId}/restaurar`
    );
    return data;
  },

  async renomearOrganizacao(
    organizacaoId: string,
    payload: RenomearOrganizacaoAdminRequest
  ): Promise<AdminOrganizacaoResponse> {
    const { data } = await httpClient.patch<AdminOrganizacaoResponse>(
      `/admin/organizacoes/${organizacaoId}`,
      payload
    );
    return data;
  },

  async checkSystem(): Promise<CheckSystemResponse> {
    const { data } = await httpClient.get<CheckSystemResponse>(
      '/admin/sistema/check'
    );
    return data;
  },

  /**
   * Verifica a integridade e aplica as correções seguras. `dryRun = true`
   * (padrão do backend quando o corpo é omitido) apenas diagnostica.
   */
  async corrigirIntegridade(dryRun: boolean): Promise<IntegridadeCorrecaoResponse> {
    const { data } = await httpClient.post<IntegridadeCorrecaoResponse>(
      '/admin/sistema/integridade/corrigir',
      { dryRun }
    );
    return data;
  },

  /** Executa manualmente os jobs de ciclo de vida de usuários (SYSADMIN). */
  async executarManutencaoUsuarios(): Promise<ManutencaoCicloVidaResponse> {
    const { data } = await httpClient.post<ManutencaoCicloVidaResponse>(
      '/admin/sistema/manutencao/usuarios'
    );
    return data;
  },

  /** Executa manualmente os jobs de ciclo de vida de organizações (SYSADMIN). */
  async executarManutencaoOrganizacoes(): Promise<ManutencaoCicloVidaResponse> {
    const { data } = await httpClient.post<ManutencaoCicloVidaResponse>(
      '/admin/sistema/manutencao/organizacoes'
    );
    return data;
  },
};