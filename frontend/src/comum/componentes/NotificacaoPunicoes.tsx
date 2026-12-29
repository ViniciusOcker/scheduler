import { useEffect, useState } from 'react';
import type { PunicaoUsuarioResponse } from '../../usuario/tipos/usuario.types';
import { usuarioService } from '../../usuario/servicos/usuarioService';

const LABEL_TIPO: Record<PunicaoUsuarioResponse['tipo'], string> = {
  ADVERTENCIA: 'Advertência',
  LIMITACAO: 'Limitação',
  BLOQUEIO_TEMPORARIO: 'Bloqueio temporário',
  BLOQUEIO_PERMANENTE: 'Bloqueio permanente',
};

const LABEL_RESTRICAO: Record<NonNullable<PunicaoUsuarioResponse['restricao']>, string> = {
  CRIAR_ORGANIZACAO: 'Criar organizações',
  ACEITAR_CONVITES: 'Aceitar convites',
  ENVIAR_CONVITES: 'Enviar convites',
  EDITAR_DADOS_ORGANIZACAO: 'Editar dados da organização',
  CRIAR_NOVOS_AGENDAMENTOS: 'Criar novos agendamentos',
};

function formatarExpiracao(expiraEm: string | null): string {
  if (!expiraEm) return 'Sem data de expiração';
  const data = new Date(expiraEm);
  if (Number.isNaN(data.getTime())) return 'Data inválida';
  return data.toLocaleString('pt-BR');
}

export function NotificacaoPunicoes() {
  const [ativas, setAtivas] = useState<PunicaoUsuarioResponse[]>([]);
  const [visivel, setVisivel] = useState(true);

  useEffect(() => {
    let cancelado = false;

    usuarioService.buscarMinhasPunicoes()
      .then((punicoes) => {
        if (!cancelado) {
          setAtivas(punicoes.filter((punicao) => punicao.ativa));
          setVisivel(true);
        }
      })
      .catch(() => {
        // API/problema de rede: notificacao never bloqueia navegacao.
        if (!cancelado) setAtivas([]);
      });

    return () => {
      cancelado = true;
    };
  }, []);

  if (!visivel || ativas.length === 0) return null;

  return (
    <aside className="notificacao-punicoes" role="alert" aria-label="Punições ativas">
      <div className="notificacao-punicoes-conteudo">
        {ativas.map((punicao) => (
          <div className="notificacao-punicao-item" key={punicao.id}>
            <strong>{LABEL_TIPO[punicao.tipo]}</strong>
            {punicao.restricao && <span>Restrição: {LABEL_RESTRICAO[punicao.restricao]}</span>}
            <span>Motivo: {punicao.motivo}</span>
            <span>Expira em: {formatarExpiracao(punicao.expiraEm)}</span>
          </div>
        ))}
      </div>
      <button
        type="button"
        className="notificacao-punicoes-fechar"
        onClick={() => setVisivel(false)}
        aria-label="Dispensar aviso de punições"
      >
        ×
      </button>
    </aside>
  );
}
