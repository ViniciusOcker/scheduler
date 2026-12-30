import { useCallback, useEffect, useState } from 'react';
import { extrairErroApi } from '../../comum/api/problemDetail';
import { useAuth } from '../../comum/contextos/AuthContext';
import { adminService } from '../servicos/adminService';
import type {
  CheckSystemResponse,
  IntegridadeCorrecaoResponse,
  ManutencaoCicloVidaResponse,
} from '../tipos/admin.types';

const ROTULOS_TIPO_MANUTENCAO: Record<string, string> = {
  inativados: 'Inativados',
  purgados: 'Purgados',
  excluidasLogicamente: 'Excluídas logicamente',
  purgadas: 'Purgadas',
};

function formatarDataHora(iso: string | null): string {
  if (!iso) return '—';
  return new Date(iso).toLocaleString('pt-BR');
}

export function AdminSistemaPage() {
  const { usuario } = useAuth();
  const isSysAdmin = usuario?.papeisGlobais?.includes('SYSADMIN') ?? false;

  const [dados, setDados] = useState<CheckSystemResponse | null>(null);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState<string | null>(null);
  const [sucesso, setSucesso] = useState<string | null>(null);
  const [executando, setExecutando] = useState<
    'dry-run' | 'corrigir' | 'usuarios' | 'organizacoes' | null
  >(null);
  const [ultimaCorrecao, setUltimaCorrecao] = useState<IntegridadeCorrecaoResponse | null>(null);
  const [ultimaManutencao, setUltimaManutencao] = useState<ManutencaoCicloVidaResponse | null>(null);

  const carregar = useCallback(async () => {
    if (!isSysAdmin) {
      setCarregando(false);
      return;
    }

    setCarregando(true);
    setErro(null);
    try {
      const resposta = await adminService.checkSystem();
      setDados(resposta);
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setCarregando(false);
    }
  }, [isSysAdmin]);

  useEffect(() => {
    carregar();
  }, [carregar]);

  if (!isSysAdmin) {
    return (
      <section className="card" style={{ maxWidth: '100%' }}>
        <div className="alerta alerta-erro">
          Acesso restrito a administradores do sistema (SYSADMIN).
        </div>
      </section>
    );
  }

  async function executarDryRun() {
    setExecutando('dry-run');
    setErro(null);
    setSucesso(null);
    try {
      const resposta = await adminService.corrigirIntegridade(true);
      setUltimaCorrecao(resposta);
      setSucesso(
        `Diagnóstico concluído: ${resposta.antes.totalAnomalias} anomalia(s) encontradas. Nenhuma correção foi aplicada (dry-run).`
      );
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setExecutando(null);
    }
  }

  async function aplicarCorrecoes() {
    setExecutando('corrigir');
    setErro(null);
    setSucesso(null);
    try {
      const resposta = await adminService.corrigirIntegridade(false);
      setUltimaCorrecao(resposta);
      const total = Object.values(resposta.correcoesAplicadas).reduce((soma, qtd) => soma + qtd, 0);
      setSucesso(
        total > 0
          ? `Correções aplicadas: ${total} item(ns) corrigido(s).`
          : 'Nenhuma correção automática era necessária.'
      );
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setExecutando(null);
    }
  }

  async function executarManutencao(tipo: 'usuarios' | 'organizacoes') {
    setExecutando(tipo);
    setErro(null);
    setSucesso(null);
    try {
      const resposta =
        tipo === 'usuarios'
          ? await adminService.executarManutencaoUsuarios()
          : await adminService.executarManutencaoOrganizacoes();
      setUltimaManutencao(resposta);
      setSucesso(
        `Ciclo de vida de ${tipo === 'usuarios' ? 'usuários' : 'organizações'} executado: ${resposta.itensProcessados} item(ns) processado(s).`
      );
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setExecutando(null);
    }
  }

  const migracoes = dados?.migracoes;
  const integridade = dados?.integridade;

  return (
    <section className="card" style={{ maxWidth: '100%' }}>
      <div className="topo-perfil">
        <div>
          <h2>Status do Sistema</h2>
          <p className="subtitulo" style={{ marginBottom: 0 }}>
            Migrações/schema, integridade de dados e manutenção. Métricas de
            disponibilidade e desempenho ficam na stack de observabilidade
            (Prometheus/Loki/Grafana).
          </p>
        </div>
        <button
          type="button"
          className="btn-secundario"
          onClick={carregar}
          disabled={carregando}
        >
          {carregando ? 'Verificando...' : 'Atualizar'}
        </button>
      </div>

      {erro && <div className="alerta alerta-erro" role="alert">{erro}</div>}
      {sucesso && <div className="alerta alerta-sucesso" role="status">{sucesso}</div>}

      {carregando && !dados ? (
        <p className="estado-carregando">Verificando sistema...</p>
      ) : dados ? (
        <div style={{ display: 'grid', gap: '1.5rem' }}>
          {/* ----------------------------------------------------------
              Pilar 1 — Migrações e schema (Liquibase)
          ---------------------------------------------------------- */}
          <section aria-label="Migrações e schema">
            <div className="topo-perfil" style={{ marginBottom: '0.75rem' }}>
              <h3 style={{ margin: 0 }}>Migrações e Schema</h3>
              <span
                className={
                  migracoes?.status === 'EM_DIA' ? 'badge-status' : 'badge-status badge-punicao-perdoada'
                }
                style={migracoes?.status === 'EM_DIA' ? undefined : {
                  background: 'var(--cor-aviso-bg)',
                  borderColor: 'var(--cor-aviso-borda)',
                  color: 'var(--cor-aviso-texto)',
                }}
              >
                {migracoes?.status === 'EM_DIA'
                  ? 'Em dia'
                  : migracoes?.status === 'ALERTA'
                    ? 'Atenção'
                    : 'Falhas'}
              </span>
            </div>

            {migracoes && (
              <>
                <div
                  style={{
                    display: 'grid',
                    gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))',
                    gap: '0.75rem',
                    marginBottom: '0.75rem',
                  }}
                >
                  <div className="metrica-card">
                    <span className="metrica-label">Changesets aplicados</span>
                    <strong className="metrica-valor">{migracoes.totalChangesets}</strong>
                  </div>
                  <div className="metrica-card">
                    <span className="metrica-label">Pendentes</span>
                    <strong className="metrica-valor">{migracoes.pendentes.length}</strong>
                  </div>
                </div>

                {migracoes.bloqueado && (
                  <div className="alerta alerta-erro">
                    Execução de migração interrompida: trava ativa no banco
                    (databasechangeloglock). Verifique o banco antes de nova
                    subida da aplicação.
                  </div>
                )}
                {migracoes.checksumMensagem && (
                  <div className="alerta alerta-aviso">
                    Checksum/drift detectado pelo Liquibase:{' '}
                    {migracoes.checksumMensagem}
                  </div>
                )}
                {migracoes.pendentes.length > 0 && (
                  <div className="alerta alerta-aviso">
                    Changesets pendentes de aplicação:{' '}
                    {migracoes.pendentes.join(', ')}
                  </div>
                )}

                {migracoes.ultimoChangeset ? (
                  <p style={{ fontSize: '0.82rem', color: 'var(--cor-texto-secundario)' }}>
                    Último changeset:{' '}
                    <strong>{migracoes.ultimoChangeset.id}</strong> ({migracoes.ultimoChangeset.autor})
                    {' — '}{migracoes.ultimoChangeset.arquivo}
                    {' — '}{formatarDataHora(migracoes.ultimoChangeset.dataExecucao)}
                  </p>
                ) : (
                  <p style={{ fontSize: '0.82rem', color: 'var(--cor-texto-secundario)' }}>
                    Nenhum changeset aplicado ainda.
                  </p>
                )}
              </>
            )}
          </section>

          {/* ----------------------------------------------------------
              Pilar 2 — Integridade de dados
          ---------------------------------------------------------- */}
          <section aria-label="Integridade de dados">
            <div className="topo-perfil" style={{ marginBottom: '0.75rem' }}>
              <h3 style={{ margin: 0 }}>Integridade de Dados</h3>
              <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center' }}>
                <span
                  className="badge-status"
                  style={integridade?.status === 'OK' ? undefined : {
                    background: 'var(--cor-erro-bg)',
                    borderColor: 'var(--cor-erro-borda)',
                    color: 'var(--cor-erro-texto)',
                  }}
                >
                  {integridade?.status === 'OK' ? 'OK' : 'Atenção'}
                </span>
                <button
                  type="button"
                  className="btn-secundario"
                  onClick={executarDryRun}
                  disabled={executando !== null}
                >
                  {executando === 'dry-run' ? 'Diagnosticando...' : 'Dry-run'}
                </button>
                <button
                  type="button"
                  className="btn-primario"
                  style={{ width: 'auto', marginTop: 0 }}
                  onClick={aplicarCorrecoes}
                  disabled={executando !== null}
                >
                  {executando === 'corrigir' ? 'Corrigindo...' : 'Aplicar correções'}
                </button>
              </div>
            </div>

            {integridade && (
              <>
                <p style={{ fontSize: '0.85rem', color: 'var(--cor-texto-secundario)' }}>
                  {integridade.totalAnomalias} anomalia(s) detectada(s) em{' '}
                  {formatarDataHora(integridade.verificadaEm)}. Somente anomalias
                  com correção segura são aplicadas pelo botão acima; as
                  demais exigem decisão de negócio ou o job de ciclo de vida.
                </p>

                {integridade.anomalias.length > 0 ? (
                  <div className="table-wrapper">
                    <table className="tabela-admin">
                      <thead>
                        <tr>
                          <th>Tipo</th>
                          <th>Quantidade</th>
                          <th>Alvos</th>
                        </tr>
                      </thead>
                      <tbody>
                        {integridade.anomalias.map((anomalia) => (
                          <tr key={anomalia.tipo}>
                            <td>
                              <strong>{anomalia.descricao}</strong>
                              <div className="tabela-celula-suave">{anomalia.tipo}</div>
                            </td>
                            <td>{anomalia.quantidade}</td>
                            <td className="tabela-celula-datas">
                              {anomalia.alvos.map((alvo) => (
                                <span key={alvo}>{alvo}</span>
                              ))}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                ) : (
                  <p>Nenhuma anomalia de integridade detectada.</p>
                )}

                {ultimaCorrecao && (
                  <div
                    style={{
                      marginTop: '0.75rem',
                      padding: '0.75rem 1rem',
                      border: '1px solid var(--cor-borda)',
                      borderRadius: 'var(--raio-md)',
                      background: 'var(--cor-superficie-elevada)',
                      fontSize: '0.85rem',
                    }}
                  >
                    {ultimaCorrecao.dryRun ? (
                      <span>
                        Última verificação (dry-run):{' '}
                        {ultimaCorrecao.antes.totalAnomalias} anomalia(s) diagnosticadas,
                        nenhuma correção aplicada.
                      </span>
                    ) : (
                      <span>
                        Última correção aplicada em{' '}
                        {formatarDataHora(ultimaCorrecao.executadaEm)}:{' '}
                        {Object.keys(ultimaCorrecao.correcoesAplicadas).length > 0
                          ? Object.entries(ultimaCorrecao.correcoesAplicadas)
                              .map(([tipo, quantidade]) => `${tipo}: ${quantidade}`)
                              .join(' · ')
                          : 'nenhum item corrigido'}
                        {ultimaCorrecao.depois
                          ? ` · estado após: ${ultimaCorrecao.depois.totalAnomalias} anomalia(s)`
                          : ''}
                      </span>
                    )}
                  </div>
                )}
              </>
            )}
          </section>

          {/* ----------------------------------------------------------
              Pilar 3 — Manutenção (jobs de ciclo de vida)
          ---------------------------------------------------------- */}
          <section aria-label="Manutenção">
            <div className="topo-perfil" style={{ marginBottom: '0.75rem' }}>
              <h3 style={{ margin: 0 }}>Manutenção</h3>
              <div style={{ display: 'flex', gap: '0.5rem' }}>
                <button
                  type="button"
                  className="btn-secundario"
                  onClick={() => executarManutencao('usuarios')}
                  disabled={executando !== null}
                >
                  {executando === 'usuarios'
                    ? 'Executando...'
                    : 'Ciclo de vida de usuários'}
                </button>
                <button
                  type="button"
                  className="btn-secundario"
                  onClick={() => executarManutencao('organizacoes')}
                  disabled={executando !== null}
                >
                  {executando === 'organizacoes'
                    ? 'Executando...'
                    : 'Ciclo de vida de organizações'}
                </button>
              </div>
            </div>

            <p style={{ fontSize: '0.85rem', color: 'var(--cor-texto-secundario)' }}>
              Executa manualmente os jobs agendados: inativação/exclusão lógica
              por 180 dias de inatividade e purga física após a janela de 30
              dias. Cada execução fica registrada na auditoria (logs
              estruturados).
            </p>

            {ultimaManutencao && (
              <div
                style={{
                  marginTop: '0.75rem',
                  padding: '0.75rem 1rem',
                  border: '1px solid var(--cor-borda)',
                  borderRadius: 'var(--raio-md)',
                  background: 'var(--cor-superficie-elevada)',
                  fontSize: '0.85rem',
                }}
              >
                Última execução ({ultimaManutencao.tipo === 'USUARIOS' ? 'usuários' : 'organizações'}):{' '}
                {ultimaManutencao.itensProcessados} item(ns) —{' '}
                {Object.entries(ultimaManutencao.resumo)
                  .map(
                    ([chave, valor]) =>
                      `${ROTULOS_TIPO_MANUTENCAO[chave] ?? chave}: ${valor}`
                  )
                  .join(' · ')}
                {' · '}{formatarDataHora(ultimaManutencao.executadaEm)}
              </div>
            )}
          </section>

          {/* ----------------------------------------------------------
              Estatísticas da plataforma
          ---------------------------------------------------------- */}
          <section aria-label="Estatísticas da plataforma">
            <h3 style={{ marginBottom: '0.75rem' }}>Estatísticas da Plataforma</h3>
            <div
              style={{
                display: 'grid',
                gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))',
                gap: '0.75rem',
              }}
            >
              <div className="metrica-card">
                <span className="metrica-label">Usuários Ativos</span>
                <strong className="metrica-valor">{dados.estatisticas.usuariosAtivos}</strong>
              </div>
              <div className="metrica-card">
                <span className="metrica-label">Usuários Inativos</span>
                <strong className="metrica-valor">{dados.estatisticas.usuariosInativos}</strong>
              </div>
              <div className="metrica-card">
                <span className="metrica-label">Usuários Excluídos</span>
                <strong className="metrica-valor">{dados.estatisticas.usuariosExcluidos}</strong>
              </div>
              <div className="metrica-card">
                <span className="metrica-label">Organizações Ativas</span>
                <strong className="metrica-valor">{dados.estatisticas.organizacoesAtivas}</strong>
              </div>
              <div className="metrica-card">
                <span className="metrica-label">Organizações Excluídas</span>
                <strong className="metrica-valor">{dados.estatisticas.organizacoesExcluidas}</strong>
              </div>
            </div>
          </section>

          <div style={{ fontSize: '0.78rem', color: 'var(--cor-texto-suave)' }}>
            Última verificação: {formatarDataHora(dados.timestamp)}
          </div>
        </div>
      ) : null}
    </section>
  );
}