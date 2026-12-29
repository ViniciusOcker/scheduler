export type StatusOrganizacao = 'ATIVA' | 'EXCLUIDA';
export type PapelOrganizacao = 'GERENCIA' | 'SECRETARIA' | 'ATENDENTE';
export type StatusConvite = 'PENDENTE' | 'ACEITO' | 'RECUSADO' | 'CANCELADO' | 'EXPIRADO';

export interface CriarOrganizacaoRequest {
  nome: string;
}

export interface OrganizacaoResponse {
  id: string;
  nome: string;
  donoId: string;
  donoEmail: string;
  status: StatusOrganizacao;
  ultimaAtividadeEm: string;
  excluidaEm: string | null;
  exclusaoFisicaPrevistaPara: string | null;
  criadoEm: string;
  alteradoEm: string;
}

export interface MinhaOrganizacaoResponse {
  organizacaoId: string;
  nome: string;
  papel: PapelOrganizacao;
  ehDono: boolean;
  status: StatusOrganizacao;
}

export interface FiltrosMinhasOrganizacoes {
  nome?: string;
  papel?: PapelOrganizacao | '';
  page?: number;
  size?: number;
}

export interface ConviteResponse {
  id: string;
  organizacaoId: string;
  organizacaoNome: string;
  emailConvidado: string;
  papel: PapelOrganizacao;
  status: StatusConvite;
  expiraEm: string;
  criadoEm: string;
}

export interface MembroOrganizacaoResponse {
  usuarioId: string;
  nome: string;
  sobrenome: string;
  email: string;
  papel: PapelOrganizacao;
  ehDono: boolean;
  criadoEm: string;
}

export interface FiltrosMembrosOrganizacao {
  termo?: string;
  papel?: PapelOrganizacao | '';
  page?: number;
  size?: number;
}

export interface AtualizarPapelMembroRequest {
  papel: PapelOrganizacao;
}

export interface CriarConviteRequest {
  emailConvidado: string;
  papel: PapelOrganizacao;
}

export interface FiltrosConvitesOrganizacao {
  status?: StatusConvite | '';
  page?: number;
  size?: number;
}

export interface AuditoriaOrganizacaoResponse {
  id: string;
  acao: string;
  descricao: string;
  autorEmail: string;
  criadoEm: string;
}

export interface OrganizacaoDetalheResponse {
  id: string;
  nome: string;
  donoId: string;
  donoEmail: string;
  status: StatusOrganizacao;
  meuPapel: PapelOrganizacao;
  ehDono: boolean;
  ultimaAtividadeEm: string;
  criadoEm: string;
  alteradoEm: string;
}

export interface AlterarNomeOrganizacaoRequest {
  nome: string;
}

export interface TransferirPosseRequest {
  novoDonoUsuarioId: string;
  senhaAtual: string;
}

export interface ConfirmarSenhaRequest {
  senhaAtual: string;
}