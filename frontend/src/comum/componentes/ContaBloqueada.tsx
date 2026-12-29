import type { PunicaoUsuarioResponse } from '../../usuario/tipos/usuario.types';
import { formatarDataHoraPunicao } from '../utils/punicoes';

interface ContaBloqueadaProps {
  bloqueio: PunicaoUsuarioResponse;
  onLogout: () => void;
}

/**
 * Tela exclusiva de conta bloqueada (BLOQUEIO_TEMPORARIO/BLOQUEIO_PERMANENTE ativo):
 * substitui completamente o dashboard/sidebar. Mostra tipo de bloqueio, motivo,
 * expiração (ou "por tempo indeterminado" no permanente) e o botão de sair.
 */
export function ContaBloqueada({ bloqueio, onLogout }: ContaBloqueadaProps) {
  const permanente = bloqueio.tipo === 'BLOQUEIO_PERMANENTE';

  return (
    <div className="conta-bloqueada" role="alert" aria-label="Conta bloqueada">
      <div className="conta-bloqueada-conteudo">
        <span className="conta-bloqueada-icone" aria-hidden="true">
          ⚠
        </span>
        <h1>Conta bloqueada</h1>
        <p className="conta-bloqueada-tipo">
          {permanente
            ? 'Bloqueio permanente'
            : 'Bloqueio temporário'}
        </p>

        <dl className="conta-bloqueada-detalhes">
          <dt>Motivo</dt>
          <dd>{bloqueio.motivo}</dd>
          <dt>{permanente ? 'Situação' : 'Expira em'}</dt>
          <dd>
            {permanente
              ? 'Por tempo indeterminado'
              : formatarDataHoraPunicao(bloqueio.expiraEm)}
          </dd>
        </dl>

        <p className="conta-bloqueada-aviso">
          Seu acesso está suspenso enquanto o bloqueio estiver ativo. Entre em
          contato com a administração da plataforma.
        </p>

        <button type="button" className="btn-primario" onClick={onLogout}>
          Sair
        </button>
      </div>
    </div>
  );
}