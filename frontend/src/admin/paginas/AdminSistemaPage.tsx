import { useCallback, useEffect, useState } from 'react';
import { extrairErroApi } from '../../comum/api/problemDetail';
import { useAuth } from '../../comum/contextos/AuthContext';
import { adminService } from '../servicos/adminService';
import type { CheckSystemResponse } from '../tipos/admin.types';

function formatarUptime(segundosTotais: number): string {
  const dias = Math.floor(segundosTotais / 86400);
  const horas = Math.floor((segundosTotais % 86400) / 3600);
  const minutos = Math.floor((segundosTotais % 3600) / 60);
  const segundos = Math.floor(segundosTotais % 60);

  const partes: string[] = [];
  if (dias > 0) partes.push(`${dias}d`);
  if (horas > 0 || dias > 0) partes.push(`${horas}h`);
  if (minutos > 0 || horas > 0 || dias > 0) partes.push(`${minutos}m`);
  partes.push(`${segundos}s`);
  return partes.join(' ');
}

export function AdminSistemaPage() {
  const { usuario } = useAuth();
  const isSysAdmin = usuario?.papeisGlobais?.includes('SYSADMIN') ?? false;

  const [dados, setDados] = useState<CheckSystemResponse | null>(null);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState<string | null>(null);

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

  return (
    <section className="card" style={{ maxWidth: '100%' }}>
      <div className="topo-perfil">
        <div>
          <h2>Status do Sistema</h2>
          <p className="subtitulo" style={{ marginBottom: 0 }}>
            Monitoramento de saúde da API, banco de dados e estatísticas globais.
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

      {erro && <div className="alerta alerta-erro">{erro}</div>}

      {carregando && !dados ? (
        <p className="estado-carregando">Verificando sistema...</p>
      ) : dados ? (
        <div style={{ display: 'grid', gap: '1.25rem' }}>
          {/* Saúde geral */}
          <div
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))',
              gap: '0.75rem',
            }}
          >
            <div
              style={{
                border: '1px solid var(--cor-borda)',
                background: 'var(--cor-superficie-elevada)',
                borderRadius: 'var(--raio-md)',
                padding: '1rem',
              }}
            >
              <div style={{ fontSize: '0.78rem', color: 'var(--cor-texto-suave)', textTransform: 'uppercase', fontWeight: 600 }}>
                Aplicação
              </div>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginTop: '0.35rem' }}>
                <span className="badge-status">{dados.status}</span>
                <span style={{ fontSize: '0.85rem', color: 'var(--cor-texto-secundario)' }}>
                  Uptime: <strong>{formatarUptime(dados.uptimeSegundos)}</strong>
                </span>
              </div>
            </div>

            <div
              style={{
                border: '1px solid var(--cor-borda)',
                background: 'var(--cor-superficie-elevada)',
                borderRadius: 'var(--raio-md)',
                padding: '1rem',
              }}
            >
              <div style={{ fontSize: '0.78rem', color: 'var(--cor-texto-suave)', textTransform: 'uppercase', fontWeight: 600 }}>
                Banco de Dados
              </div>
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginTop: '0.35rem' }}>
                <span className="badge-status">{dados.bancoDados.status}</span>
                <span style={{ fontSize: '0.85rem', color: 'var(--cor-texto-secundario)' }}>
                  Latência: <strong>{dados.bancoDados.latenciaMs} ms</strong>
                </span>
              </div>
            </div>
          </div>

          {/* Estatísticas */}
          <div>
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
          </div>

          <div style={{ fontSize: '0.78rem', color: 'var(--cor-texto-suave)' }}>
            Última verificação: {new Date(dados.timestamp).toLocaleString('pt-BR')}
          </div>
        </div>
      ) : null}
    </section>
  );
}