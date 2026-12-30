import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { extrairErroApi } from '../../comum/api/problemDetail';
import { useAuth } from '../../comum/contextos/AuthContext';
import { EmailMascarado } from '../../comum/componentes/EmailMascarado';
import { adminService } from '../servicos/adminService';
import type {
  AdminOrganizacaoResponse,
  StatusOrganizacao,
} from '../tipos/admin.types';

export function AdminOrganizacoesPage() {
  const { usuario } = useAuth();
  const [organizacoes, setOrganizacoes] = useState<AdminOrganizacaoResponse[]>([]);
  const [nome, setNome] = useState('');
  const [statusFiltro, setStatusFiltro] = useState<StatusOrganizacao | ''>('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [carregando, setCarregando] = useState(true);
  const [restaurandoId, setRestaurandoId] = useState<string | null>(null);
  const [erro, setErro] = useState<string | null>(null);
  const [sucesso, setSucesso] = useState<string | null>(null);

  // IAM embutido (temporario): renomeacao de organizacao pela administracao
  const [orgEmRenomeacao, setOrgEmRenomeacao] = useState<AdminOrganizacaoResponse | null>(null);
  const [novoNomeOrg, setNovoNomeOrg] = useState('');
  const [salvandoRenomeacao, setSalvandoRenomeacao] = useState(false);

  const podeOperar =
    usuario?.papeisGlobais?.some(
      (p) => p === 'SYSADMIN' || p === 'OPERADOR'
    ) ?? false;

  const carregar = useCallback(async () => {
    setCarregando(true);
    setErro(null);
    try {
      const pagina = await adminService.listarOrganizacoes({
        nome,
        status: statusFiltro,
        page,
        size: 20,
        sort: 'nome',
      });
      setOrganizacoes(pagina.content);
      setTotalPages(pagina.totalPages);
      setTotalElements(pagina.totalElements);
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setCarregando(false);
    }
  }, [nome, statusFiltro, page]);

  useEffect(() => {
    carregar();
  }, [carregar]);

  async function handleRestaurar(orgId: string) {
    setRestaurandoId(orgId);
    setErro(null);
    setSucesso(null);
    try {
      await adminService.restaurarOrganizacao(orgId);
      setSucesso('Organização restaurada com sucesso.');
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setRestaurandoId(null);
    }
  }

  function abrirRenomeacao(org: AdminOrganizacaoResponse) {
    setOrgEmRenomeacao(org);
    setNovoNomeOrg(org.nome);
    setErro(null);
    setSucesso(null);
  }

  async function handleRenomear(e: React.FormEvent) {
    e.preventDefault();
    if (!orgEmRenomeacao || !novoNomeOrg.trim()) return;

    setSalvandoRenomeacao(true);
    setErro(null);
    setSucesso(null);
    try {
      await adminService.renomearOrganizacao(orgEmRenomeacao.id, {
        nome: novoNomeOrg.trim(),
      });
      setSucesso('Organização renomeada com sucesso.');
      setOrgEmRenomeacao(null);
      setNovoNomeOrg('');
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setSalvandoRenomeacao(false);
    }
  }

  return (
    <section className="card" style={{ maxWidth: '100%' }}>
      <div className="topo-perfil">
        <div>
          <h2>Organizações (Admin Global)</h2>
          <p className="subtitulo" style={{ marginBottom: 0 }}>
            Consulta global de organizações ({totalElements} registro
            {totalElements === 1 ? '' : 's'}).
          </p>
        </div>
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
          <label htmlFor="admin-org-filtro-nome">Buscar por nome</label>
          <input
            id="admin-org-filtro-nome"
            type="text"
            placeholder="Ex.: Clínica Vida"
            value={nome}
            onChange={(e) => {
              setNome(e.target.value);
              setPage(0);
            }}
          />
        </div>

        <div className="campo" style={{ width: '180px', marginBottom: 0 }}>
          <label htmlFor="admin-org-filtro-status">Status</label>
          <select
            id="admin-org-filtro-status"
            value={statusFiltro}
            onChange={(e) => {
              setStatusFiltro(e.target.value as StatusOrganizacao | '');
              setPage(0);
            }}
          >
            <option value="">Todos</option>
            <option value="ATIVA">Ativa</option>
            <option value="EXCLUIDA">Excluída</option>
          </select>
        </div>
      </div>

      {carregando ? (
        <p className="estado-carregando">Carregando organizações...</p>
      ) : organizacoes.length === 0 ? (
        <p className="subtitulo">Nenhuma organização encontrada.</p>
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
            {organizacoes.map((org) => (
              <li
                key={org.id}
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
                  <strong>{org.nome}</strong>
                  <div style={{ fontSize: '0.85rem', color: 'var(--cor-texto-suave)' }}>
                    Dono: <EmailMascarado email={org.donoEmail} />
                  </div>
                  <div
                    style={{
                      fontSize: '0.78rem',
                      color: 'var(--cor-texto-secundario)',
                      marginTop: '0.25rem',
                    }}
                  >
                    Criada em: {new Date(org.criadoEm).toLocaleString('pt-BR')} • Última
                    atividade: {new Date(org.ultimaAtividadeEm).toLocaleString('pt-BR')}
                    {org.excluidaEm
                      ? ` • Excluída em: ${new Date(org.excluidaEm).toLocaleString('pt-BR')}`
                      : ''}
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
                  <span className="badge-status">{org.status}</span>
                  {podeOperar && org.status !== 'EXCLUIDA' && (
                    <button
                      type="button"
                      className="btn-secundario"
                      style={{ padding: '0.5rem 0.95rem' }}
                      onClick={() => abrirRenomeacao(org)}
                    >
                      Renomear
                    </button>
                  )}
                  {podeOperar && (
                    <Link
                      to={`/admin/punicoes?tipoAlvo=ORGANIZACAO&alvoId=${org.id}`}
                      className="btn-secundario"
                    >
                      Punições
                    </Link>
                  )}
                  {podeOperar && org.status === 'EXCLUIDA' && (
                    <button
                      type="button"
                      className="btn-primario"
                      style={{ width: 'auto', marginTop: 0, padding: '0.5rem 0.95rem' }}
                      disabled={restaurandoId === org.id}
                      onClick={() => handleRestaurar(org.id)}
                    >
                      {restaurandoId === org.id ? 'Restaurando...' : 'Restaurar'}
                    </button>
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

      {orgEmRenomeacao && (
        <div
          className="modal-overlay"
          onClick={() => setOrgEmRenomeacao(null)}
          role="presentation"
        >
          <div
            className="modal-card"
            onClick={(e) => e.stopPropagation()}
            role="dialog"
            aria-modal="true"
            aria-label="Renomear organização"
          >
            <h3 style={{ marginTop: 0 }}>Renomear organização</h3>
            <p className="subtitulo" style={{ marginTop: 0 }}>
              Alterando o nome de <strong>{orgEmRenomeacao.nome}</strong>. A ação é
              auditada pela administração global.
            </p>
            <form onSubmit={handleRenomear}>
              <div className="campo">
                <label htmlFor="admin-org-renomear-nome">Novo nome</label>
                <input
                  id="admin-org-renomear-nome"
                  type="text"
                  required
                  minLength={2}
                  maxLength={150}
                  value={novoNomeOrg}
                  onChange={(e) => setNovoNomeOrg(e.target.value)}
                  placeholder="Ex.: Clínica Vida"
                />
              </div>
              <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end' }}>
                <button
                  type="button"
                  className="btn-secundario"
                  onClick={() => setOrgEmRenomeacao(null)}
                  disabled={salvandoRenomeacao}
                >
                  Cancelar
                </button>
                <button
                  type="submit"
                  className="btn-primario"
                  style={{ width: 'auto', marginTop: 0 }}
                  disabled={salvandoRenomeacao || !novoNomeOrg.trim()}
                >
                  {salvandoRenomeacao ? 'Salvando...' : 'Salvar nome'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </section>
  );
}