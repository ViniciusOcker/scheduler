import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './comum/contextos/AuthContext';
import { RotaPrivada, RotaPublica } from './comum/rotas/RotasControle';
import { LoginPage } from './usuario/paginas/LoginPage';
import { RegistroPage } from './usuario/paginas/RegistroPage';
import { PerfilPage } from './usuario/paginas/PerfilPage';

export function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route element={<RotaPublica />}>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/registrar" element={<RegistroPage />} />
          </Route>

          <Route element={<RotaPrivada />}>
            <Route path="/perfil" element={<PerfilPage />} />
          </Route>

          <Route path="*" element={<Navigate to="/login" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;