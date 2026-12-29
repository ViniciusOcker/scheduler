import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { extrairErroApi } from '../../comum/api/problemDetail';
import { useAuth } from '../../comum/contextos/AuthContext';
import {
  PAPEIS_GLOBAIS,
  LABEL_PAPEL_GLOBAL,
  alternarPapel,
} from '../../comum/utils/papeis';
import { adminService } from '../servicos/adminService';
import type {
  AdminUsuarioResponse,
  PapelGlobal,
  StatusUsuario,
} from '../tipos/admin.types';

export function AdminUsuariosPage() {
  const { usuario: usuarioLogado } = useAuth();
  const podeOperar =
    usuarioLogado?.papeisGlobais?.some(
      (p) => p === 'SYSADMIN' || p === 'OPERADOR'
    ) ?? false;
  // Gestao de papeis globais e restrita a SYSADMIN (mesma regra do SecurityConfig)
  const podeGerenciarPapeis =
    usuarioLogado?.papeisGlobais?.includes('SYSADMIN') ?? false;

  const [usuarios, setUsuarios] = useState<AdminUsuarioResponse[]>([]);
  const [termo, setTermo] = useState('');
  const [statusFiltro, setStatusFiltro] = useState<StatusUsuario | ''>('');
  const [papelFiltro, setPapelFiltro] = useState<PapelGlobal | ''>('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState<string | null>(null);
  const [sucesso, setSucesso] = useState<string | null>(null);

  // --- IAM embutido (temporario): criacao, edicao de dados e gestao de papeis ---
  const [modalCriarAberto, setModalCriarAberto] = useState(false);
  const [usuarioEmEdicao, setUsuarioEmEdicao] = useState<AdminUsuarioResponse | null>(null);
  const [usuarioEmPapeis, setUsuarioEmPapeis] = useState<AdminUsuarioResponse | null>(null);
  const [salvandoIam, setSalvandoIam] = useState(false);

  const [formCriar, setFormCriar] = useState({ nome: '', sobrenome: '', email: '', senha: '' });
  const [papeisCriacao, setPapeisCriacao] = useState<PapelGlobal[]>([]);
  const [formEditar, setFormEditar] = useState({ nome: '', sobrenome: '' });
  const [papeisSelecionados, setPapeisSelecionados] = useState<PapelGlobal[]>([]);

  const carregar = useCallback(async () => {
    setCarregando(true);
    setErro(null);
    try {
      const pagina = await adminService.listarUsuarios({
        termo,
        status: statusFiltro,
        papel: papelFiltro,
        page,
        size: 20,
        sort: 'nome',
      });
      setUsuarios(pagina.content);
      setTotalPages(pagina.totalPages);
      setTotalElements(pagina.totalElements);
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setCarregando(false);
    }
  }, [termo, statusFiltro, papelFiltro, page]);

  useEffect(() => {
    carregar();
  }, [carregar]);

  function handleResetarPagina<T>(setter: (valor: T) => void, valor: T) {
    setter(valor);
    setPage(0);
  }

  // ------------------------------------------------------- handlers do IAM admin

  function abrirCriacao() {
    setFormCriar({ nome: '', sobrenome: '', email: '', senha: '' });
    setPapeisCriacao([]);
    setErro(null);
    setSucesso(null);
    setModalCriarAberto(true);
  }

  async function handleCriar(e: FormEvent) {
    e.preventDefault();
    setSalvandoIam(true);
    setErro(null);
    setSucesso(null);
    try {
      await adminService.criarUsuario({
        nome: formCriar.nome.trim(),
        sobrenome: formCriar.sobrenome.trim(),
        email: formCriar.email.trim(),
        senha: formCriar.senha,
        papeis: papeisCriacao.length > 0 ? papeisCriacao : null,
      });
      setSucesso('Usuário criado com sucesso.');
      setModalCriarAberto(false);
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setSalvandoIam(false);
    }
  }

  function abrirEdicao(usuario: AdminUsuarioResponse) {
    setFormEditar({ nome: usuario.nome, sobrenome: usuario.sobrenome });
    setErro(null);
    setSucesso(null);
    setUsuarioEmEdicao(usuario);
  }

  async function handleEditar(e: FormEvent) {
    e.preventDefault();
    if (!usuarioEmEdicao) return;

    setSalvandoIam(true);
    setErro(null);
    setSucesso(null);
    try {
      await adminService.atualizarUsuario(usuarioEmEdicao.id, {
        nome: formEditar.nome.trim(),
        sobrenome: formEditar.sobrenome.trim(),
      });
      setSucesso('Dados do usuário atualizados com sucesso.');
      setUsuarioEmEdicao(null);
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setSalvandoIam(false);
    }
  }

  function abrirPapeis(usuario: AdminUsuarioResponse) {
    setPapeisSelecionados(
      PAPEIS_GLOBAIS.filter((papel) => usuario.papeisGlobais.includes(papel))
    );
    setErro(null);
    setSucesso(null);
    setUsuarioEmPapeis(usuario);
  }

  async function handlePapeis(e: FormEvent) {
    e.preventDefault();
    if (!usuarioEmPapeis) return;

    setSalvandoIam(true);
    setErro(null);
    setSucesso(null);
    try {
      // O papel base USUARIO e sempre enviado (o backend o mantem obrigatorio)
      const papeis = papeisSelecionados.includes('USUARIO')
        ? papeisSelecionados
        : ['USUARIO' as PapelGlobal, ...papeisSelecionados];
      await adminService.gerenciarPapeisUsuario(usuarioEmPapeis.id, { papeis });
      setSucesso('Papeis globais atualizados com sucesso.');
      setUsuarioEmPapeis(null);
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setSalvandoIam(false);
    }
  }

  return (
    <section className="card" style={{ maxWidth: '100%' }}>
      <div className="topo-perfil">
        <div>
          <h2>Usuários (Admin Global)</h2>
          <p className="subtitulo" style={{ marginBottom: 0 }}>
            Consulta global de contas cadastradas ({totalElements} registro
            {totalElements === 1 ? '' : 's'}).
          </p>
        </div>
        {podeOperar && (
          <button
            type="button"
            className="btn-primario"
            style={{ width: 'auto', marginTop: 0, padding: '0.6rem 1.25rem' }}
            onClick={abrirCriacao}
          >
            Novo usuário
          </button>
        )}
      </div>

      {erro && <div className="alerta alerta-erro">{erro}</div>}
      {sucesso && <div className="alerta alerta-sucesso">{sucesso}</div>}

      <div
        style={{
          display: 'flex',
          gap: '0.75rem',
          marginBottom: '1.25rem',
          flexWrap: 'wrap',
        }}
      >
        <div className="campo" style={{ flex: 1, minWidth: '220px', marginBottom: 0 }}>
          <label htmlFor="admin-filtro-termo">Buscar por nome ou e-mail</label>
          <input
            id="admin-filtro-termo"
            type="text"
            placeholder="Ex.: Maria ou maria@example.com"
            value={termo}
            onChange={(e) => handleResetarPagina(setTermo, e.target.value)}
          />
        </div>

        <div className="campo" style={{ width: '180px', marginBottom: 0 }}>
          <label htmlFor="admin-filtro-status">Status</label>
          <select
            id="admin-filtro-status"
            value={statusFiltro}
            onChange={(e) =>
              handleResetarPagina(setStatusFiltro, e.target.value as StatusUsuario | '')
            }
          >
            <option value="">Todos</option>
            <option value="ATIVO">Ativo</option>
            <option value="INATIVO">Inativo</option>
            <option value="EXCLUIDO">Excluído</option>
          </select>
        </div>

        <div className="campo" style={{ width: '180px', marginBottom: 0 }}>
          <label htmlFor="admin-filtro-papel">Papel Global</label>
          <select
            id="admin-filtro-papel"
            value={papelFiltro}
            onChange={(e) =>
              handleResetarPagina(setPapelFiltro, e.target.value as PapelGlobal | '')
            }
          >
            <option value="">Todos</option>
            <option value="USUARIO">Usuário</option>
            <option value="OPERADOR">Operador</option>
            <option value="AUDITOR">Auditor</option>
            <option value="SYSADMIN">SysAdmin</option>
          </select>
        </div>
      </div>

      {carregando ? (
        <p className="estado-carregando">Carregando usuários...</p>
      ) : usuarios.length === 0 ? (
        <p className="subtitulo">Nenhum usuário encontrado.</p>
      ) : (
        <>
          <ul
            style={{
              listStyle: 'none',
              padding: 0,
              margin: 0,
              display: 'grid',
              gap: '0.75rem',
            }}
          >
            {usuarios.map((usuario) => (
              <li
                key={usuario.id}
                style={{
                  border: '1px solid var(--cor-borda)',
                  background: 'var(--cor-superficie-elevada)',
                  borderRadius: 'var(--raio-md)',
                  padding: '1rem',
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  gap: '1rem',
                  flexWrap: 'wrap',
                }}
              >
                <div>
                  <strong>
                    {usuario.nome} {usuario.sobrenome}
                  </strong>
                  <div style={{ fontSize: '0.85rem', color: 'var(--cor-texto-suave)' }}>
                    {usuario.email}
                  </div>
                  <div
                    style={{
                      fontSize: '0.78rem',
                      color: 'var(--cor-texto-secundario)',
                      marginTop: '0.25rem',
                    }}
                  >
                    Criado em: {new Date(usuario.criadoEm).toLocaleString('pt-BR')} •
                    Alterado em: {new Date(usuario.alteradoEm).toLocaleString('pt-BR')}
                  </div>
                </div>

                <div
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    gap: '0.5rem',
                    flexWrap: 'wrap',
                  }}
                >
                  {usuario.papeisGlobais.map((papel) => (
                    <span
                      key={papel}
                      style={{
                        fontSize: '0.72rem',
                        fontWeight: 600,
                        padding: '0.2rem 0.6rem',
                        borderRadius: 'var(--raio-pill)',
                        border: '1px solid var(--cor-borda-forte)',
                        background: 'var(--cor-primaria-suave)',
                        color: 'var(--cor-primaria-texto)',
                      }}
                    >
                      {papel}
                    </span>
                  ))}
                  <span className="badge-status">{usuario.status}</span>
                  {podeOperar && (
                    <button
                      type="button"
                      className="btn-secundario"
                      style={{ padding: '0.5rem 0.95rem' }}
                      onClick={() => abrirEdicao(usuario)}
                    >
                      Editar
                    </button>
                  )}
                  {podeGerenciarPapeis && (
                    <button
                      type="button"
                      className="btn-secundario"
                      style={{ padding: '0.5rem 0.95rem' }}
                      onClick={() => abrirPapeis(usuario)}
                    >
                      Papeis
                    </button>
                  )}
                  {podeOperar && (
                    <Link
                      to={`/admin/punicoes?tipoAlvo=USUARIO&alvoId=${usuario.id}`}
                      className="btn-secundario"
                    >
                      Punições
                    </Link>
                  )}
                </div>
              </li>
            ))}
          </ul>

          {totalPages > 1 && (
            <div
              style={{
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                marginTop: '1.25rem',
                paddingTop: '1rem',
                borderTop: '1px solid var(--cor-borda)',
              }}
            >
              <button
                type="button"
                className="btn-secundario"
                disabled={page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
              >
                Anterior
              </button>
              <span style={{ fontSize: '0.85rem', color: 'var(--cor-texto-secundario)' }}>
                Página {page + 1} de {totalPages}
              </span>
              <button
                type="button"
                className="btn-secundario"
                disabled={page + 1 >= totalPages}
                onClick={() => setPage((p) => p + 1)}
              >
                Próxima
              </button>
            </div>
          )}
        </>
      )}

      {/* --- Modal: criar usuario (IAM embutido) --- */}
      {modalCriarAberto && (
        <div
          className="modal-overlay"
          onClick={() => setModalCriarAberto(false)}
          role="presentation"
        >
          <div
            className="modal-card"
            onClick={(e) => e.stopPropagation()}
            role="dialog"
            aria-modal="true"
            aria-label="Criar usuário"
          >
            <h3 style={{ marginTop: 0 }}>Novo usuário</h3>
            <p className="subtitulo" style={{ marginTop: 0 }}>
              Cria a conta com a senha inicial informada. Os papéis opcionais
              concedem acesso administrativo imediato; o papel base Usuário é
              sempre incluído.
            </p>
            <form onSubmit={handleCriar}>
              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '0.75rem' }}>
                <div className="campo">
                  <label htmlFor="iam-novo-nome">Nome</label>
                  <input
                    id="iam-novo-nome"
                    type="text"
                    required
                    maxLength={100}
                    value={formCriar.nome}
                    onChange={(e) => setFormCriar((f) => ({ ...f, nome: e.target.value }))}
                  />
                </div>
                <div className="campo">
                  <label htmlFor="iam-novo-sobrenome">Sobrenome</label>
                  <input
                    id="iam-novo-sobrenome"
                    type="text"
                    required
                    maxLength={150}
                    value={formCriar.sobrenome}
                    onChange={(e) => setFormCriar((f) => ({ ...f, sobrenome: e.target.value }))}
                  />
                </div>
              </div>
              <div className="campo">
                <label htmlFor="iam-novo-email">E-mail</label>
                <input
                  id="iam-novo-email"
                  type="email"
                  required
                  maxLength={255}
                  value={formCriar.email}
                  onChange={(e) => setFormCriar((f) => ({ ...f, email: e.target.value }))}
                />
              </div>
              <div className="campo">
                <label htmlFor="iam-novo-senha">Senha inicial (mínimo 8 caracteres)</label>
                <input
                  id="iam-novo-senha"
                  type="password"
                  required
                  minLength={8}
                  maxLength={100}
                  value={formCriar.senha}
                  onChange={(e) => setFormCriar((f) => ({ ...f, senha: e.target.value }))}
                />
              </div>
              <div className="campo">
                <label>Papés administrativos iniciais (opcional)</label>
                <GrupoPapeis
                  selecionados={papeisCriacao}
                  onAlternar={(papeis) => setPapeisCriacao(papeis)}
                  esconderUsuario
                />
              </div>
              <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end' }}>
                <button
                  type="button"
                  className="btn-secundario"
                  onClick={() => setModalCriarAberto(false)}
                  disabled={salvandoIam}
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  className="btn-primario"
                  style={{ width: 'auto', marginTop: 0 }}
                  disabled={salvandoIam}
                >
                  {salvandoIam ? 'Criando...' : 'Criar usuário'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* --- Modal: editar dados basicos (IAM embutido) --- */}
      {usuarioEmEdicao && (
        <div
          className="modal-overlay"
          onClick={() => setUsuarioEmEdicao(null)}
          role="presentation"
        >
          <div
            className="modal-card"
            onClick={(e) => e.stopPropagation()}
            role="dialog"
            aria-modal="true"
            aria-label="Editar usuário"
          >
            <h3 style={{ marginTop: 0 }}>Editar usuário</h3>
            <p className="subtitulo" style={{ marginTop: 0 }}>
              {usuarioEmEdicao.email} — apenas nome e sobrenome podem ser alterados
              por aqui.
            </p>
            <form onSubmit={handleEditar}>
              <div className="campo">
                <label htmlFor="iam-editar-nome">Nome</label>
                <input
                  id="iam-editar-nome"
                  type="text"
                  required
                  maxLength={100}
                  value={formEditar.nome}
                  onChange={(e) => setFormEditar((f) => ({ ...f, nome: e.target.value }))}
                />
              </div>
              <div className="campo">
                <label htmlFor="iam-editar-sobrenome">Sobrenome</label>
                <input
                  id="iam-editar-sobrenome"
                  type="text"
                  required
                  maxLength={150}
                  value={formEditar.sobrenome}
                  onChange={(e) => setFormEditar((f) => ({ ...f, sobrenome: e.target.value }))}
                />
              </div>
              <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end' }}>
                <button
                  type="button"
                  className="btn-secundario"
                  onClick={() => setUsuarioEmEdicao(null)}
                  disabled={salvandoIam}
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  className="btn-primario"
                  style={{ width: 'auto', marginTop: 0 }}
                  disabled={salvandoIam}
                >
                  {salvandoIam ? 'Salvando...' : 'Salvar'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* --- Modal: gerenciar papeis globais (somente SYSADMIN) --- */}
      {usuarioEmPapeis && (
        <div
          className="modal-overlay"
          onClick={() => setUsuarioEmPapeis(null)}
          role="presentation"
        >
          <div
            className="modal-card"
            onClick={(e) => e.stopPropagation()}
            role="dialog"
            aria-modal="true"
            aria-label="Gerenciar papéis globais"
          >
            <h3 style={{ marginTop: 0 }}>Papéis globais</h3>
            <p className="subtitulo" style={{ marginTop: 0 }}>
              {usuarioEmPapeis.nome} {usuarioEmPapeis.sobrenome} — o conjunto
              selecionado substitui os papéis atuais; o papel base Usuário é sempre
              mantido. Os novos papéis valem nos próximos logins.
            </p>
            <form onSubmit={handlePapeis}>
              <div className="campo">
                <GrupoPapeis
                  selecionados={papeisSelecionados}
                  onAlternar={(papeis) => setPapeisSelecionados(papeis)}
                />
              </div>
              <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end' }}>
                <button
                  type="button"
                  className="btn-secundario"
                  onClick={() => setUsuarioEmPapeis(null)}
                  disabled={salvandoIam}
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  className="btn-primario"
                  style={{ width: 'auto', marginTop: 0 }}
                  disabled={salvandoIam}
                >
                  {salvandoIam ? 'Salvando...' : 'Salvar papéis'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </section>
  );
}

interface GrupoPapeisProps {
  selecionados: PapelGlobal[];
  onAlternar: (papeis: PapelGlobal[]) => void;
  /** Oculta o papel base USUARIO (formulário de criação: ele é implícito). */
  esconderUsuario?: boolean;
}

function GrupoPapeis({ selecionados, onAlternar, esconderUsuario = false }: GrupoPapeisProps) {
  const papeis = esconderUsuario
    ? PAPEIS_GLOBAIS.filter((papel) => papel !== 'USUARIO')
    : PAPEIS_GLOBAIS;

  return (
    <div className="papeis-grade" role="group" aria-label="Papéis globais">
      {papeis.map((papel) => {
        const marcado = selecionados.includes(papel);
        return (
          <label key={papel} className="papeis-item">
            <input
              type="checkbox"
              checked={marcado}
              onChange={() => onAlternar(alternarPapel(selecionados, papel))}
            />
            <span>{LABEL_PAPEL_GLOBAL[papel]}</span>
          </label>
        );
      })}
    </div>
  );
}