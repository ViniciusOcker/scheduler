import type { PunicaoUsuarioResponse } from '../../usuario/tipos/usuario.types';
import {
  LABEL_RESTRICAO_FUNCIONAL,
  LABEL_STATUS_PUNICAO,
  LABEL_TIPO_PUNICAO,
  formatarDataHoraPunicao,
} from '../utils/punicoes';

interface HistoricoPunicoesListaProps {
  punicoes: PunicaoUsuarioResponse[];
  /** Exibe o contador de strikes acima da lista (pagina de historico completo). */
  strikes?: number;
}

/**
 * Lista de historico de punicoes (tipo, restricao, motivo, status
 * ATIVA/PERDOADA/REVOGADA, datas e motivos de perdao/revogacao) + contador de
 * strikes. Usada pelas paginas de punicoes do usuario e da organizacao.
 */
export function HistoricoPunicoesLista({ punicoes, strikes }: HistoricoPunicoesListaProps) {
  return (
    <div className="historico-punicoes">
      {strikes !== undefined && (
        <div className="historico-punicoes-strikes" role="status">
          <span className="historico-punicoes-strikes-valor">{strikes}</span>
          <span className="historico-punicoes-strikes-rotulo">
            {strikes === 1 ? 'strike' : 'strikes'} (Limitações e bloqueios não
            revogados; perdoados continuam contando)
          </span>
        </div>
      )}

      {punicoes.length === 0 ? (
        <p className="subtitulo">Nenhuma punição registrada.</p>
      ) : (
        <ul className="historico-punicoes-lista">
          {punicoes.map((punicao) => (
            <li key={punicao.id} className="historico-punicoes-item">
              <div className="historico-punicoes-item-topo">
                <strong>
                  {LABEL_TIPO_PUNICAO[punicao.tipo]}
                  {punicao.restricao
                    ? ` — ${LABEL_RESTRICAO_FUNCIONAL[punicao.restricao]}`
                    : ''}
                </strong>
                <span className={`badge-status badge-punicao-${punicao.status.toLowerCase()}`}>
                  {LABEL_STATUS_PUNICAO[punicao.status]}
                </span>
              </div>

              <p className="historico-punicoes-motivo">{punicao.motivo}</p>

              <div className="historico-punicoes-datas">
                <span>Criada em: {formatarDataHoraPunicao(punicao.criadoEm)}</span>
                {punicao.expiraEm && (
                  <span>• Expira em: {formatarDataHoraPunicao(punicao.expiraEm)}</span>
                )}
              </div>

              {punicao.status === 'REVOGADA' && (
                <div className="historico-punicoes-obs">
                  Revogada em {formatarDataHoraPunicao(punicao.revogadaEm)}
                  {punicao.motivoRevogacao ? ` • Motivo: ${punicao.motivoRevogacao}` : ''}
                </div>
              )}
              {punicao.status === 'PERDOADA' && (
                <div className="historico-punicoes-obs">
                  Perdoada em {formatarDataHoraPunicao(punicao.perdoadaEm)}
                  {punicao.motivoPerdao ? ` • Motivo: ${punicao.motivoPerdao}` : ''}
                </div>
              )}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}