import { useState } from 'react';
import { notificacaoService } from '../../notificacao/servicos/notificacaoService';
import { formatarDataHoraPunicao } from '../utils/punicoes';
import { useNotificacoesWorker } from '../hooks/useNotificacoesWorker';

/**
 * Sino de notificações do header: badge com a contagem de não lidas, painel com a
 * lista recente e ações "Já li" (por item) e "Marcar todas como lidas". A lista é
 * mantida atualizada pelo worker de segundo plano (`useNotificacoesWorker`,
 * polling periodico + foco/visibilidade) — o badge se atualiza sem F5. Falhas de
 * API são silenciosas (mantém o último estado conhecido) e não bloqueiam a navegação.
 */
export function SinoNotificacoes() {
  const [aberto, setAberto] = useState(false);
  const { notificacoes, naoLidas, recarregar } = useNotificacoesWorker();

  async function marcarComoLida(notificacaoId: string) {
    try {
      await notificacaoService.marcarComoLida(notificacaoId);
      await recarregar();
    } catch {
      // silencioso
    }
  }

  async function marcarTodasComoLidas() {
    try {
      await notificacaoService.marcarTodasComoLidas();
      await recarregar();
    } catch {
      // silencioso
    }
  }

  return (
    <div className="sino-notificacoes">
      <button
        type="button"
        className="sino-notificacoes-botao"
        onClick={() => setAberto((atual) => !atual)}
        aria-label={
          naoLidas > 0
            ? `Notificações, ${naoLidas} não lidas`
            : 'Notificações'
        }
        aria-expanded={aberto}
      >
        <span aria-hidden="true">🔔</span>
        {naoLidas > 0 && (
          <span className="sino-notificacoes-badge">{naoLidas > 9 ? '9+' : naoLidas}</span>
        )}
      </button>

      {aberto && (
        <div className="sino-notificacoes-painel" role="dialog" aria-label="Notificações">
          <div className="sino-notificacoes-cabecalho">
            <strong>Notificações</strong>
            {naoLidas > 0 && (
              <button
                type="button"
                className="sino-notificacoes-marcar-todas"
                onClick={marcarTodasComoLidas}
              >
                Marcar todas como lidas
              </button>
            )}
          </div>

          {notificacoes.length === 0 ? (
            <p className="sino-notificacoes-vazio">Nenhuma notificação por aqui.</p>
          ) : (
            <ul className="sino-notificacoes-lista">
              {notificacoes.map((notificacao) => (
                <li
                  key={notificacao.id}
                  className={
                    notificacao.lida
                      ? 'sino-notificacao-item sino-notificacao-lida'
                      : 'sino-notificacao-item'
                  }
                >
                  <div className="sino-notificacao-conteudo">
                    <strong>{notificacao.titulo}</strong>
                    <span>{notificacao.mensagem}</span>
                    <time dateTime={notificacao.criadoEm}>
                      {formatarDataHoraPunicao(notificacao.criadoEm)}
                    </time>
                  </div>
                  {!notificacao.lida && (
                    <button
                      type="button"
                      className="sino-notificacao-ja-li"
                      onClick={() => marcarComoLida(notificacao.id)}
                    >
                      Já li
                    </button>
                  )}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  );
}