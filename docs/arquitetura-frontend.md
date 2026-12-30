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
│   │   ├── componentes/    # AppLayout-shared: ContaBloqueada, SinoNotificacoes, NotificacaoPunicoes, HistoricoPunicoesLista
│   │   ├── contextos/      # AuthContext / AuthProvider / useAuth
│   │   ├── hooks/          # useWorkerPolling (genérico) + useNotificacoesWorker + useEstadoPunicaoWorker
│   │   ├── layout/         # AppLayout
│   │   ├── rotas/          # RotaPrivada, RotaPublica, RotaAdmin
│   │   └── utils/          # punicoes (labels, strikes/bloqueios/restrições) e papeis (rótulos pt-BR), formatação pt-BR
│   ├── usuario/            # tipos, usuarioService e páginas Login, Registro, Perfil, MinhasPunicoes
│   ├── notificacao/        # tipos e notificacaoService (/usuarios/me/notificacoes)
│   ├── organizacao/        # tipos, organizacaoService, layout, componentes (modal de punição) e páginas
│   └── admin/              # tipos, adminService, páginas e modais de administração global
├── .env.example            # VITE_API_URL=http://localhost:8080
├── Dockerfile              # build multi-stage (Node/Vite + Nginx estático)
├── nginx.conf              # fallback SPA para index.html
└── vite.config.ts          # configuração do Vitest (jsdom, globals, clearMocks)
```

## Design system (SCSS)

`src/main.scss` define CSS Custom Properties em `:root` com `color-scheme: light dark` e sobrescreve a paleta dentro de `@media (prefers-color-scheme: dark)`, alternando automaticamente entre tema claro e escuro conforme o sistema operacional. Inclui tokens de cor (fundo, superfície, borda, texto, primária, erro, sucesso, aviso), sombras, raios e tipografia, além de componentes: `app-layout`/sidebar/header, `card`, `campo`, `alerta` (`-erro`/`-sucesso`/`-aviso`), botões (`btn-primario`, `btn-secundario`), `badge-status` (+ variantes `badge-punicao-ativa`/`-perdoada`/`-revogada` e `badge-organizacao-bloqueada`), `lista-dados`, abas da organização (`org-tabs`/`org-tab`), modais (`modal-overlay`, `modal-card`, `modal-lista`, `modal-item`), cards de métricas e — todos orientados a tokens (light/dark automáticos) — `conta-bloqueada` (tela exclusiva de conta bloqueada), `sino-notificacoes` (badge + painel), `historico-punicoes` (strikes + lista) e `modal-punicao-organizacao`.

## Autenticação e cliente HTTP

* `AuthProvider` (em `comum/contextos/AuthContext.tsx`) guarda o usuário autenticado (`PerfilUsuario`), expõe `login`, `logout`, `estaAutenticado` e `carregando`. Ao iniciar, se houver token válido em `localStorage`, busca o perfil via `GET /usuarios/me`; em falha, limpa a sessão.
* `sessaoStorage` (`comum/api/httpClient.ts`) persiste token e expiração em `localStorage` (`scheduler.auth.token`, `scheduler.auth.expiraEm`), descartando tokens expirados.
* `httpClient` (Axios) usa `baseURL = VITE_API_URL ?? http://localhost:8080` e injeta `Authorization: Bearer <token>` em cada requisição.
* `extrairErroApi` (`comum/api/problemDetail.ts`) normaliza respostas RFC 7807 (`detail`/`title`/`erros`) e falhas de conexão para exibição nas telas.
* `usuarioService.buscarMinhasPunicoes()` consulta `GET /usuarios/me/punicoes` (`HistoricoPunicoesResponse`: `strikes` + `punicoes`). O `AppLayout` busca as punições ao montar: com `BLOQUEIO_TEMPORARIO`/`BLOQUEIO_PERMANENTE` ativo (`ativa === true`), substitui dashboard/sidebar pela `ContaBloqueada` (tipo, motivo, expiração pt-BR ou "por tempo indeterminado", botão **Sair**); com `LIMITACAO` ativa, exibe o banner dismissível `NotificacaoPunicoes` (advertências não aparecem no banner). Falhas de API são silenciosas e não bloqueiam a navegação.
* `notificacaoService` (`notificacao/servicos`): `listarMinhas()` (`GET /usuarios/me/notificacoes`, + `naoLidas`), `marcarComoLida(id)` e `marcarTodasComoLidas()`. O `SinoNotificacoes` (header, ao lado de "Sair") exibe badge de não lidas, painel com "Já li" por item e "Marcar todas como lidas"; erros são silenciosos.
* **Workers de segundo plano (`comum/hooks`)** — sem F5: `useWorkerPolling(tarefa, ativo, intervaloMs=20s)` é o worker genérico (polling periódico apenas com a aba visível, atualização imediata em `visibilitychange`/`focus`, limpeza de timers/listeners no unmount e engole erros). Sobre ele: `useNotificacoesWorker()` mantém o sino/badge atualizados e `useEstadoPunicaoWorker()` mantém `bloqueioAtivo`/`limitacoesAtivas` derivados de `GET /usuarios/me/punicoes` — o `AppLayout` troca sozinho para a `ContaBloqueada` quando um bloqueio aparece e o banner de `LIMITACAO` acompanha perdões/revogações em tempo real. Ambos só pollam com o usuário autenticado.
* `comum/utils/punicoes.ts`: labels pt-BR (tipo/restrição/status), formatação de datas e helpers de enforcement reutilizados por banner, páginas e páginas de organização (`bloqueiosAtivos`, `restricoesAtivas`, `podeRevogarOuPerdoar`).

