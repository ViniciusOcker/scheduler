import { useCallback, useEffect, useState } from 'react';
import { extrairErroApi } from '../../comum/api/problemDetail';
import { organizacaoService } from '../servicos/organizacaoService';
import type { ConviteResponse } from '../tipos/organizacao.types';

export function MeusConvitesPage() {
  const [convites, setConvites] = useState<ConviteResponse[]>([]);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState<string | null>(null);
  const [sucesso, setSucesso] = useState<string | null>(null);
  const [processandoId, setProcessandoId] = useState<string | null>(null);

  const carregar = useCallback(async () => {
    setCarregando(true);
    setErro(null);
    try {
      const lista = await organizacaoService.listarMeusConvites();
      setConvites(lista);
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setCarregando(false);
    }
  }, []);

  useEffect(() => {
    carregar();
  }, [carregar]);

  async function handleAceitar(conviteId: string) {
    setProcessandoId(conviteId);
    setErro(null);
    setSucesso(null);
    try {
      await organizacaoService.aceitarConvite(conviteId);
      setSucesso('Convite aceito com sucesso!');
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setProcessandoId(null);
    }
  }

  async function handleRecusar(conviteId: string) {
    setProcessandoId(conviteId);
    setErro(null);
    setSucesso(null);
    try {
      await organizacaoService.recusarConvite(conviteId);
      setSucesso('Convite recusado.');
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setProcessandoId(null);
    }
  }

  return (
    <section className="card" style={{ maxWidth: '100%' }}>
      <h2>Meus Convites</h2>
      <p className="subtitulo">Convites pendentes enviados para o seu e-mail.</p>

      {erro && <div className="alerta alerta-erro">{erro}</div>}
      {sucesso && <div className="alerta alerta-sucesso">{sucesso}</div>}

      {carregando ? (
        <p className="estado-carregando">Carregando convites...</p>
      ) : convites.length === 0 ? (
        <p className="subtitulo">Você não possui convites pendentes.</p>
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
                gap: '1rem',
              }}
            >
              <div>
                <strong>{convite.organizacaoNome}</strong>
                <div style={{ fontSize: '0.85rem', color: '#64748b' }}>
                  Papel oferecido: {convite.papel} • Expira em:{' '}
                  {new Date(convite.expiraEm).toLocaleDateString('pt-BR')}
                </div>
              </div>
              <div style={{ display: 'flex', gap: '0.5rem' }}>
                <button
                  type="button"
                  className="btn-primario"
                  style={{ width: 'auto', marginTop: 0, padding: '0.5rem 1rem' }}
                  disabled={processandoId === convite.id}
                  onClick={() => handleAceitar(convite.id)}
                >
                  Aceitar
                </button>
                <button
                  type="button"
                  className="btn-secundario"
                  disabled={processandoId === convite.id}
                  onClick={() => handleRecusar(convite.id)}
                >
                  Recusar
                </button>
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}