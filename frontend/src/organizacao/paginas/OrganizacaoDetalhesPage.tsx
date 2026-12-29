import { useState, type FormEvent } from 'react';
import { useNavigate, useOutletContext } from 'react-router-dom';
import { extrairErroApi } from '../../comum/api/problemDetail';
import type { OrganizacaoOutletContext } from '../layout/OrganizacaoLayout';
import { organizacaoService } from '../servicos/organizacaoService';

export function OrganizacaoDetalhesPage() {
  const { organizacao, recarregar, bloqueioAtivo, restricoesAtivas } =
    useOutletContext<OrganizacaoOutletContext>();
  const navigate = useNavigate();

  // Enforcement de punicoes: bloqueio ativo => modo somente leitura;
  // LIMITACAO/EDITAR_DADOS_ORGANIZACAO => edicao de dados desabilitada.
  const podeEditarDados =
    !bloqueioAtivo && !restricoesAtivas.has('EDITAR_DADOS_ORGANIZACAO');

  const [novoNome, setNovoNome] = useState(organizacao.nome);
  const [renomeando, setRenomeando] = useState(false);

  const [mostrarExclusao, setMostrarExclusao] = useState(false);
  const [senhaAtual, setSenhaAtual] = useState('');
  const [excluindo, setExcluindo] = useState(false);

  const [erro, setErro] = useState<string | null>(null);
  const [sucesso, setSucesso] = useState<string | null>(null);

  const podeRenomear = organizacao.ehDono || organizacao.meuPapel === 'GERENCIA';

  async function handleRenomear(e: FormEvent) {
    e.preventDefault();
    const nomeLimpo = novoNome.trim();
    if (nomeLimpo.length < 2) {
      setErro('O nome deve ter entre 2 e 150 caracteres.');
      return;
    }

    setRenomeando(true);
    setErro(null);
    setSucesso(null);
    try {
      await organizacaoService.alterarNome(organizacao.id, { nome: nomeLimpo });
      setSucesso('Nome da organização atualizado com sucesso!');
      await recarregar();
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setRenomeando(false);
    }
  }

  async function handleExcluir(e: FormEvent) {
    e.preventDefault();
    if (!senhaAtual.trim()) {
      setErro('Digite sua senha atual para confirmar a exclusão.');
      return;
    }

    setExcluindo(true);
    setErro(null);
    setSucesso(null);
    try {
      await organizacaoService.excluirOrganizacao(organizacao.id, { senhaAtual });
      navigate('/organizacoes');
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setExcluindo(false);
    }
  }

  return (
    <section className="card" style={{ maxWidth: '100%' }}>
      <h3>Informações da Organização</h3>

      {erro && <div className="alerta alerta-erro" style={{ marginTop: '0.75rem' }}>{erro}</div>}
      {sucesso && <div className="alerta alerta-sucesso" style={{ marginTop: '0.75rem' }}>{sucesso}</div>}

      <dl className="lista-dados" style={{ marginTop: '1rem' }}>
        <div>
          <dt>Nome</dt>
          <dd>{organizacao.nome}</dd>
        </div>
        <div>
          <dt>E-mail do dono</dt>
          <dd>{organizacao.donoEmail}</dd>
        </div>
        <div>
          <dt>Meu papel</dt>
          <dd>
            {organizacao.meuPapel}
            {organizacao.ehDono ? ' (Dono)' : ''}
          </dd>
        </div>
        <div>
          <dt>Status</dt>
          <dd>{organizacao.status}</dd>
        </div>
        <div>
          <dt>Última atividade</dt>
          <dd>{new Date(organizacao.ultimaAtividadeEm).toLocaleString('pt-BR')}</dd>
        </div>
        <div>
          <dt>Criada em</dt>
          <dd>{new Date(organizacao.criadoEm).toLocaleString('pt-BR')}</dd>
        </div>
      </dl>

      {podeRenomear && (
        <form
          onSubmit={handleRenomear}
          style={{ borderTop: '1px solid #e2e8f0', marginTop: '1.5rem', paddingTop: '1.25rem' }}
        >
          <h4>Renomear organização</h4>
          {!podeEditarDados && (
            <p className="alerta alerta-aviso" style={{ marginTop: '0.5rem' }}>
              {bloqueioAtivo
                ? 'Organização em modo somente leitura (bloqueio ativo).'
                : 'Edição de dados da organização restringida por limitação ativa.'}
            </p>
          )}
          <div style={{ display: 'flex', gap: '0.5rem', marginTop: '0.5rem', flexWrap: 'wrap' }}>
            <input
              type="text"
              value={novoNome}
              onChange={(e) => setNovoNome(e.target.value)}
              minLength={2}
              maxLength={150}
              required
              disabled={!podeEditarDados}
              title={!podeEditarDados ? 'Ação desabilitada por punição ativa na organização' : undefined}
              style={{ flex: 1, minWidth: '220px', padding: '0.55rem 0.75rem', borderRadius: '6px', border: '1px solid #cbd5e1' }}
            />
            <button
              type="submit"
              className="btn-primario"
              style={{ width: 'auto', marginTop: 0, padding: '0.55rem 1.25rem' }}
              disabled={!podeEditarDados || renomeando || novoNome.trim() === organizacao.nome}
              title={!podeEditarDados ? 'Ação desabilitada por punição ativa na organização' : undefined}
            >
              {renomeando ? 'Salvando...' : 'Salvar nome'}
            </button>
          </div>
        </form>
      )}

      {organizacao.ehDono && (
        <div
          style={{
            borderTop: '1px solid #fecaca',
            marginTop: '1.5rem',
            paddingTop: '1.25rem',
          }}
        >
          <h4 style={{ color: '#b91c1c' }}>Zona de perigo</h4>
          <p className="subtitulo" style={{ marginBottom: '0.75rem' }}>
            Excluir a organização requer confirmação da sua senha atual.
          </p>

          {!mostrarExclusao ? (
            <button
              type="button"
              className="btn-secundario"
              style={{ color: '#b91c1c', borderColor: '#fca5a5' }}
              onClick={() => setMostrarExclusao(true)}
              disabled={bloqueioAtivo}
              title={bloqueioAtivo ? 'Organização em modo somente leitura (bloqueio ativo)' : undefined}
            >
              Excluir organização
            </button>
          ) : (
            <form
              onSubmit={handleExcluir}
              style={{
                border: '1px solid #fca5a5',
                background: '#fef2f2',
                borderRadius: '8px',
                padding: '1rem',
              }}
            >
              <div className="campo" style={{ marginBottom: '0.75rem' }}>
                <label htmlFor="senha-exclusao-org">Digite sua senha atual</label>
                <input
                  id="senha-exclusao-org"
                  type="password"
                  required
                  value={senhaAtual}
                  onChange={(e) => setSenhaAtual(e.target.value)}
                  placeholder="Senha atual"
                />
              </div>
              <div style={{ display: 'flex', gap: '0.5rem' }}>
                <button
                  type="submit"
                  className="btn-primario"
                  style={{ width: 'auto', marginTop: 0, background: '#dc2626', padding: '0.55rem 1.25rem' }}
                  disabled={excluindo}
                >
                  {excluindo ? 'Excluindo...' : 'Confirmar exclusão'}
                </button>
                <button
                  type="button"
                  className="btn-secundario"
                  onClick={() => {
                    setMostrarExclusao(false);
                    setSenhaAtual('');
                  }}
                >
                  Cancelar
                </button>
              </div>
            </form>
          )}
        </div>
      )}
    </section>
  );
}