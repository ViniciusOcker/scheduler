import { httpClient } from '../../comum/api/httpClient';
import type { PageResponse } from '../../comum/api/paginacao.types';
import type { HistoricoPunicoesResponse } from '../../usuario/tipos/usuario.types';
import type {
  ConviteResponse,
  CriarOrganizacaoRequest,
  FiltrosMinhasOrganizacoes,
  MinhaOrganizacaoResponse,
  OrganizacaoResponse,
  FiltrosConvitesOrganizacao,
  MembroOrganizacaoResponse,
  FiltrosMembrosOrganizacao,
  AtualizarPapelMembroRequest,
  CriarConviteRequest,
  AuditoriaOrganizacaoResponse,
  OrganizacaoDetalheResponse,
  AlterarNomeOrganizacaoRequest,
  TransferirPosseRequest,
  ConfirmarSenhaRequest
} from '../tipos/organizacao.types';

export const organizacaoService = {
  async listarMinhas(
    filtros: FiltrosMinhasOrganizacoes = {}
  ): Promise<PageResponse<MinhaOrganizacaoResponse>> {
    const params = new URLSearchParams();
    if (filtros.nome?.trim()) params.append('nome', filtros.nome.trim());
    if (filtros.papel) params.append('papel', filtros.papel);
    params.append('page', String(filtros.page ?? 0));
    params.append('size', String(filtros.size ?? 10));

    const { data } = await httpClient.get<PageResponse<MinhaOrganizacaoResponse>>(
      `/organizacoes/minhas?${params.toString()}`
    );
    return data;
  },

  async criar(payload: CriarOrganizacaoRequest): Promise<OrganizacaoResponse> {
    const { data } = await httpClient.post<OrganizacaoResponse>('/organizacoes', payload);
    return data;
  },

  async listarMeusConvites(): Promise<ConviteResponse[]> {
    const { data } = await httpClient.get<ConviteResponse[]>('/convites/me');
    return data;
  },

  async aceitarConvite(conviteId: string): Promise<void> {
    await httpClient.post(`/convites/${conviteId}/aceitar`);
  },

  async recusarConvite(conviteId: string): Promise<void> {
    await httpClient.post(`/convites/${conviteId}/recusar`);
  },

  async buscarPorId(organizacaoId: string): Promise<OrganizacaoDetalheResponse> {
    const { data } = await httpClient.get<OrganizacaoDetalheResponse>(
      `/organizacoes/${organizacaoId}`
    );
    return data;
  },

  async listarMembros(
    organizacaoId: string,
    filtros: FiltrosMembrosOrganizacao = {}
  ): Promise<PageResponse<MembroOrganizacaoResponse>> {
    const params = new URLSearchParams();
    if (filtros.termo?.trim()) params.append('termo', filtros.termo.trim());
    if (filtros.papel) params.append('papel', filtros.papel);
    params.append('page', String(filtros.page ?? 0));
    params.append('size', String(filtros.size ?? 10));

    const { data } = await httpClient.get<PageResponse<MembroOrganizacaoResponse>>(
      `/organizacoes/${organizacaoId}/membros?${params.toString()}`
    );
    return data;
  },

  async atualizarPapelMembro(
    organizacaoId: string,
    membroId: string,
    payload: AtualizarPapelMembroRequest
  ): Promise<MembroOrganizacaoResponse> {
    const { data } = await httpClient.patch<MembroOrganizacaoResponse>(
      `/organizacoes/${organizacaoId}/membros/${membroId}/papel`,
      payload
    );
    return data;
  },

  async removerMembro(organizacaoId: string, membroId: string): Promise<void> {
    await httpClient.delete(`/organizacoes/${organizacaoId}/membros/${membroId}`);
  },

  async listarConvitesDaOrganizacao(
    organizacaoId: string,
    filtros: FiltrosConvitesOrganizacao = {}
  ): Promise<PageResponse<ConviteResponse>> {
    const params = new URLSearchParams();
    if (filtros.status) params.append('status', filtros.status);
    params.append('page', String(filtros.page ?? 0));
    params.append('size', String(filtros.size ?? 10));

    const { data } = await httpClient.get<PageResponse<ConviteResponse>>(
      `/organizacoes/${organizacaoId}/convites?${params.toString()}`
    );
    return data;
  },

  async criarConvite(
    organizacaoId: string,
    payload: CriarConviteRequest
  ): Promise<ConviteResponse> {
    const { data } = await httpClient.post<ConviteResponse>(
      `/organizacoes/${organizacaoId}/convites`,
      payload
    );
    return data;
  },

  async cancelarConvite(organizacaoId: string, conviteId: string): Promise<void> {
    await httpClient.delete(
      `/organizacoes/${organizacaoId}/convites/${conviteId}`
    );
  },

  async listarAuditoria(
    organizacaoId: string
  ): Promise<AuditoriaOrganizacaoResponse[]> {
    const { data } = await httpClient.get<AuditoriaOrganizacaoResponse[]>(
      `/organizacoes/${organizacaoId}/auditoria`
    );
    return data;
  },

  /** Historico de punicoes da organizacao + contagem de strikes. */
  async buscarPunicoesOrganizacao(
    organizacaoId: string
  ): Promise<HistoricoPunicoesResponse> {
    const { data } = await httpClient.get<HistoricoPunicoesResponse>(
      `/organizacoes/${organizacaoId}/punicoes`
    );
    return data;
  },

  async sairDaOrganizacao(organizacaoId: string): Promise<void> {
    await httpClient.delete(`/organizacoes/${organizacaoId}/membros/me`);
  },

  async alterarNome(
    organizacaoId: string,
    payload: AlterarNomeOrganizacaoRequest
  ): Promise<OrganizacaoResponse> {
    const { data } = await httpClient.patch<OrganizacaoResponse>(
      `/organizacoes/${organizacaoId}/nome`,
      payload
    );
    return data;
  },

  async transferirPosse(
    organizacaoId: string,
    payload: TransferirPosseRequest
  ): Promise<void> {
    await httpClient.post(
      `/organizacoes/${organizacaoId}/transferir-posse`,
      payload
    );
  },

  async excluirOrganizacao(
    organizacaoId: string,
    payload: ConfirmarSenhaRequest
  ): Promise<void> {
    // No Axios, body em requisição DELETE vai dentro de { data: payload }
    await httpClient.delete(`/organizacoes/${organizacaoId}`, {
      data: payload,
    });
  },
};