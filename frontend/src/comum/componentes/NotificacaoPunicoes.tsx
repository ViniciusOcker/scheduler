import { useEffect, useState } from 'react';
import type { PunicaoUsuarioResponse } from '../../usuario/tipos/usuario.types';
import {
  LABEL_RESTRICAO_FUNCIONAL,
  LABEL_TIPO_PUNICAO,
  formatarDataHoraPunicao,
} from '../utils/punicoes';

interface NotificacaoPunicoesProps {
  /** Limitações ativas do usuario (tipo LIMITACAO). Advertencias e bloqueios NAO
   *  aparecem neste banner: bloqueios substituem a tela inteira (ContaBloqueada)
   *  e advertencias sao apenas registradas no historico. */
  limitacoes: PunicaoUsuarioResponse[];
}

/**
 * Banner dismissivel no topo do layout autenticado, exibido apenas para
 * LIMITACOES ativas do usuario (restricoes funcionais em vigor).
 */
export function NotificacaoPunicoes({ limitacoes }: NotificacaoPunicoesProps) {
  const [visivel, setVisivel] = useState(true);

  useEffect(() => {
    setVisivel(true);
  }, [limitacoes]);

  if (!visivel || limitacoes.length === 0) return null;

  return (
    <aside className="notificacao-punicoes" role="alert" aria-label="Limitações ativas">
      <div className="notificacao-punicoes-conteudo">
        {limitacoes.map((punicao) => (
          <div className="notificacao-punicao-item" key={punicao.id}>
            <strong>{LABEL_TIPO_PUNICAO[punicao.tipo]}</strong>
            {punicao.restricao && (
              <span>Restrição: {LABEL_RESTRICAO_FUNCIONAL[punicao.restricao]}</span>
            )}
            <span>Motivo: {punicao.motivo}</span>
            <span>Expira em: {formatarDataHoraPunicao(punicao.expiraEm)}</span>
          </div>
        ))}
      </div>
      <button
        type="button"
        className="notificacao-punicoes-fechar"
        onClick={() => setVisivel(false)}
        aria-label="Dispensar aviso de limitações"
      >
        ×
      </button>
    </aside>
  );
}