## Rotas, guards e layouts

Rotas declaradas em `App.tsx`:

| Rota | Componente | Proteção |
|------|------------|----------|
| `/login`, `/registrar` | `LoginPage`, `RegistroPage` | `RotaPublica` |
| `/perfil` | `PerfilPage` | `RotaPrivada` + `AppLayout` |
| `/punicoes` | `MinhasPunicoesPage` (strikes + histórico) | `RotaPrivada` + `AppLayout` |
| `/organizacoes` | `MinhasOrganizacoesPage` | `RotaPrivada` + `AppLayout` |
| `/convites` | `MeusConvitesPage` | `RotaPrivada` + `AppLayout` |
| `/organizacoes/:organizacaoId` | `OrganizacaoLayout` (index: `OrganizacaoDetalhesPage`) | `RotaPrivada` + `AppLayout` |
| `/organizacoes/:organizacaoId/membros` | `OrganizacaoMembrosPage` | idem |
| `/organizacoes/:organizacaoId/convites` | `OrganizacaoConvitesPage` | idem |
| `/organizacoes/:organizacaoId/auditoria` | `OrganizacaoAuditoriaPage` | idem |
| `/organizacoes/:organizacaoId/punicoes` | `OrganizacaoPunicoesPage` (strikes + histórico) | idem |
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

* `AppLayout`: busca as punições do usuário ao montar. Com bloqueio ativo, renderiza exclusivamente a `ContaBloqueada` (sem sidebar/dashboard). Caso normal: sidebar com seções "Minha Conta" (Perfil, Minhas Organizações, Meus Convites, **Punições**) e "Administração" exibida conforme papéis (Usuários/Organizações para admin global, Punições somente `SYSADMIN`/`OPERADOR`, Sistema somente `SYSADMIN`), header com nome do usuário, **sino de notificações** e botão "Sair"; banner de `LIMITACAO` ativas abaixo do header.
* `OrganizacaoLayout`: carrega os detalhes da organização (`GET /organizacoes/{id}`) e suas punições (`GET /organizacoes/{id}/punicoes`; falha é tolerada — ex.: membro sem permissão de leitura). Com punição ativa (`LIMITACAO` ou `BLOQUEIO_*`), exibe o `ModalPunicaoOrganizacao` (dispensável) resumindo tipo/restrição/motivo/expiração. Cabeçalho com status, badge "Somente leitura" + botão "Sair da organização" desabilitado quando há bloqueio, e abas "Visão Geral", "Membros", "Convites", "Auditoria" e **"Punições"**. Compartilha via `Outlet` context: `organizacao`, `recarregar`, `bloqueioAtivo` e `restricoesAtivas` — as páginas filhas usam esse contexto para desabilitar ações (ver abaixo).

