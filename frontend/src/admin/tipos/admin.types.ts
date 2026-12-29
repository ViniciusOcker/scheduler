export type PapelGlobal = 'USUARIO' | 'OPERADOR' | 'AUDITOR' | 'SYSADMIN';

export type StatusUsuario = 'ATIVO' | 'INATIVO' | 'EXCLUIDO';

export interface AdminUsuarioResponse {
  id: string;
  nome: string;
  sobrenome: string;
  email: string;
  status: StatusUsuario;
  papeisGlobais: PapelGlobal[];
  criadoEm: string;
  alteradoEm: string;
}

// ---------------------------------------------------------------------------
// IAM administrativo embutido (temporario, ate o servico de autenticacao
// dedicado). Sem operacoes de exclusao por decisao de escopo.
// ---------------------------------------------------------------------------

export interface CriarUsuarioRequest {
  nome: string;
  sobrenome: string;
  email: string;
  senha: string;
  papeis?: PapelGlobal[] | null;
}

export interface AtualizarUsuarioRequest {
  nome: string;
  sobrenome: string;
}

export interface GerenciarPapeisRequest {
  papeis: PapelGlobal[];
}

export interface RenomearOrganizacaoAdminRequest {
  nome: string;
}

export interface FiltrosAdminUsuarios {
  termo?: string;
  status?: StatusUsuario | '';
  papel?: PapelGlobal | '';
  page?: number;
  size?: number;
  sort?: string;
}

// =============================
// Punições
// =============================
export type TipoAlvoPunicao = 'USUARIO' | 'ORGANIZACAO';

export type TipoPunicao =
  | 'ADVERTENCIA'
  | 'LIMITACAO'
  | 'BLOQUEIO_TEMPORARIO'
  | 'BLOQUEIO_PERMANENTE';

export type RestricaoFuncional =
  | 'CRIAR_ORGANIZACAO'
  | 'ACEITAR_CONVITES'
  | 'ENVIAR_CONVITES'
  | 'EDITAR_DADOS_ORGANIZACAO'
  | 'CRIAR_NOVOS_AGENDAMENTOS';

export const RESTRICOES_POR_ALVO: Record<
  TipoAlvoPunicao,
  { valor: RestricaoFuncional; rotulo: string }[]
> = {
  USUARIO: [
    { valor: 'CRIAR_ORGANIZACAO', rotulo: 'Criar organização' },
    { valor: 'ACEITAR_CONVITES', rotulo: 'Aceitar convites' },
  ],
  ORGANIZACAO: [
    { valor: 'ENVIAR_CONVITES', rotulo: 'Enviar convites' },
    { valor: 'EDITAR_DADOS_ORGANIZACAO', rotulo: 'Editar dados da organização' },
    { valor: 'CRIAR_NOVOS_AGENDAMENTOS', rotulo: 'Criar novos agendamentos' },
  ],
};

export interface AplicarPunicaoRequest {
  tipoAlvo: TipoAlvoPunicao;
  alvoId: string;
  tipo: TipoPunicao;
  restricao?: RestricaoFuncional | null;
  motivo: string;
  expiraEm?: string | null;
}

export interface RevogarPunicaoRequest {
  motivoRevogacao: string;
}

export interface PerdoarPunicaoRequest {
  motivoPerdao: string;
}

export type StatusPunicao = 'ATIVA' | 'PERDOADA' | 'REVOGADA';

export interface PunicaoResponse {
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

export type StatusOrganizacao = 'ATIVA' | 'EXCLUIDA';

export interface AdminOrganizacaoResponse {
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

export interface FiltrosAdminOrganizacoes {
  nome?: string;
  status?: StatusOrganizacao | '';
  page?: number;
  size?: number;
  sort?: string;
}

export interface StatusBancoDados {
  status: string;
  latenciaMs: number;
}

export interface EstatisticasPlataforma {
  usuariosAtivos: number;
  usuariosInativos: number;
  usuariosExcluidos: number;
  organizacoesAtivas: number;
  organizacoesExcluidas: number;
}

export interface CheckSystemResponse {
  status: string;
  timestamp: string;
  uptimeSegundos: number;
  bancoDados: StatusBancoDados;
  estatisticas: EstatisticasPlataforma;
}