import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './comum/contextos/AuthContext';
import { RotaAdmin, RotaPrivada, RotaPublica } from './comum/rotas/RotasControle';
import { AppLayout } from './comum/layout/AppLayout';
import { LoginPage } from './usuario/paginas/LoginPage';
import { RegistroPage } from './usuario/paginas/RegistroPage';
import { PerfilPage } from './usuario/paginas/PerfilPage';
import { MinhasPunicoesPage } from './usuario/paginas/MinhasPunicoesPage';
import { MinhasOrganizacoesPage } from './organizacao/paginas/MinhasOrganizacoesPage';
import { MeusConvitesPage } from './organizacao/paginas/MeusConvitesPage';
import { OrganizacaoLayout } from './organizacao/layout/OrganizacaoLayout';
import { OrganizacaoAuditoriaPage } from './organizacao/paginas/OrganizacaoAuditoriaPage';
import { OrganizacaoConvitesPage } from './organizacao/paginas/OrganizacaoConvitesPage';
import { OrganizacaoMembrosPage } from './organizacao/paginas/OrganizacaoMembrosPage';
import { OrganizacaoDetalhesPage } from './organizacao/paginas/OrganizacaoDetalhesPage';
import { OrganizacaoPunicoesPage } from './organizacao/paginas/OrganizacaoPunicoesPage';
import { AdminUsuariosPage } from './admin/paginas/AdminUsuariosPage'
import { AdminPunicoesPage } from './admin/paginas/AdminPunicoesPage';
import { AdminOrganizacoesPage } from './admin/paginas/AdminOrganizacoesPage';
import { AdminSistemaPage } from './admin/paginas/AdminSistemaPage';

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
            <Route element={<AppLayout />}>
              <Route path="/perfil" element={<PerfilPage />} />
              <Route path="/punicoes" element={<MinhasPunicoesPage />} />
              <Route path="/organizacoes" element={<MinhasOrganizacoesPage />} />
              <Route path="/convites" element={<MeusConvitesPage />} />
              <Route path="/organizacoes/:organizacaoId" element={<OrganizacaoLayout />}>
                <Route index element={<OrganizacaoDetalhesPage />} />
                <Route path="membros" element={<OrganizacaoMembrosPage />} />
                <Route path="convites" element={<OrganizacaoConvitesPage />} />
                <Route path="auditoria" element={<OrganizacaoAuditoriaPage />} />
                <Route path="punicoes" element={<OrganizacaoPunicoesPage />} />
              </Route>
              <Route element={<RotaAdmin />}>
                <Route path="/admin" element={<Navigate to="/admin/usuarios" replace />} />
                <Route path="/admin/usuarios" element={<AdminUsuariosPage />} />
                <Route path="/admin/punicoes" element={<AdminPunicoesPage />} />
                <Route path="/admin/organizacoes" element={<AdminOrganizacoesPage />} />
                <Route path="/admin/sistema" element={<AdminSistemaPage />} />
              </Route>
            </Route>
          </Route>
          <Route path="*" element={<Navigate to="/login" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;