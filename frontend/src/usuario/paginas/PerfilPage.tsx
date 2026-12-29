import { useAuth } from '../../comum/contextos/AuthContext';
import type { PapelGlobal } from '../tipos/usuario.types';

const LABEL_PAPEL: Record<PapelGlobal, string> = {
  USUARIO: 'Usuário padrão',
  OPERADOR: 'Operador',
  AUDITOR: 'Auditor',
  SYSADMIN: 'Administrador do sistema',
};

export function PerfilPage() {
  const { usuario } = useAuth();

  if (!usuario) {
    return null;
  }

  const papeisFormatados =
    usuario.papeisGlobais?.length > 0
      ? usuario.papeisGlobais.map((papel) => LABEL_PAPEL[papel] ?? papel).join(', ')
      : 'Nenhum';

  return (
    <main className="container-painel">
      <section className="card">
        <div className="topo-perfil">
          <h2>Meu Perfil</h2>
          <span className="badge-status">{usuario.status}</span>
        </div>

        <dl className="lista-dados">
          <div>
            <dt>Nome completo</dt>
            <dd>
              {usuario.nome} {usuario.sobrenome}
            </dd>
          </div>
          <div>
            <dt>E-mail</dt>
            <dd>{usuario.email}</dd>
          </div>
          <div>
            <dt>Perfil do sistema</dt>
            <dd>{papeisFormatados}</dd>
          </div>
          <div>
            <dt>Cadastrado em</dt>
            <dd>{new Date(usuario.criadoEm).toLocaleString('pt-BR')}</dd>
          </div>
        </dl>
      </section>
    </main>
  );
}