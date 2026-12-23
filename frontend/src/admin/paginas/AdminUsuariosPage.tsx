import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { extrairErroApi } from '../../comum/api/problemDetail';
import { useAuth } from '../../comum/contextos/AuthContext';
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

  const [usuarios, setUsuarios] = useState<AdminUsuarioResponse[]>([]);
  const [termo, setTermo] = useState('');
  const [statusFiltro, setStatusFiltro] = useState<StatusUsuario | ''>('');
  const [papelFiltro, setPapelFiltro] = useState<PapelGlobal | ''>('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState<string | null>(null);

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
      </div>

      {erro && <div className="alerta alerta-erro">{erro}</div>}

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
    </section>
  );
}