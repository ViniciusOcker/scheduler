import { useCallback, useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useNavigate, useParams } from 'react-router-dom';
import { extrairErroApi } from '../../comum/api/problemDetail';
import type { HistoricoPunicoesResponse } from '../../usuario/tipos/usuario.types';
import type { RestricaoFuncional } from '../../usuario/tipos/usuario.types';
import { bloqueiosAtivos, restricoesAtivas } from '../../comum/utils/punicoes';
import { organizacaoService } from '../servicos/organizacaoService';
import { ModalPunicaoOrganizacao } from '../componentes/ModalPunicaoOrganizacao';
import type { OrganizacaoDetalheResponse } from '../tipos/organizacao.types';

export interface OrganizacaoOutletContext {
  organizacao: OrganizacaoDetalheResponse;
  recarregar: () => Promise<void>;
  /** Bloqueio (BLOQUEIO_TEMPORARIO/PERMANENTE) ativo: organizacao em modo somente leitura. */
  bloqueioAtivo: boolean;
  /** Restricoes funcionais ativas (LIMITACAO): acoes correspondentes desabilitadas. */
  restricoesAtivas: Set<RestricaoFuncional>;
}

export function OrganizacaoLayout() {
  const { organizacaoId } = useParams<{ organizacaoId: string }>();
  const navigate = useNavigate();
  const [organizacao, setOrganizacao] = useState<OrganizacaoDetalheResponse | null>(null);
  const [carregando, setCarregando] = useState(true);
  const [saindo, setSaindo] = useState(false);
  const [erro, setErro] = useState<string | null>(null);
  const [punicoes, setPunicoes] = useState<HistoricoPunicoesResponse | null>(null);
  const [modalPunicaoVisivel, setModalPunicaoVisivel] = useState(true);

  const carregar = useCallback(async () => {
    if (!organizacaoId) return;
    setCarregando(true);
    setErro(null);
    try {
      const dados = await organizacaoService.buscarPorId(organizacaoId);
      setOrganizacao(dados);
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setCarregando(false);
    }
  }, [organizacaoId]);

  // Punicoes da organizacao: falha (ex.: membro sem permissao de leitura) nao
  // bloqueia o layout — o enforcement de acoes se aplica a dono/gerencia.
  const carregarPunicoes = useCallback(async () => {
    if (!organizacaoId) return;
    try {
      const dados = await organizacaoService.buscarPunicoesOrganizacao(organizacaoId);
      setPunicoes(dados);
    } catch {
      setPunicoes(null);
    }
  }, [organizacaoId]);

  useEffect(() => {
    carregar();
    carregarPunicoes();
  }, [carregar, carregarPunicoes]);

  const punicoesAtivas = (punicoes?.punicoes ?? []).filter((punicao) => punicao.ativa);
  const bloqueios = bloqueiosAtivos(punicoesAtivas);
  const restricoes = restricoesAtivas(punicoesAtivas);
  const bloqueioAtivo = bloqueios.length > 0;

  async function handleSair() {
    if (!organizacao) return;
    setSaindo(true);
    setErro(null);
    try {
      await organizacaoService.sairDaOrganizacao(organizacao.id);
      navigate('/organizacoes');
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setSaindo(false);
    }
  }

  if (carregando) {
    return <p className="estado-carregando">Carregando organização...</p>;
  }

  if (erro || !organizacao) {
    return (
      <section className="card" style={{ maxWidth: '100%' }}>
        <div className="alerta alerta-erro">
          {erro ?? 'Organização não encontrada.'}
        </div>
        <Link to="/organizacoes" className="btn-secundario">
          Voltar para Minhas Organizações
        </Link>
      </section>
    );
  }

  const deveExibirModalPunicao =
    modalPunicaoVisivel && (bloqueios.length > 0 || punicoesAtivas.some((p) => p.tipo === 'LIMITACAO'));

  return (
    <div className="org-layout">
      {deveExibirModalPunicao && (
        <ModalPunicaoOrganizacao
          punicoes={punicoesAtivas.filter(
            (punicao) =>
              punicao.tipo === 'LIMITACAO' ||
              punicao.tipo === 'BLOQUEIO_TEMPORARIO' ||
              punicao.tipo === 'BLOQUEIO_PERMANENTE'
          )}
          onFechar={() => setModalPunicaoVisivel(false)}
        />
      )}

      <div className="org-header card" style={{ maxWidth: '100%', marginBottom: '1rem', padding: '1.25rem 1.5rem' }}>
        <div className="topo-perfil" style={{ marginBottom: '0.75rem' }}>
          <div>
            <Link to="/organizacoes" style={{ fontSize: '0.85rem', color: '#64748b', textDecoration: 'none' }}>
              ← Minhas Organizações
            </Link>
            <h2 style={{ marginTop: '0.25rem' }}>{organizacao.nome}</h2>
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
            {bloqueioAtivo && (
              <span className="badge-status badge-organizacao-bloqueada" title="Organização em modo somente leitura por punição ativa">
                Somente leitura
              </span>
            )}
            <span className="badge-status">{organizacao.status}</span>
            {!organizacao.ehDono && (
              <button
                type="button"
                className="btn-secundario"
                onClick={handleSair}
                disabled={saindo || bloqueioAtivo}
                title={bloqueioAtivo ? 'Organização em modo somente leitura (bloqueio ativo)' : undefined}
              >
                {saindo ? 'Saindo...' : 'Sair da organização'}
              </button>
            )}
          </div>
        </div>

        <nav className="org-tabs" style={{ display: 'flex', gap: '1rem', borderTop: '1px solid #e2e8f0', paddingTop: '0.75rem' }}>
          <NavLink end to={`/organizacoes/${organizacao.id}`} className={({ isActive }) => isActive ? 'org-tab active' : 'org-tab'}>
            Visão Geral
          </NavLink>
          <NavLink to={`/organizacoes/${organizacao.id}/membros`} className={({ isActive }) => isActive ? 'org-tab active' : 'org-tab'}>
            Membros
          </NavLink>
          <NavLink to={`/organizacoes/${organizacao.id}/convites`} className={({ isActive }) => isActive ? 'org-tab active' : 'org-tab'}>
            Convites
          </NavLink>
          <NavLink to={`/organizacoes/${organizacao.id}/auditoria`} className={({ isActive }) => isActive ? 'org-tab active' : 'org-tab'}>
            Auditoria
          </NavLink>
          <NavLink to={`/organizacoes/${organizacao.id}/punicoes`} className={({ isActive }) => isActive ? 'org-tab active' : 'org-tab'}>
            Punições
          </NavLink>
        </nav>
      </div>

      <Outlet context={{
        organizacao,
        recarregar: carregar,
        bloqueioAtivo,
        restricoesAtivas: restricoes,
      } satisfies OrganizacaoOutletContext} />
    </div>
  );
}