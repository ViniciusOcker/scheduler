import { Navigate, Outlet } from 'react-router-dom';
import { useAuth } from '../contextos/AuthContext';

const PAPEIS_ADMIN_GLOBAL = ['SYSADMIN', 'OPERADOR', 'AUDITOR'];

export function RotaPrivada() {
  const { estaAutenticado, carregando } = useAuth();

  if (carregando) {
    return <p className="estado-carregando">Verificando sessao...</p>;
  }

  return estaAutenticado ? <Outlet /> : <Navigate to="/login" replace />;
}

export function RotaPublica() {
  const { estaAutenticado, carregando } = useAuth();

  if (carregando) {
    return <p className="estado-carregando">Verificando sessao...</p>;
  }

  return estaAutenticado ? <Navigate to="/perfil" replace /> : <Outlet />;
}

export function RotaAdmin() {
  const { usuario, estaAutenticado, carregando } = useAuth();

  if (carregando) {
    return <p className="estado-carregando">Verificando sessao...</p>;
  }

  if (!estaAutenticado || !usuario) {
    return <Navigate to="/login" replace />;
  }

  const temAcessoAdmin = usuario.papeisGlobais?.some((papel) =>
    PAPEIS_ADMIN_GLOBAL.includes(papel)
  );

  return temAcessoAdmin ? <Outlet /> : <Navigate to="/perfil" replace />;
}