## Páginas implementadas

* **Auth:** `LoginPage` (e-mail/senha, validação Zod, erro RFC 7807, redireciona a `/perfil`) e `RegistroPage` (nome, sobrenome, e-mail, senha; trata `409` e erros por campo; redireciona a `/login` com mensagem de sucesso).
* **Perfil:** `PerfilPage` exibe nome, e-mail, status, papéis globais traduzidos e data de cadastro do usuário autenticado.
* **Organizações:** `MinhasOrganizacoesPage` lista organizações do usuário com filtros `nome`/`papel`, criação rápida e navegação para os detalhes; `OrganizacaoDetalhesPage` exibe informações e permite renomear e excluir logicamente (confirmação de senha) conforme permissões — renomeação desabilitada com `LIMITACAO`/`EDITAR_DADOS_ORGANIZACAO` e exclusão desabilitada com bloqueio ativo; `OrganizacaoLayout` oferece saída da organização.
* **Convites:** `MeusConvitesPage` lista convites pendentes e permite aceitar/recusar; `OrganizacaoConvitesPage` lista convites com filtro de status, envia novos convites (e-mail + papel) e cancela convites pendentes — envio desabilitado com `LIMITACAO`/`ENVIAR_CONVITES`; cancelamento desabilitado com bloqueio ativo.
* **Membros:** `OrganizacaoMembrosPage` lista membros com filtro por termo/papel, altera papéis, remove membros e transfere posse (senha atual + seleção de membro) — todas as ações desabilitadas com bloqueio ativo (modo somente leitura).
* **Auditoria:** `OrganizacaoAuditoriaPage` exibe o histórico de ações da organização.
* **Punições:** `MinhasPunicoesPage` (`/punicoes`) e `OrganizacaoPunicoesPage` (aba da organização) exibem o contador de **strikes** e o histórico completo via `HistoricoPunicoesLista` (tipo, restrição, motivo, status `ATIVA`/`PERDOADA`/`REVOGADA`, datas e motivos de perdão/revogação).
* **Administração Global:** `AdminUsuariosPage` (listagem paginada com filtros `termo`, `status`, `papel`; IAM embutido temporário: modais de **criação** de usuário — `SYSADMIN`/`OPERADOR` —, **edição** de nome/sobrenome e **gestão de papéis** visível apenas para `SYSADMIN`, com rótulos pt-BR via `comum/utils/papeis.ts`), `AdminOrganizacoesPage` (listagem paginada com filtros `nome`/`status`, restauração de organizações excluídas e **renomeação** para `SYSADMIN`/`OPERADOR`), `AdminPunicoesPage` (consulta de histórico por alvo via `GET /admin/punicoes`, aplicação de punições com modais `SeletorUsuarioModal`/`SeletorOrganizacaoModal`; **Revogar** e **Perdoar** — ambos com motivo inline — exibidos apenas para `LIMITACAO`/`BLOQUEIO_*` ativas; advertências não oferecem nenhuma das duas ações) e `AdminSistemaPage` (status do sistema, banco e estatísticas, exclusiva para `SYSADMIN`). O IAM embutido é temporário e não expõe exclusões (ver README).

Serviços: `usuarioService` (`/auth/registrar`, `/auth/login`, `/usuarios/me`, `/usuarios/me/punicoes`), `notificacaoService` (`/usuarios/me/notificacoes`), `organizacaoService` (organizações, membros, convites, auditoria, punições da organização) e `adminService` (usuários, organizações, punições — aplicar/revogar/perdoar —, sistema) consomem exclusivamente os endpoints implementados no backend.
