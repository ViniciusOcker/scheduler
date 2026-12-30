import { NavLink, Outlet } from 'react-router-dom';
import { useAuth } from '../contextos/AuthContext';
import { ContaBloqueada } from '../componentes/ContaBloqueada';
import { NotificacaoPunicoes } from '../componentes/NotificacaoPunicoes';
import { SinoNotificacoes } from '../componentes/SinoNotificacoes';
import { useEstadoPunicaoWorker } from '../hooks/useEstadoPunicaoWorker';

const PAPEIS_ADMIN_GLOBAL = ['SYSADMIN', 'OPERADOR', 'AUDITOR'];
const PAPEIS_PUNICOES = ['SYSADMIN', 'OPERADOR'];

export function AppLayout() {
  const { usuario, logout } = useAuth();
  const papeis = usuario?.papeisGlobais ?? [];

  const ehAdminGlobal = papeis.some((papel) => PAPEIS_ADMIN_GLOBAL.includes(papel));
  const podeGerenciarPunicoes = papeis.some((papel) => PAPEIS_PUNICOES.includes(papel));
  const isSysAdmin = papeis.includes('SYSADMIN');

  // Worker de segundo plano: bloqueio/limitações são detectados e atualizados
  // automaticamente (polling periodico + foco/visibilidade da aba), sem exigir F5.
  const { bloqueioAtivo, limitacoesAtivas } = useEstadoPunicaoWorker();

  // Conta bloqueada (BLOQUEIO_TEMPORARIO/PERMANENTE ativo): tela exclusiva,
  // sem dashboard nem sidebar — apenas o aviso e o botao de sair.
  if (bloqueioAtivo) {
    return <ContaBloqueada bloqueio={bloqueioAtivo} onLogout={logout} />;
  }

  return (
    <div className="app-layout">
      <aside className="app-sidebar">
        <div className="app-logo">Scheduler</div>

        <nav className="app-nav">
          <div className="nav-secao">
            <span className="nav-titulo">Minha Conta</span>
            <NavLink to="/perfil">Meu Perfil</NavLink>
            <NavLink to="/organizacoes">Minhas Organizações</NavLink>
            <NavLink to="/convites">Meus Convites</NavLink>
            <NavLink to="/punicoes">Punições</NavLink>
          </div>

          {ehAdminGlobal && (
            <div className="nav-secao">
              <span className="nav-titulo">Administração</span>
              <NavLink to="/admin/usuarios">Usuários</NavLink>
              <NavLink to="/admin/organizacoes">Organizações</NavLink>
              {podeGerenciarPunicoes && <NavLink to="/admin/punicoes">Punições</NavLink>}
              {isSysAdmin && <NavLink to="/admin/sistema">Sistema</NavLink>}
            </div>
          )}
        </nav>
      </aside>

      <div className="app-conteudo-wrapper">
        <header className="app-header">
          <div className="app-usuario-info">
            <span>
              {usuario?.nome} {usuario?.sobrenome}
            </span>
          </div>
          <div className="app-header-acoes">
            <SinoNotificacoes />
            <button type="button" onClick={logout} className="btn-sair">
              Sair
            </button>
          </div>
        </header>

        <NotificacaoPunicoes limitacoes={limitacoesAtivas} />

        <main className="app-main">
          <Outlet />
        </main>
      </div>
    </div>
  );
}