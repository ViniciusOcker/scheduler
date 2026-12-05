import { Navigate, Outlet } from 'react-router-dom';
import { useAuth } from '../contextos/AuthContext';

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
