import { useState } from 'react';
import { NavLink, Outlet } from 'react-router-dom';
import { useAuth } from '../contextos/AuthContext';
import { ContaBloqueada } from '../componentes/ContaBloqueada';
import { NotificacaoPunicoes } from '../componentes/NotificacaoPunicoes';
import { SeletorTema } from '../componentes/SeletorTema';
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

  // Drawer de navegacao em telas estreitas (< 640px): hambuerger no header
  // abre a sidebar como overlay; qualquer item de menu a fecha.
  const [menuAberto, setMenuAberto] = useState(false);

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
      {menuAberto && (
        <div
          className="app-sidebar-overlay"
          role="presentation"
          onClick={() => setMenuAberto(false)}
        />
      )}

      <aside
        className={menuAberto ? 'app-sidebar app-sidebar-aberta' : 'app-sidebar'}
        aria-label="Navegação principal"
      >
        <div className="app-logo">Scheduler</div>

        <nav className="app-nav">
          <div className="nav-secao">
            <span className="nav-titulo">Minha Conta</span>
            <NavLink to="/perfil" onClick={() => setMenuAberto(false)}>Meu Perfil</NavLink>
            <NavLink to="/organizacoes" onClick={() => setMenuAberto(false)}>Minhas Organizações</NavLink>
            <NavLink to="/convites" onClick={() => setMenuAberto(false)}>Meus Convites</NavLink>
            <NavLink to="/punicoes" onClick={() => setMenuAberto(false)}>Punições</NavLink>
          </div>

          {ehAdminGlobal && (
            <div className="nav-secao">
              <span className="nav-titulo">Administração</span>
              <NavLink to="/admin/usuarios" onClick={() => setMenuAberto(false)}>Usuários</NavLink>
              <NavLink to="/admin/organizacoes" onClick={() => setMenuAberto(false)}>Organizações</NavLink>
              {podeGerenciarPunicoes && <NavLink to="/admin/punicoes" onClick={() => setMenuAberto(false)}>Punições</NavLink>}
              {isSysAdmin && <NavLink to="/admin/sistema" onClick={() => setMenuAberto(false)}>Sistema</NavLink>}
            </div>
          )}
        </nav>
      </aside>

      <div className="app-conteudo-wrapper">
        <header className="app-header">
          <div className="app-header-esquerda">
            <button
              type="button"
              className="app-menu-toggle"
              aria-label={menuAberto ? 'Fechar menu' : 'Abrir menu'}
              aria-expanded={menuAberto}
              onClick={() => setMenuAberto((aberto) => !aberto)}
            >
              <span aria-hidden="true">☰</span>
            </button>
            <div className="app-usuario-info">
              <span>
                {usuario?.nome} {usuario?.sobrenome}
              </span>
            </div>
          </div>
          <div className="app-header-acoes">
            <SeletorTema />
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