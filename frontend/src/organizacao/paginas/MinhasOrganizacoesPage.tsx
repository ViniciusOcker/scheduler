import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { extrairErroApi } from '../../comum/api/problemDetail';
import { organizacaoService } from '../servicos/organizacaoService';
import type {
  MinhaOrganizacaoResponse,
  PapelOrganizacao,
} from '../tipos/organizacao.types';

export function MinhasOrganizacoesPage() {
  const [organizacoes, setOrganizacoes] = useState<MinhaOrganizacaoResponse[]>([]);
  const [nomeFiltro, setNomeFiltro] = useState('');
  const [papelFiltro, setPapelFiltro] = useState<PapelOrganizacao | ''>('');
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState<string | null>(null);

  // Estado para criação rápida
  const [mostrarForm, setMostrarForm] = useState(false);
  const [novoNome, setNovoNome] = useState('');
  const [criando, setCriando] = useState(false);
  const [sucesso, setSucesso] = useState<string | null>(null);

  const carregar = useCallback(async () => {
    setCarregando(true);
    setErro(null);
    try {
      const pagina = await organizacaoService.listarMinhas({
        nome: nomeFiltro,
        papel: papelFiltro,
      });
      setOrganizacoes(pagina.content);
    } catch (err) {
        setErro(extrairErroApi(err).mensagem);
    } finally {
      setCarregando(false);
    }
  }, [nomeFiltro, papelFiltro]);

  useEffect(() => {
    carregar();
  }, [carregar]);

  async function handleCriar(e: FormEvent) {
    e.preventDefault();
    if (novoNome.trim().length < 2) {
      setErro('O nome da organização deve ter ao menos 2 caracteres.');
      return;
    }

    setCriando(true);
    setErro(null);
    setSucesso(null);
    try {
      await organizacaoService.criar({ nome: novoNome.trim() });
      setNovoNome('');
      setMostrarForm(false);
      setSucesso('Organização criada com sucesso!');
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setCriando(false);
    }
  }

  return (
    <section className="card" style={{ maxWidth: '100%' }}>
      <div className="topo-perfil">
        <div>
          <h2>Minhas Organizações</h2>
          <p className="subtitulo" style={{ marginBottom: 0 }}>
            Gerencie as organizações em que você participa ou crie uma nova.
          </p>
        </div>
        <button
          type="button"
          className="btn-secundario"
          onClick={() => setMostrarForm((prev) => !prev)}
        >
          {mostrarForm ? 'Cancelar' : 'Nova Organização'}
        </button>
      </div>

      {erro && <div className="alerta alerta-erro">{erro}</div>}
      {sucesso && <div className="alerta alerta-sucesso">{sucesso}</div>}

      {mostrarForm && (
        <form onSubmit={handleCriar} className="campo" style={{ marginBottom: '1.5rem' }}>
          <label htmlFor="novo-nome-org">Nome da nova organização</label>
          <div style={{ display: 'flex', gap: '0.5rem' }}>
            <input
              id="novo-nome-org"
              type="text"
              value={novoNome}
              onChange={(e) => setNovoNome(e.target.value)}
              placeholder="Ex.: Clínica Vida"
              style={{ flex: 1 }}
              required
            />
            <button
              type="submit"
              className="btn-primario"
              style={{ width: 'auto', marginTop: 0, padding: '0 1.25rem' }}
              disabled={criando}
            >
              {criando ? 'Criando...' : 'Criar'}
            </button>
          </div>
        </form>
      )}

      <div style={{ display: 'flex', gap: '0.75rem', marginBottom: '1.25rem', flexWrap: 'wrap' }}>
        <div className="campo" style={{ flex: 1, minWidth: '200px', marginBottom: 0 }}>
          <label htmlFor="filtro-nome">Buscar por nome</label>
          <input
            id="filtro-nome"
            type="text"
            placeholder="Ex.: Clínica"
            value={nomeFiltro}
            onChange={(e) => setNomeFiltro(e.target.value)}
          />
        </div>
        <div className="campo" style={{ width: '200px', marginBottom: 0 }}>
          <label htmlFor="filtro-papel">Papel</label>
          <select
            id="filtro-papel"
            value={papelFiltro}
            onChange={(e) => setPapelFiltro(e.target.value as PapelOrganizacao | '')}
          >
            <option value="">Todos</option>
            <option value="GERENCIA">Gerência</option>
            <option value="SECRETARIA">Secretaria</option>
            <option value="ATENDENTE">Atendente</option>
          </select>
        </div>
      </div>

      {carregando ? (
        <p className="estado-carregando">Carregando organizações...</p>
      ) : organizacoes.length === 0 ? (
        <p className="subtitulo">Nenhuma organização encontrada.</p>
      ) : (
        <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '0.75rem' }}>
          {organizacoes.map((org) => (
            <li
              key={org.organizacaoId}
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
                <strong>{org.nome}</strong>
                <div style={{ fontSize: '0.85rem', color: '#64748b' }}>
                  Papel: {org.papel} {org.ehDono ? '• Dono' : ''} • Status: {org.status}
                </div>
              </div>
              <Link to={`/organizacoes/${org.organizacaoId}`} className="btn-secundario">
                Abrir
              </Link>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}