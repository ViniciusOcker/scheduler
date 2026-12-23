import { useCallback, useEffect, useState } from 'react';
import { extrairErroApi } from '../../comum/api/problemDetail';
import { adminService } from '../servicos/adminService';
import type { AdminUsuarioResponse } from '../tipos/admin.types';

interface SeletorUsuarioModalProps {
  selecionado: AdminUsuarioResponse | null;
  alvoIdFallback?: string;
  onSelecionar: (usuario: AdminUsuarioResponse) => void;
  onLimpar: () => void;
}

export function SeletorUsuarioModal({
  selecionado,
  alvoIdFallback,
  onSelecionar,
  onLimpar,
}: SeletorUsuarioModalProps) {
  const [modalAberta, setModalAberta] = useState(false);
  const [termo, setTermo] = useState('');
  const [resultados, setResultados] = useState<AdminUsuarioResponse[]>([]);
  const [carregando, setCarregando] = useState(false);
  const [erro, setErro] = useState<string | null>(null);

  const buscar = useCallback(async (busca: string) => {
    setCarregando(true);
    setErro(null);
    try {
      const pagina = await adminService.listarUsuarios({
        termo: busca,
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

  // Debounce simples ao digitar dentro da modal
  useEffect(() => {
    if (!modalAberta) return;
    const timer = setTimeout(() => {
      buscar(termo);
    }, 250);
    return () => clearTimeout(timer);
  }, [modalAberta, termo, buscar]);

  function handleEscolher(usuario: AdminUsuarioResponse) {
    onSelecionar(usuario);
    setModalAberta(false);
  }

  return (
    <>
      <div className="campo" style={{ flex: 1, minWidth: '280px', marginBottom: 0 }}>
        <label>Usuário selecionado</label>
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
            {selecionado ? (
              <div style={{ display: 'flex', flexDirection: 'column', gap: '0.1rem' }}>
                <strong style={{ fontSize: '0.9rem' }}>
                  {selecionado.nome} {selecionado.sobrenome}
                </strong>
                <span style={{ fontSize: '0.78rem', color: 'var(--cor-texto-secundario)' }}>
                  {selecionado.email}
                </span>
                <code
                  style={{
                    fontSize: '0.72rem',
                    color: 'var(--cor-texto-suave)',
                    wordBreak: 'break-all',
                  }}
                >
                  {selecionado.id}
                </code>
              </div>
            ) : alvoIdFallback ? (
              <code style={{ fontSize: '0.82rem', color: 'var(--cor-texto)' }}>
                {alvoIdFallback}
              </code>
            ) : (
              <span style={{ fontSize: '0.9rem', color: 'var(--cor-texto-suave)' }}>
                Nenhum usuário selecionado...
              </span>
            )}
          </div>

          <div style={{ display: 'flex', gap: '0.4rem', flexShrink: 0 }}>
            {(selecionado || alvoIdFallback) && (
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
              Buscar usuário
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
          aria-label="Buscar usuário"
        >
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <div className="topo-perfil" style={{ marginBottom: '0.75rem' }}>
              <div>
                <h3 style={{ margin: 0 }}>Selecionar usuário</h3>
                <p className="subtitulo" style={{ marginBottom: 0, fontSize: '0.84rem' }}>
                  Busque por nome ou e-mail e clique para selecionar.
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
                placeholder="Ex.: Maria ou maria@example.com"
                value={termo}
                onChange={(e) => setTermo(e.target.value)}
              />
            </div>

            {erro && <div className="alerta alerta-erro">{erro}</div>}

            <div className="modal-lista">
              {carregando ? (
                <p className="estado-carregando" style={{ padding: '1.5rem' }}>
                  Buscando usuários...
                </p>
              ) : resultados.length === 0 ? (
                <p className="subtitulo" style={{ textAlign: 'center', margin: '1rem 0' }}>
                  Nenhum usuário encontrado.
                </p>
              ) : (
                resultados.map((u) => (
                  <button
                    key={u.id}
                    type="button"
                    className="modal-item"
                    onClick={() => handleEscolher(u)}
                  >
                    <div style={{ textAlign: 'left' }}>
                      <strong>
                        {u.nome} {u.sobrenome}
                      </strong>
                      <div style={{ fontSize: '0.82rem', color: 'var(--cor-texto-secundario)' }}>
                        {u.email}
                      </div>
                      <code style={{ fontSize: '0.72rem', color: 'var(--cor-texto-suave)' }}>
                        {u.id}
                      </code>
                    </div>
                    <span className="badge-status">{u.status}</span>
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