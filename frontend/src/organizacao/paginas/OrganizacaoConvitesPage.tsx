import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useOutletContext } from 'react-router-dom';
import { extrairErroApi } from '../../comum/api/problemDetail';
import type { OrganizacaoOutletContext } from '../layout/OrganizacaoLayout';
import { organizacaoService } from '../servicos/organizacaoService';
import type {
  ConviteResponse,
  PapelOrganizacao,
  StatusConvite,
} from '../tipos/organizacao.types';

export function OrganizacaoConvitesPage() {
  const { organizacao, bloqueioAtivo, restricoesAtivas } =
    useOutletContext<OrganizacaoOutletContext>();

  // Enforcement: LIMITACAO/ENVIAR_CONVITES desabilita o envio de novos convites;
  // BLOQUEIO_* coloca a organizacao em modo somente leitura (cancelar tambem).
  const podeEnviarConvite =
    !bloqueioAtivo && !restricoesAtivas.has('ENVIAR_CONVITES');

  const [convites, setConvites] = useState<ConviteResponse[]>([]);
  const [statusFiltro, setStatusFiltro] = useState<StatusConvite | ''>('');
  const [emailConvidado, setEmailConvidado] = useState('');
  const [papel, setPapel] = useState<PapelOrganizacao>('ATENDENTE');
  const [carregando, setCarregando] = useState(true);
  const [enviando, setEnviando] = useState(false);
  const [erro, setErro] = useState<string | null>(null);
  const [sucesso, setSucesso] = useState<string | null>(null);

  const carregar = useCallback(async () => {
    setCarregando(true);
    setErro(null);
    try {
      const pagina = await organizacaoService.listarConvitesDaOrganizacao(
        organizacao.id,
        { status: statusFiltro }
      );
      setConvites(pagina.content);
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setCarregando(false);
    }
  }, [organizacao.id, statusFiltro]);

  useEffect(() => {
    carregar();
  }, [carregar]);

  async function handleConvidar(e: FormEvent) {
    e.preventDefault();
    setEnviando(true);
    setErro(null);
    setSucesso(null);
    try {
      await organizacaoService.criarConvite(organizacao.id, {
        emailConvidado: emailConvidado.trim(),
        papel,
      });
      setEmailConvidado('');
      setSucesso('Convite enviado com sucesso!');
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setEnviando(false);
    }
  }

  async function handleCancelar(conviteId: string) {
    setErro(null);
    setSucesso(null);
    try {
      await organizacaoService.cancelarConvite(organizacao.id, conviteId);
      setSucesso('Convite cancelado.');
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    }
  }

  return (
    <section className="card" style={{ maxWidth: '100%' }}>
      <h3>Convites</h3>
      <p className="subtitulo">Envie novos convites e acompanhe o status dos pendentes.</p>

      {erro && <div className="alerta alerta-erro">{erro}</div>}
      {sucesso && <div className="alerta alerta-sucesso">{sucesso}</div>}

      {!podeEnviarConvite && (
        <p className="alerta alerta-aviso">
          {bloqueioAtivo
            ? 'Organização em modo somente leitura (bloqueio ativo): envio de convites desabilitado.'
            : 'Envio de convites restrito por limitação ativa nesta organização.'}
        </p>
      )}

      <form
        onSubmit={handleConvidar}
        style={{ display: 'flex', gap: '0.75rem', marginBottom: '1.5rem', flexWrap: 'wrap', alignItems: 'flex-end' }}
      >
        <div className="campo" style={{ flex: 1, minWidth: '220px', marginBottom: 0 }}>
          <label htmlFor="email-convite">E-mail do convidado</label>
          <input
            id="email-convite"
            type="email"
            required
            placeholder="nome@exemplo.com"
            value={emailConvidado}
            onChange={(e) => setEmailConvidado(e.target.value)}
            disabled={!podeEnviarConvite}
            title={!podeEnviarConvite ? 'Ação desabilitada por punição ativa na organização' : undefined}
          />
        </div>
        <div className="campo" style={{ width: '170px', marginBottom: 0 }}>
          <label htmlFor="papel-convite">Papel</label>
          <select
            id="papel-convite"
            value={papel}
            onChange={(e) => setPapel(e.target.value as PapelOrganizacao)}
            disabled={!podeEnviarConvite}
            title={!podeEnviarConvite ? 'Ação desabilitada por punição ativa na organização' : undefined}
          >
            <option value="GERENCIA">Gerência</option>
            <option value="SECRETARIA">Secretaria</option>
            <option value="ATENDENTE">Atendente</option>
          </select>
        </div>
        <button
          type="submit"
          className="btn-primario"
          style={{ width: 'auto', marginTop: 0, padding: '0.68rem 1.25rem' }}
          disabled={!podeEnviarConvite || enviando}
          title={!podeEnviarConvite ? 'Ação desabilitada por punição ativa na organização' : undefined}
        >
          {enviando ? 'Enviando...' : 'Enviar Convite'}
        </button>
      </form>

      <div className="campo" style={{ width: '200px', marginBottom: '1rem' }}>
        <label htmlFor="filtro-status-convite">Filtrar por status</label>
        <select
          id="filtro-status-convite"
          value={statusFiltro}
          onChange={(e) => setStatusFiltro(e.target.value as StatusConvite | '')}
        >
          <option value="">Todos</option>
          <option value="PENDENTE">Pendente</option>
          <option value="ACEITO">Aceito</option>
          <option value="RECUSADO">Recusado</option>
          <option value="CANCELADO">Cancelado</option>
          <option value="EXPIRADO">Expirado</option>
        </select>
      </div>

      {carregando ? (
        <p className="estado-carregando">Carregando convites...</p>
      ) : convites.length === 0 ? (
        <p className="subtitulo">Nenhum convite encontrado.</p>
      ) : (
        <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '0.75rem' }}>
          {convites.map((convite) => (
            <li
              key={convite.id}
              style={{
                border: '1px solid #e2e8f0',
                borderRadius: '8px',
                padding: '1rem',
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
              }}
            >
              <div>
                <strong>{convite.emailConvidado}</strong>
                <div style={{ fontSize: '0.85rem', color: '#64748b' }}>
                  Papel: {convite.papel} • Status: {convite.status} • Expira em:{' '}
                  {new Date(convite.expiraEm).toLocaleDateString('pt-BR')}
                </div>
              </div>
              {convite.status === 'PENDENTE' && (
                <button
                  type="button"
                  className="btn-secundario"
                  onClick={() => handleCancelar(convite.id)}
                  disabled={bloqueioAtivo}
                  title={bloqueioAtivo ? 'Organização em modo somente leitura (bloqueio ativo)' : undefined}
                >
                  Cancelar
                </button>
              )}
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}