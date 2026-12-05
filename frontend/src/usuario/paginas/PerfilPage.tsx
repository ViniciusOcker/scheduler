import { useAuth } from '../../comum/contextos/AuthContext';

export function PerfilPage() {
  const { usuario, logout } = useAuth();

  if (!usuario) {
    return null;
  }

  return (
    <main className="container-painel">
      <header className="cabecalho-painel">
        <h1>Scheduler</h1>
        <button type="button" onClick={logout} className="btn-secundario">
          Sair
        </button>
      </header>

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
            <dd>{usuario.admin ? 'Administrador' : 'Usuario padrao'}</dd>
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