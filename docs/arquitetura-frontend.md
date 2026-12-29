# Arquitetura do Frontend

SPA em React 19 + TypeScript + Vite, com estilização SCSS própria, formulários com React Hook Form + Zod, roteamento com React Router DOM 7, HTTP com Axios e testes com Vitest + Testing Library.

## Estrutura de código

```text
frontend/
├── public/                 # favicon.svg, icons.svg
├── src/
│   ├── main.scss           # design system e estilos globais
│   ├── App.tsx             # definição de rotas
│   ├── comum/
│   │   ├── api/            # httpClient, sessaoStorage, problemDetail, paginacao.types
│   │   ├── contextos/      # AuthContext / AuthProvider / useAuth
│   │   ├── layout/         # AppLayout
│   │   └── rotas/          # RotaPrivada, RotaPublica, RotaAdmin
│   ├── usuario/            # tipos, usuarioService e páginas Login, Registro, Perfil
│   ├── organizacao/        # tipos, organizacaoService, layout e páginas de organizações/convites
│   └── admin/              # tipos, adminService, páginas e modais de administração global
├── .env.example            # VITE_API_URL=http://localhost:8080
├── Dockerfile              # build multi-stage (Node/Vite + Nginx estático)
├── nginx.conf              # fallback SPA para index.html
└── vite.config.ts          # configuração do Vitest (jsdom, globals, clearMocks)
```

## Design system (SCSS)

`src/main.scss` define CSS Custom Properties em `:root` com `color-scheme: light dark` e sobrescreve a paleta dentro de `@media (prefers-color-scheme: dark)`, alternando automaticamente entre tema claro e escuro conforme o sistema operacional. Inclui tokens de cor (fundo, superfície, borda, texto, primária, erro, sucesso, aviso), sombras, raios e tipografia, além de componentes: `app-layout`/sidebar/header, `card`, `campo`, `alerta`, botões (`btn-primario`, `btn-secundario`), `badge-status`, `lista-dados`, abas da organização (`org-tabs`/`org-tab`), modais (`modal-overlay`, `modal-card`, `modal-lista`, `modal-item`) e cards de métricas.

## Autenticação e cliente HTTP

* `AuthProvider` (em `comum/contextos/AuthContext.tsx`) guarda o usuário autenticado (`PerfilUsuario`), expõe `login`, `logout`, `estaAutenticado` e `carregando`. Ao iniciar, se houver token válido em `localStorage`, busca o perfil via `GET /usuarios/me`; em falha, limpa a sessão.
* `sessaoStorage` (`comum/api/httpClient.ts`) persiste token e expiração em `localStorage` (`scheduler.auth.token`, `scheduler.auth.expiraEm`), descartando tokens expirados.
* `httpClient` (Axios) usa `baseURL = VITE_API_URL ?? http://localhost:8080` e injeta `Authorization: Bearer <token>` em cada requisição.
* `extrairErroApi` (`comum/api/problemDetail.ts`) normaliza respostas RFC 7807 (`detail`/`title`/`erros`) e falhas de conexão para exibição nas telas.
* `usuarioService.buscarMinhasPunicoes()` consulta `GET /usuarios/me/punicoes`. `NotificacaoPunicoes` (renderizada apenas dentro de `AppLayout`) filtra registros com `ativa === true`, mostra tipo/restrição/motivo/expiração em banner dismissível usando os tokens `--cor-aviso-*`, e captura erros silenciosamente sem bloquear a navegação.

## Rotas, guards e layouts

Rotas declaradas em `App.tsx`:

