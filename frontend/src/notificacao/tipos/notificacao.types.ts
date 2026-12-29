export type TipoNotificacao =
  | 'ADVERTENCIA'
  | 'PUNICAO_LIMITACAO'
  | 'PUNICAO_BLOQUEIO'
  | 'PUNICAO_PERDOADA'
  | 'PUNICAO_ORGANIZACAO'
  | 'CONVITE_RECEBIDO'
  | 'SISTEMA';

export interface NotificacaoResponse {
  id: string;
  tipo: TipoNotificacao;
  titulo: string;
  mensagem: string;
  referenciaId: string | null;
  lida: boolean;
  lidaEm: string | null;
  criadoEm: string;
}

export interface MinhasNotificacoesResponse {
  naoLidas: number;
  notificacoes: NotificacaoResponse[];
}