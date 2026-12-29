import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useSearchParams } from 'react-router-dom';
import { extrairErroApi } from '../../comum/api/problemDetail';
import { useAuth } from '../../comum/contextos/AuthContext';
import {
  LABEL_STATUS_PUNICAO,
  podeRevogarOuPerdoar,
} from '../../comum/utils/punicoes';
import { adminService } from '../servicos/adminService';
import { SeletorUsuarioModal } from '../componentes/SeletorUsuarioModal';
import { SeletorOrganizacaoModal } from '../componentes/SeletorOrganizacaoModal';
import {
  RESTRICOES_POR_ALVO,
  type AdminUsuarioResponse,
  type AdminOrganizacaoResponse,
  type PunicaoResponse,
  type RestricaoFuncional,
  type TipoAlvoPunicao,
  type TipoPunicao,
} from '../tipos/admin.types';

export function AdminPunicoesPage() {
  const { usuario } = useAuth();
  const [searchParams] = useSearchParams();
  const [usuarioSelecionado, setUsuarioSelecionado] =
  useState<AdminUsuarioResponse | null>(null);
  const [organizacaoSelecionada, setOrganizacaoSelecionada] =
  useState<AdminOrganizacaoResponse | null>(null);

  const podeGerenciar =
    usuario?.papeisGlobais?.some(
      (p) => p === 'SYSADMIN' || p === 'OPERADOR'
    ) ?? false;

  // Consulta
  const [tipoAlvo, setTipoAlvo] = useState<TipoAlvoPunicao>(
    (searchParams.get('tipoAlvo') as TipoAlvoPunicao) || 'USUARIO'
  );
  const [alvoId, setAlvoId] = useState(searchParams.get('alvoId') ?? '');
  const [historico, setHistorico] = useState<PunicaoResponse[]>([]);
  const [carregando, setCarregando] = useState(false);
  const [consultado, setConsultado] = useState(false);

  // Aplicação
  const [tipo, setTipo] = useState<TipoPunicao>('ADVERTENCIA');
  const [restricao, setRestricao] = useState<RestricaoFuncional | ''>('');
  const [motivo, setMotivo] = useState('');
  const [expiraEmLocal, setExpiraEmLocal] = useState('');
  const [aplicando, setAplicando] = useState(false);

  // Revogação
  const [revogandoId, setRevogandoId] = useState<string | null>(null);
  const [motivoRevogacao, setMotivoRevogacao] = useState('');
  const [enviandoRevogacao, setEnviandoRevogacao] = useState(false);

  // Perdão (encerra o efeito sem apagar a punicao como strike)
  const [perdoandoId, setPerdoandoId] = useState<string | null>(null);
  const [motivoPerdao, setMotivoPerdao] = useState('');
  const [enviandoPerdao, setEnviandoPerdao] = useState(false);

  const [erro, setErro] = useState<string | null>(null);
  const [sucesso, setSucesso] = useState<string | null>(null);

  const restricoesDisponiveis = RESTRICOES_POR_ALVO[tipoAlvo];

  const buscarHistorico = useCallback(
    async (alvoTipo: TipoAlvoPunicao, id: string) => {
      const idLimpo = id.trim();
      if (!idLimpo) {
        setErro('Informe o UUID do alvo para consultar o histórico.');
        return;
      }

      setCarregando(true);
      setErro(null);
      try {
        const lista = await adminService.listarHistoricoPunicoes(
          alvoTipo,
          idLimpo
        );
        setHistorico(lista);
        setConsultado(true);
      } catch (err) {
        setErro(extrairErroApi(err).mensagem);
        setHistorico([]);
      } finally {
        setCarregando(false);
      }
    },
    []
  );

  useEffect(() => {
    const paramAlvo = searchParams.get('alvoId');
    const paramTipo = searchParams.get('tipoAlvo') as TipoAlvoPunicao | null;
    if (paramAlvo) {
      const t =
        paramTipo === 'USUARIO' || paramTipo === 'ORGANIZACAO'
          ? paramTipo
          : 'USUARIO';
      setTipoAlvo(t);
      setAlvoId(paramAlvo);
      buscarHistorico(t, paramAlvo);
    }
  }, [searchParams, buscarHistorico]);

  async function handleConsultar(e: FormEvent) {
    e.preventDefault();
    setSucesso(null);
    await buscarHistorico(tipoAlvo, alvoId);
  }

  async function handleAplicar(e: FormEvent) {
    e.preventDefault();
    const idLimpo = alvoId.trim();
    if (!idLimpo) {
      setErro('Informe o UUID do alvo antes de aplicar uma punição.');
      return;
    }

    if (tipo === 'LIMITACAO' && !restricao) {
      setErro('Selecione a restrição funcional para punição do tipo LIMITACAO.');
      return;
    }

    setAplicando(true);
    setErro(null);
    setSucesso(null);
    try {
      await adminService.aplicarPunicao({
        tipoAlvo,
        alvoId: idLimpo,
        tipo,
        restricao: tipo === 'LIMITACAO' ? (restricao as RestricaoFuncional) : null,
        motivo: motivo.trim(),
        expiraEm: expiraEmLocal ? new Date(expiraEmLocal).toISOString() : null,
      });
      setMotivo('');
      setRestricao('');
      setExpiraEmLocal('');
      setSucesso('Punição aplicada com sucesso.');
      await buscarHistorico(tipoAlvo, idLimpo);
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setAplicando(false);
    }
  }

  async function handleConfirmarRevogacao(e: FormEvent) {
    e.preventDefault();
    if (!revogandoId || !motivoRevogacao.trim()) return;

    setEnviandoRevogacao(true);
    setErro(null);
    setSucesso(null);
    try {
      await adminService.revogarPunicao(revogandoId, {
        motivoRevogacao: motivoRevogacao.trim(),
      });
      setRevogandoId(null);
      setMotivoRevogacao('');
      setSucesso('Punição revogada com sucesso.');
      await buscarHistorico(tipoAlvo, alvoId);
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setEnviandoRevogacao(false);
    }
  }

  async function handleConfirmarPerdao(e: FormEvent) {
    e.preventDefault();
    if (!perdoandoId || !motivoPerdao.trim()) return;

    setEnviandoPerdao(true);
    setErro(null);
    setSucesso(null);
    try {
      await adminService.perdoarPunicao(perdoandoId, {
        motivoPerdao: motivoPerdao.trim(),
      });
      setPerdoandoId(null);
      setMotivoPerdao('');
      setSucesso('Punição perdoada com sucesso (continua contando como strike).');
      await buscarHistorico(tipoAlvo, alvoId);
    } catch (err) {
      setErro(extrairErroApi(err).mensagem);
    } finally {
      setEnviandoPerdao(false);
    }
  }

  return (
    <section className="card" style={{ maxWidth: '100%' }}>
      <div className="topo-perfil">
        <div>
          <h2>Punições (Admin Global)</h2>
          <p className="subtitulo" style={{ marginBottom: 0 }}>
            Consulte o histórico de penalidades e gerencie restrições ou bloqueios.
          </p>
        </div>
      </div>

      {erro && <div className="alerta alerta-erro">{erro}</div>}
      {sucesso && <div className="alerta alerta-sucesso">{sucesso}</div>}

      {/* Filtro / Alvo */}
      <form
        onSubmit={handleConsultar}
        style={{
          display: 'flex',
          gap: '0.75rem',
          marginBottom: '1.5rem',
          flexWrap: 'wrap',
          alignItems: 'flex-end',
        }}
      >
        <div className="campo" style={{ width: '190px', marginBottom: 0 }}>
          <label htmlFor="punicao-tipo-alvo">Tipo de Alvo</label>
          <select
            id="punicao-tipo-alvo"
            value={tipoAlvo}
            onChange={(e) => {
                const novoTipo = e.target.value as TipoAlvoPunicao;
                setTipoAlvo(novoTipo);
                setUsuarioSelecionado(null);
                setOrganizacaoSelecionada(null);
                setAlvoId('');
                setRestricao('');
                setConsultado(false);
            }}
          >
            <option value="USUARIO">Usuário</option>
            <option value="ORGANIZACAO">Organização</option>
          </select>
        </div>

        {tipoAlvo === 'USUARIO' ? (
        <SeletorUsuarioModal
            selecionado={usuarioSelecionado}
            alvoIdFallback={alvoId}
            onSelecionar={(u) => {
            setUsuarioSelecionado(u);
            setAlvoId(u.id);
            buscarHistorico('USUARIO', u.id);
            }}
            onLimpar={() => {
            setUsuarioSelecionado(null);
            setAlvoId('');
            setHistorico([]);
            setConsultado(false);
            }}
        />
        ) : (
        <SeletorOrganizacaoModal
            selecionada={organizacaoSelecionada}
            alvoIdFallback={alvoId}
            onSelecionar={(org) => {
            setOrganizacaoSelecionada(org);
            setAlvoId(org.id);
            buscarHistorico('ORGANIZACAO', org.id);
            }}
            onLimpar={() => {
            setOrganizacaoSelecionada(null);
            setAlvoId('');
            setHistorico([]);
            setConsultado(false);
            }}
        />
        )}

        <button
          type="submit"
          className="btn-secundario"
          style={{ height: '42px', padding: '0 1.25rem' }}
          disabled={carregando}
        >
          {carregando ? 'Buscando...' : 'Consultar histórico'}
        </button>
      </form>

      {/* Formulário de aplicação (somente SYSADMIN / OPERADOR) */}
      {podeGerenciar && (
        <form
          onSubmit={handleAplicar}
          style={{
            border: '1px solid var(--cor-borda)',
            background: 'var(--cor-superficie-elevada)',
            borderRadius: 'var(--raio-md)',
            padding: '1.25rem',
            marginBottom: '1.5rem',
          }}
        >
          <h3 style={{ marginBottom: '0.75rem' }}>Aplicar nova punição</h3>

          <div
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))',
              gap: '0.75rem',
              marginBottom: '0.75rem',
            }}
          >
            <div className="campo" style={{ marginBottom: 0 }}>
              <label htmlFor="punicao-tipo">Tipo</label>
              <select
                id="punicao-tipo"
                value={tipo}
                onChange={(e) => {
                  const novo = e.target.value as TipoPunicao;
                  setTipo(novo);
                  if (novo !== 'LIMITACAO') setRestricao('');
                }}
              >
                <option value="ADVERTENCIA">Advertência</option>
                <option value="LIMITACAO">Limitação</option>
                <option value="BLOQUEIO_TEMPORARIO">Bloqueio temporário</option>
                <option value="BLOQUEIO_PERMANENTE">Bloqueio permanente</option>
              </select>
            </div>

            {tipo === 'LIMITACAO' && (
              <div className="campo" style={{ marginBottom: 0 }}>
                <label htmlFor="punicao-restricao">Restrição Funcional</label>
                <select
                  id="punicao-restricao"
                  value={restricao}
                  onChange={(e) =>
                    setRestricao(e.target.value as RestricaoFuncional | '')
                  }
                  required
                >
                  <option value="">Selecione...</option>
                  {restricoesDisponiveis.map((item) => (
                    <option key={item.valor} value={item.valor}>
                      {item.rotulo}
                    </option>
                  ))}
                </select>
              </div>
            )}

            {(tipo === 'LIMITACAO' || tipo === 'BLOQUEIO_TEMPORARIO') && (
              <div className="campo" style={{ marginBottom: 0 }}>
                <label htmlFor="punicao-expira">Expira em (opcional)</label>
                <input
                  id="punicao-expira"
                  type="datetime-local"
                  value={expiraEmLocal}
                  onChange={(e) => setExpiraEmLocal(e.target.value)}
                />
              </div>
            )}
          </div>

          <div className="campo">
            <label htmlFor="punicao-motivo">Motivo (máx. 500 caracteres)</label>
            <input
              id="punicao-motivo"
              type="text"
              maxLength={500}
              required
              placeholder="Descreva o motivo da punição"
              value={motivo}
              onChange={(e) => setMotivo(e.target.value)}
            />
          </div>

          <button
            type="submit"
            className="btn-primario"
            style={{ width: 'auto', marginTop: 0, padding: '0.6rem 1.25rem' }}
            disabled={aplicando}
          >
            {aplicando ? 'Aplicando...' : 'Aplicar punição'}
          </button>
        </form>
      )}

      {/* Histórico */}
      <h3>Histórico</h3>
      {carregando ? (
        <p className="estado-carregando">Carregando histórico...</p>
      ) : !consultado ? (
        <p className="subtitulo">
          Informe o tipo e o UUID do alvo acima para visualizar o histórico.
        </p>
      ) : historico.length === 0 ? (
        <p className="subtitulo">Nenhuma punição registrada para este alvo.</p>
      ) : (
        <ul
          style={{
            listStyle: 'none',
            padding: 0,
            margin: '0.75rem 0 0',
            display: 'grid',
            gap: '0.75rem',
          }}
        >
          {historico.map((p) => (
            <li
              key={p.id}
              style={{
                border: '1px solid var(--cor-borda)',
                background: 'var(--cor-superficie-elevada)',
                borderRadius: 'var(--raio-md)',
                padding: '1rem',
              }}
            >
              <div
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  gap: '0.75rem',
                  flexWrap: 'wrap',
                }}
              >
                <div>
                  <strong>
                    {p.tipo}
                    {p.restricao ? ` — ${p.restricao}` : ''}
                  </strong>
                  <div style={{ fontSize: '0.88rem', marginTop: '0.2rem' }}>
                    {p.motivo}
                  </div>
                  <div
                    style={{
                      fontSize: '0.78rem',
                      color: 'var(--cor-texto-suave)',
                      marginTop: '0.3rem',
                    }}
                  >
                    Criada em: {new Date(p.criadoEm).toLocaleString('pt-BR')}
                    {p.expiraEm
                      ? ` • Expira em: ${new Date(p.expiraEm).toLocaleString('pt-BR')}`
                      : ''}
                  </div>
                  {p.status === 'REVOGADA' && p.motivoRevogacao && (
                    <div
                      style={{
                        fontSize: '0.8rem',
                        color: 'var(--cor-texto-secundario)',
                        marginTop: '0.3rem',
                      }}
                    >
                      Revogada em:{' '}
                      {p.revogadaEm
                        ? new Date(p.revogadaEm).toLocaleString('pt-BR')
                        : '-'}{' '}
                      • Motivo: {p.motivoRevogacao}
                    </div>
                  )}
                  {p.status === 'PERDOADA' && p.motivoPerdao && (
                    <div
                      style={{
                        fontSize: '0.8rem',
                        color: 'var(--cor-texto-secundario)',
                        marginTop: '0.3rem',
                      }}
                    >
                      Perdoada em:{' '}
                      {p.perdoadaEm
                        ? new Date(p.perdoadaEm).toLocaleString('pt-BR')
                        : '-'}{' '}
                      • Motivo: {p.motivoPerdao}
                    </div>
                  )}
                </div>

                <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                  <span className="badge-status">{LABEL_STATUS_PUNICAO[p.status]}</span>
                  {/* Advertencia nao possui revogacao nem perdao; apenas
                      LIMITACAO/BLOQUEIO_* ativas podem ser revogadas/perdoadas. */}
                  {podeGerenciar && podeRevogarOuPerdoar(p) && (
                    <>
                      <button
                        type="button"
                        className="btn-secundario"
                        onClick={() => {
                          setRevogandoId(p.id);
                          setMotivoRevogacao('');
                          setPerdoandoId(null);
                        }}
                      >
                        Revogar
                      </button>
                      <button
                        type="button"
                        className="btn-secundario"
                        onClick={() => {
                          setPerdoandoId(p.id);
                          setMotivoPerdao('');
                          setRevogandoId(null);
                        }}
                      >
                        Perdoar
                      </button>
                    </>
                  )}
                </div>
              </div>

              {revogandoId === p.id && (
                <form
                  onSubmit={handleConfirmarRevogacao}
                  style={{
                    marginTop: '0.85rem',
                    paddingTop: '0.85rem',
                    borderTop: '1px solid var(--cor-borda)',
                    display: 'flex',
                    gap: '0.5rem',
                    flexWrap: 'wrap',
                  }}
                >
                  <input
                    type="text"
                    required
                    maxLength={500}
                    placeholder="Motivo da revogação"
                    value={motivoRevogacao}
                    onChange={(e) => setMotivoRevogacao(e.target.value)}
                    style={{
                      flex: 1,
                      minWidth: '220px',
                      padding: '0.55rem 0.75rem',
                      borderRadius: 'var(--raio-sm)',
                      border: '1px solid var(--cor-borda-input)',
                      background: 'var(--cor-superficie)',
                      color: 'var(--cor-texto)',
                    }}
                  />
                  <button
                    type="submit"
                    className="btn-primario"
                    style={{ width: 'auto', marginTop: 0, padding: '0.55rem 1rem' }}
                    disabled={enviandoRevogacao}
                  >
                    {enviandoRevogacao ? 'Revogando...' : 'Confirmar revogação'}
                  </button>
                  <button
                    type="button"
                    className="btn-secundario"
                    onClick={() => {
                      setRevogandoId(null);
                      setMotivoRevogacao('');
                    }}
                  >
                    Cancelar
                  </button>
                </form>
              )}

              {perdoandoId === p.id && (
                <form
                  onSubmit={handleConfirmarPerdao}
                  style={{
                    marginTop: '0.85rem',
                    paddingTop: '0.85rem',
                    borderTop: '1px solid var(--cor-borda)',
                    display: 'flex',
                    gap: '0.5rem',
                    flexWrap: 'wrap',
                  }}
                >
                  <input
                    type="text"
                    required
                    maxLength={500}
                    placeholder="Motivo do perdão"
                    value={motivoPerdao}
                    onChange={(e) => setMotivoPerdao(e.target.value)}
                    style={{
                      flex: 1,
                      minWidth: '220px',
                      padding: '0.55rem 0.75rem',
                      borderRadius: 'var(--raio-sm)',
                      border: '1px solid var(--cor-borda-input)',
                      background: 'var(--cor-superficie)',
                      color: 'var(--cor-texto)',
                    }}
                  />
                  <button
                    type="submit"
                    className="btn-primario"
                    style={{ width: 'auto', marginTop: 0, padding: '0.55rem 1rem' }}
                    disabled={enviandoPerdao}
                  >
                    {enviandoPerdao ? 'Perdoando...' : 'Confirmar perdão'}
                  </button>
                  <button
                    type="button"
                    className="btn-secundario"
                    onClick={() => {
                      setPerdoandoId(null);
                      setMotivoPerdao('');
                    }}
                  >
                    Cancelar
                  </button>
                </form>
              )}
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}