| Rota | Componente | Proteção |
|------|------------|----------|
| `/login`, `/registrar` | `LoginPage`, `RegistroPage` | `RotaPublica` |
| `/perfil` | `PerfilPage` | `RotaPrivada` + `AppLayout` |
| `/organizacoes` | `MinhasOrganizacoesPage` | `RotaPrivada` + `AppLayout` |
| `/convites` | `MeusConvitesPage` | `RotaPrivada` + `AppLayout` |
| `/organizacoes/:organizacaoId` | `OrganizacaoLayout` (index: `OrganizacaoDetalhesPage`) | `RotaPrivada` + `AppLayout` |
| `/organizacoes/:organizacaoId/membros` | `OrganizacaoMembrosPage` | idem |
| `/organizacoes/:organizacaoId/convites` | `OrganizacaoConvitesPage` | idem |
| `/organizacoes/:organizacaoId/auditoria` | `OrganizacaoAuditoriaPage` | idem |
| `/admin` | redireciona para `/admin/usuarios` | `RotaAdmin` dentro de `RotaPrivada` |
| `/admin/usuarios` | `AdminUsuariosPage` | `RotaAdmin` |
| `/admin/punicoes` | `AdminPunicoesPage` | `RotaAdmin` |
| `/admin/organizacoes` | `AdminOrganizacoesPage` | `RotaAdmin` |
| `/admin/sistema` | `AdminSistemaPage` | `RotaAdmin` (conteúdo restrito a `SYSADMIN`) |
| `*` | redireciona para `/login` | — |

Guards (`comum/rotas/RotasControle.tsx`):

* `RotaPrivada`: exibe estado de carregamento enquanto `carregando`; renderiza `<Outlet />` se autenticado, senão redireciona para `/login`.
* `RotaPublica`: se autenticado redireciona para `/perfil`, senão renderiza `<Outlet />`.
* `RotaAdmin`: exige autenticação e ao menos um papel global entre `SYSADMIN`, `OPERADOR` e `AUDITOR`; caso contrário redireciona para `/perfil`.

Layouts:

* `AppLayout`: sidebar com seções "Minha Conta" (Perfil, Minhas Organizações, Meus Convites) e "Administração" exibida conforme papéis (Usuários/Organizações para admin global, Punições somente `SYSADMIN`/`OPERADOR`, Sistema somente `SYSADMIN`), header com nome do usuário e botão "Sair".
* `OrganizacaoLayout`: carrega os detalhes da organização (`GET /organizacoes/{id}`), exibe cabeçalho com status, botão "Sair da organização" para não donos e abas "Visão Geral", "Membros", "Convites" e "Auditoria", compartilhando `organizacao` e `recarregar` via `Outlet` context.

## Páginas implementadas

* **Auth:** `LoginPage` (e-mail/senha, validação Zod, erro RFC 7807, redireciona a `/perfil`) e `RegistroPage` (nome, sobrenome, e-mail, senha; trata `409` e erros por campo; redireciona a `/login` com mensagem de sucesso).
* **Perfil:** `PerfilPage` exibe nome, e-mail, status, papéis globais traduzidos e data de cadastro do usuário autenticado.
* **Organizações:** `MinhasOrganizacoesPage` lista organizações do usuário com filtros `nome`/`papel`, criação rápida e navegação para os detalhes; `OrganizacaoDetalhesPage` exibe informações e permite renomear e excluir logicamente (confirmação de senha) conforme permissões; `OrganizacaoLayout` oferece saída da organização.
* **Convites:** `MeusConvitesPage` lista convites pendentes e permite aceitar/recusar; `OrganizacaoConvitesPage` lista convites com filtro de status, envia novos convites (e-mail + papel) e cancela convites pendentes.
* **Membros:** `OrganizacaoMembrosPage` lista membros com filtro por termo/papel, altera papéis, remove membros e transfere posse (senha atual + seleção de membro).
* **Auditoria:** `OrganizacaoAuditoriaPage` exibe o histórico de ações da organização.
* **Administração Global:** `AdminUsuariosPage` (listagem paginada com filtros `termo`, `status`, `papel`), `AdminOrganizacoesPage` (listagem paginada com filtros `nome`/`status` e restauração de organizações excluídas para `SYSADMIN`/`OPERADOR`), `AdminPunicoesPage` (consulta de histórico por alvo via `GET /admin/punicoes`, aplicação e revogação de punições com modais `SeletorUsuarioModal`/`SeletorOrganizacaoModal`) e `AdminSistemaPage` (status do sistema, banco e estatísticas, exclusiva para `SYSADMIN`).

Serviços: `usuarioService` (`/auth/registrar`, `/auth/login`, `/usuarios/me`), `organizacaoService` (organizações, membros, convites, auditoria) e `adminService` (usuários, organizações, punições, sistema) consomem exclusivamente os endpoints implementados no backend.
