import { useCallback, useEffect, useState } from 'react';
import { extrairErroApi } from '../../comum/api/problemDetail';
import { adminService } from '../servicos/adminService';
import type { AdminOrganizacaoResponse } from '../tipos/admin.types';

interface SeletorOrganizacaoModalProps {
  selecionada: AdminOrganizacaoResponse | null;
  alvoIdFallback?: string;
  onSelecionar: (organizacao: AdminOrganizacaoResponse) => void;
  onLimpar: () => void;
}

export function SeletorOrganizacaoModal({
  selecionada,
  alvoIdFallback,
  onSelecionar,
  onLimpar,
}: SeletorOrganizacaoModalProps) {
  const [modalAberta, setModalAberta] = useState(false);
  const [nome, setNome] = useState('');
  const [resultados, setResultados] = useState<AdminOrganizacaoResponse[]>([]);
  const [carregando, setCarregando] = useState(false);
  const [erro, setErro] = useState<string | null>(null);

  const buscar = useCallback(async (busca: string) => {
    setCarregando(true);
    setErro(null);
    try {
      const pagina = await adminService.listarOrganizacoes({
        nome: busca,
        page: 0,
        size: 10,
        sort: 'nome',
      });
      setResultados(pagina.content);
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setCarregando(false);
    }
  }, []);

  useEffect(() => {
    if (!modalAberta) return;
    const timer = setTimeout(() => {
      buscar(nome);
    }, 250);
    return () => clearTimeout(timer);
  }, [modalAberta, nome, buscar]);

  function handleEscolher(org: AdminOrganizacaoResponse) {
    onSelecionar(org);
    setModalAberta(false);
  }

  return (
    <>
      <div className="campo" style={{ flex: 1, minWidth: '280px', marginBottom: 0 }}>
        <label>Organização selecionada</label>
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: '0.75rem',
            padding: '0.55rem 0.78rem',
            border: '1px solid var(--cor-borda-input)',
            borderRadius: 'var(--raio-sm)',
            background: 'var(--cor-superficie-elevada)',
            minHeight: '42px',
          }}
        >
          <div style={{ minWidth: 0, flex: 1 }}>
            {selecionada ? (
              <div style={{ display: 'flex', flexDirection: 'column', gap: '0.1rem' }}>
                <strong style={{ fontSize: '0.9rem' }}>{selecionada.nome}</strong>
                <span style={{ fontSize: '0.78rem', color: 'var(--cor-texto-secundario)' }}>
                  Dono: {selecionada.donoEmail}
                </span>
                <code
                  style={{
                    fontSize: '0.72rem',
                    color: 'var(--cor-texto-suave)',
                    wordBreak: 'break-all',
                  }}
                >
                  {selecionada.id}
                </code>
              </div>
            ) : alvoIdFallback ? (
              <code style={{ fontSize: '0.82rem', color: 'var(--cor-texto)' }}>
                {alvoIdFallback}
              </code>
            ) : (
              <span style={{ fontSize: '0.9rem', color: 'var(--cor-texto-suave)' }}>
                Nenhuma organização selecionada...
              </span>
            )}
          </div>

          <div style={{ display: 'flex', gap: '0.4rem', flexShrink: 0 }}>
            {(selecionada || alvoIdFallback) && (
              <button
                type="button"
                className="btn-secundario"
                style={{ padding: '0.35rem 0.65rem', fontSize: '0.8rem' }}
                onClick={onLimpar}
              >
                Limpar
              </button>
            )}
            <button
              type="button"
              className="btn-secundario"
              style={{ padding: '0.35rem 0.75rem', fontSize: '0.8rem' }}
              onClick={() => setModalAberta(true)}
            >
              Buscar organização
            </button>
          </div>
        </div>
      </div>

      {modalAberta && (
        <div
          className="modal-overlay"
          onClick={() => setModalAberta(false)}
          role="dialog"
          aria-modal="true"
          aria-label="Buscar organização"
        >
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <div className="topo-perfil" style={{ marginBottom: '0.75rem' }}>
              <div>
                <h3 style={{ margin: 0 }}>Selecionar organização</h3>
                <p className="subtitulo" style={{ marginBottom: 0, fontSize: '0.84rem' }}>
                  Busque pelo nome e clique para selecionar.
                </p>
              </div>
              <button
                type="button"
                className="btn-secundario"
                onClick={() => setModalAberta(false)}
              >
                Fechar
              </button>
            </div>

            <div className="campo" style={{ marginBottom: '0.9rem' }}>
              <input
                type="text"
                autoFocus
                placeholder="Ex.: Clínica Vida"
                value={nome}
                onChange={(e) => setNome(e.target.value)}
              />
            </div>

            {erro && <div className="alerta alerta-erro">{erro}</div>}

            <div className="modal-lista">
              {carregando ? (
                <p className="estado-carregando" style={{ padding: '1.5rem' }}>
                  Buscando organizações...
                </p>
              ) : resultados.length === 0 ? (
                <p className="subtitulo" style={{ textAlign: 'center', margin: '1rem 0' }}>
                  Nenhuma organização encontrada.
                </p>
              ) : (
                resultados.map((org) => (
                  <button
                    key={org.id}
                    type="button"
                    className="modal-item"
                    onClick={() => handleEscolher(org)}
                  >
                    <div style={{ textAlign: 'left' }}>
                      <strong>{org.nome}</strong>
                      <div style={{ fontSize: '0.82rem', color: 'var(--cor-texto-secundario)' }}>
                        Dono: {org.donoEmail}
                      </div>
                      <code style={{ fontSize: '0.72rem', color: 'var(--cor-texto-suave)' }}>
                        {org.id}
                      </code>
                    </div>
                    <span className="badge-status">{org.status}</span>
                  </button>
                ))
              )}
            </div>
          </div>
        </div>
      )}
    </>
  );
}