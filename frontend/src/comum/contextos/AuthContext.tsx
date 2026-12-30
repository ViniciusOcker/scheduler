import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { sessaoStorage } from '../api/httpClient';
import { usuarioService } from '../../usuario/servicos/usuarioService';
import type { LoginRequest, PerfilUsuario } from '../../usuario/tipos/usuario.types';

interface AuthContextData {
  usuario: PerfilUsuario | null;
  estaAutenticado: boolean;
  carregando: boolean;
  login: (credenciais: LoginRequest) => Promise<void>;
  logout: () => void;
  /**
   * Atualizacao imediata do usuario em memoria (apos autoedicao de perfil ou
   * qualquer mutacao do proprio usuario) — evita F5 para refletir os novos dados.
   */
  atualizarUsuario: (novoUsuario: PerfilUsuario) => void;
}

const AuthContext = createContext<AuthContextData | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [usuario, setUsuario] = useState<PerfilUsuario | null>(null);
  const [carregando, setCarregando] = useState<boolean>(true);

  const logout = useCallback(() => {
    sessaoStorage.limpar();
    setUsuario(null);
  }, []);

  useEffect(() => {
    const token = sessaoStorage.obterToken();
    if (!token) {
      setCarregando(false);
      return;
    }

    usuarioService
      .buscarMeuPerfil()
      .then((perfil) => setUsuario(perfil))
      .catch(() => logout())
      .finally(() => setCarregando(false));
  }, [logout]);

  const login = useCallback(async (credenciais: LoginRequest) => {
    const respostaToken = await usuarioService.login(credenciais);
    sessaoStorage.salvar(respostaToken.token, respostaToken.expiraEmSegundos);
    const perfil = await usuarioService.buscarMeuPerfil();
    setUsuario(perfil);
  }, []);

  const atualizarUsuario = useCallback((novoUsuario: PerfilUsuario) => {
    setUsuario(novoUsuario);
  }, []);

  const valor = useMemo(
    () => ({
      usuario,
      estaAutenticado: Boolean(usuario),
      carregando,
      login,
      logout,
      atualizarUsuario,
    }),
    [usuario, carregando, login, logout, atualizarUsuario]
  );

  return <AuthContext.Provider value={valor}>{children}</AuthContext.Provider>;
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth(): AuthContextData {
  const contexto = useContext(AuthContext);
  if (!contexto) {
    throw new Error('useAuth deve ser utilizado dentro de um AuthProvider');
  }
  return contexto;
}