import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useOutletContext } from 'react-router-dom';
import { extrairErroApi } from '../../comum/api/problemDetail';
import { EmailMascarado } from '../../comum/componentes/EmailMascarado';
import type { OrganizacaoOutletContext } from '../layout/OrganizacaoLayout';
import { organizacaoService } from '../servicos/organizacaoService';
import type {
  MembroOrganizacaoResponse,
  PapelOrganizacao,
} from '../tipos/organizacao.types';

export function OrganizacaoMembrosPage() {
  const { organizacao, recarregar: recarregarOrganizacao, bloqueioAtivo } =
    useOutletContext<OrganizacaoOutletContext>();
  const [membros, setMembros] = useState<MembroOrganizacaoResponse[]>([]);
  const [termo, setTermo] = useState('');
  const [papelFiltro, setPapelFiltro] = useState<PapelOrganizacao | ''>('');
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState<string | null>(null);
  const [sucesso, setSucesso] = useState<string | null>(null);

  // Estado para transferência de posse
  const [alvoTransferencia, setAlvoTransferencia] =
    useState<MembroOrganizacaoResponse | null>(null);
  const [senhaTransferencia, setSenhaTransferencia] = useState('');
  const [transferindo, setTransferindo] = useState(false);

  const podeGerenciar = organizacao.ehDono || organizacao.meuPapel === 'GERENCIA';

  const carregar = useCallback(async () => {
    setCarregando(true);
    setErro(null);
    try {
      const pagina = await organizacaoService.listarMembros(organizacao.id, {
        termo,
        papel: papelFiltro,
      });
      setMembros(pagina.content);
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setCarregando(false);
    }
  }, [organizacao.id, termo, papelFiltro]);

  useEffect(() => {
    carregar();
  }, [carregar]);

  async function handleAlterarPapel(usuarioId: string, novoPapel: PapelOrganizacao) {
    setErro(null);
    setSucesso(null);
    try {
      await organizacaoService.atualizarPapelMembro(organizacao.id, usuarioId, {
        papel: novoPapel,
      });
      setSucesso('Papel atualizado com sucesso.');
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    }
  }

  async function handleRemover(usuarioId: string) {
    setErro(null);
    setSucesso(null);
    try {
      await organizacaoService.removerMembro(organizacao.id, usuarioId);
      setSucesso('Membro removido.');
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    }
  }

  async function handleConfirmarTransferencia(e: FormEvent) {
    e.preventDefault();
    if (!alvoTransferencia || !senhaTransferencia.trim()) return;

    setTransferindo(true);
    setErro(null);
    setSucesso(null);
    try {
      await organizacaoService.transferirPosse(organizacao.id, {
        novoDonoUsuarioId: alvoTransferencia.usuarioId,
        senhaAtual: senhaTransferencia,
      });
      setAlvoTransferencia(null);
      setSenhaTransferencia('');
      setSucesso('Posse transferida com sucesso!');
      await recarregarOrganizacao();
      await carregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setTransferindo(false);
    }
  }

  return (
    <section className="card" style={{ maxWidth: '100%' }}>
      <h3>Membros</h3>
      <p className="subtitulo">Gerencie os integrantes e permissões da organização.</p>

      {erro && <div className="alerta alerta-erro">{erro}</div>}
      {sucesso && <div className="alerta alerta-sucesso">{sucesso}</div>}

      {bloqueioAtivo && (
        <p className="alerta alerta-aviso">
          Organização em modo somente leitura (bloqueio ativo): gestão de membros
          desabilitada.
        </p>
      )}

      {alvoTransferencia && (
        <form
          onSubmit={handleConfirmarTransferencia}
          style={{
            border: '1px solid #f59e0b',
            background: '#fffbeb',
            borderRadius: '8px',
            padding: '1rem',
            marginBottom: '1.25rem',
          }}
        >
          <strong>
            Transferir posse para {alvoTransferencia.nome} {alvoTransferencia.sobrenome} (
            {alvoTransferencia.email})
          </strong>
          <p style={{ fontSize: '0.85rem', color: '#78350f', margin: '0.25rem 0 0.75rem' }}>
            Essa ação transfere a propriedade da organização. Digite sua senha atual para confirmar.
          </p>
          <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', alignItems: 'center' }}>
            <input
              type="password"
              required
              placeholder="Sua senha atual"
              value={senhaTransferencia}
              onChange={(e) => setSenhaTransferencia(e.target.value)}
              style={{ flex: 1, minWidth: '200px', padding: '0.55rem 0.75rem', borderRadius: '6px', border: '1px solid #cbd5e1' }}
            />
            <button
              type="submit"
              className="btn-primario"
              style={{ width: 'auto', marginTop: 0, padding: '0.55rem 1.25rem' }}
              disabled={transferindo}
            >
              {transferindo ? 'Transferindo...' : 'Confirmar transferência'}
            </button>
            <button
              type="button"
              className="btn-secundario"
              onClick={() => {
                setAlvoTransferencia(null);
                setSenhaTransferencia('');
              }}
            >
              Cancelar
            </button>
          </div>
        </form>
      )}

      <div style={{ display: 'flex', gap: '0.75rem', marginBottom: '1.25rem', flexWrap: 'wrap' }}>
        <div className="campo" style={{ flex: 1, minWidth: '200px', marginBottom: 0 }}>
          <label htmlFor="filtro-termo-membro">Buscar por nome ou e-mail</label>
          <input
            id="filtro-termo-membro"
            type="text"
            placeholder="Ex.: Maria"
            value={termo}
            onChange={(e) => setTermo(e.target.value)}
          />
        </div>
        <div className="campo" style={{ width: '200px', marginBottom: 0 }}>
          <label htmlFor="filtro-papel-membro">Papel</label>
          <select
            id="filtro-papel-membro"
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
        <p className="estado-carregando">Carregando membros...</p>
      ) : membros.length === 0 ? (
        <p className="subtitulo">Nenhum membro encontrado.</p>
      ) : (
        <ul style={{ listStyle: 'none', padding: 0, margin: 0, display: 'grid', gap: '0.75rem' }}>
          {membros.map((membro) => (
            <li
              key={membro.usuarioId}
              style={{
                border: '1px solid #e2e8f0',
                borderRadius: '8px',
                padding: '1rem',
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                gap: '1rem',
                flexWrap: 'wrap',
              }}
            >
              <div>
                <strong>
                  {membro.nome} {membro.sobrenome}
                  {membro.ehDono ? ' (Dono)' : ''}
                </strong>
                <div style={{ fontSize: '0.85rem', color: '#64748b' }}>
                  <EmailMascarado email={membro.email} />
                </div>
              </div>
              <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
                <select
                  value={membro.papel}
                  disabled={!podeGerenciar || membro.ehDono || bloqueioAtivo}
                  title={bloqueioAtivo ? 'Organização em modo somente leitura (bloqueio ativo)' : undefined}
                  onChange={(e) =>
                    handleAlterarPapel(membro.usuarioId, e.target.value as PapelOrganizacao)
                  }
                  style={{ padding: '0.45rem 0.6rem', borderRadius: '6px', border: '1px solid #cbd5e1' }}
                >
                  <option value="GERENCIA">Gerência</option>
                  <option value="SECRETARIA">Secretaria</option>
                  <option value="ATENDENTE">Atendente</option>
                </select>

                {organizacao.ehDono && !membro.ehDono && (
                  <button
                    type="button"
                    className="btn-secundario"
                    onClick={() => {
                      setAlvoTransferencia(membro);
                      setSenhaTransferencia('');
                    }}
                    disabled={bloqueioAtivo}
                    title={bloqueioAtivo ? 'Organização em modo somente leitura (bloqueio ativo)' : undefined}
                  >
                    Transferir posse
                  </button>
                )}

                {podeGerenciar && !membro.ehDono && (
                  <button
                    type="button"
                    className="btn-secundario"
                    onClick={() => handleRemover(membro.usuarioId)}
                    disabled={bloqueioAtivo}
                    title={bloqueioAtivo ? 'Organização em modo somente leitura (bloqueio ativo)' : undefined}
                  >
                    Remover
                  </button>
                )}
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}