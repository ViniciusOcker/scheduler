import type { PunicaoUsuarioResponse } from '../../usuario/tipos/usuario.types';
import {
  LABEL_RESTRICAO_FUNCIONAL,
  LABEL_TIPO_PUNICAO,
  formatarDataHoraPunicao,
} from '../../comum/utils/punicoes';

interface ModalPunicaoOrganizacaoProps {
  punicoes: PunicaoUsuarioResponse[];
  onFechar: () => void;
}

/**
 * Modal exibido ao abrir uma organizacao que possui punicao ativa
 * (LIMITACAO ou BLOQUEIO_*): resume tipo, restricao (quando houver), motivo e
 * expiracao de cada punicao ativa. Em BLOQUEIO_* a organizacao segue em modo
 * somente leitura; em LIMITACAO, as acoes restritas sao desabilitadas nas paginas.
 */
export function ModalPunicaoOrganizacao({ punicoes, onFechar }: ModalPunicaoOrganizacaoProps) {
  if (punicoes.length === 0) return null;

  const possuiBloqueio = punicoes.some(
    (punicao) =>
      punicao.tipo === 'BLOQUEIO_TEMPORARIO' || punicao.tipo === 'BLOQUEIO_PERMANENTE'
  );

  return (
    <div className="modal-fundo" role="dialog" aria-modal="true" aria-label="Punições ativas na organização">
      <div className="modal-punicao-organizacao">
        <h2>Punições ativas nesta organização</h2>

        {possuiBloqueio ? (
          <p className="alerta alerta-erro">
            A organização está em <strong>modo somente leitura</strong> enquanto o
            bloqueio estiver ativo. Consultas seguem liberadas.
          </p>
        ) : (
          <p className="alerta alerta-aviso">
            Existem <strong>limitações funcionais</strong> ativas: as ações
            correspondentes estão desabilitadas até o fim da limitação.
          </p>
        )}

        <ul className="modal-punicao-lista">
          {punicoes.map((punicao) => (
            <li key={punicao.id} className="modal-punicao-item">
              <strong>{LABEL_TIPO_PUNICAO[punicao.tipo]}</strong>
              {punicao.restricao && (
                <span>Restrição: {LABEL_RESTRICAO_FUNCIONAL[punicao.restricao]}</span>
              )}
              <span>Motivo: {punicao.motivo}</span>
              <span>
                {punicao.tipo === 'BLOQUEIO_PERMANENTE'
                  ? 'Sem data de expiração (bloqueio permanente)'
                  : `Expira em: ${formatarDataHoraPunicao(punicao.expiraEm)}`}
              </span>
            </li>
          ))}
        </ul>

        <button type="button" className="btn-secundario" onClick={onFechar}>
          Fechar
        </button>
      </div>
    </div>
  );
}