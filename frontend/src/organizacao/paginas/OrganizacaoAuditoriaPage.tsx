import { useEffect, useState } from 'react';
import { useOutletContext } from 'react-router-dom';
import { extrairErroApi } from '../../comum/api/problemDetail';
import type { OrganizacaoOutletContext } from '../layout/OrganizacaoLayout';
import { organizacaoService } from '../servicos/organizacaoService';
import type { AuditoriaOrganizacaoResponse } from '../tipos/organizacao.types';

export function OrganizacaoAuditoriaPage() {
  const { organizacao } = useOutletContext<OrganizacaoOutletContext>();
  const [registros, setRegistros] = useState<AuditoriaOrganizacaoResponse[]>([]);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState<string | null>(null);

  useEffect(() => {
    let ativo = true;
    async function carregar() {
      setCarregando(true);
      setErro(null);
      try {
        const lista = await organizacaoService.listarAuditoria(organizacao.id);
        if (ativo) setRegistros(lista);
      } catch (err) {
        if (ativo) setErro(extrairErroApi(err).mensagem);
      } finally {
        if (ativo) setCarregando(false);
      }
    }
    carregar();
    return () => {
      ativo = false;
    };
  }, [organizacao.id]);

  return (
    <section className="card" style={{ maxWidth: '100%' }}>
      <h3>Auditoria</h3>
      <p className="subtitulo">Histórico de ações realizadas na organização.</p>

      {erro && <div className="alerta alerta-erro">{erro}</div>}

      {carregando ? (
        <p className="estado-carregando">Carregando histórico...</p>
      ) : registros.length === 0 ? (
        <p className="subtitulo">Nenhum registro de auditoria encontrado.</p>
      ) : (
        <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '0.75rem' }}>
          {registros.map((item) => (
            <li
              key={item.id}
              style={{
                border: '1px solid #e2e8f0',
                borderRadius: '8px',
                padding: '0.9rem 1rem',
              }}
            >
              <strong>{item.acao}</strong>
              <p style={{ margin: '0.25rem 0', fontSize: '0.9rem' }}>
                {item.descricao}
              </p>
              <div style={{ fontSize: '0.8rem', color: '#64748b' }}>
                Por: {item.autorEmail} •{' '}
                {new Date(item.criadoEm).toLocaleString('pt-BR')}
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}