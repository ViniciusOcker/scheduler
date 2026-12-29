import { useEffect, useState } from 'react';
import { usuarioService } from '../servicos/usuarioService';
import type { HistoricoPunicoesResponse } from '../tipos/usuario.types';
import { HistoricoPunicoesLista } from '../../comum/componentes/HistoricoPunicoesLista';
import { extrairErroApi } from '../../comum/api/problemDetail';

/**
 * Aba "Punições" (Minha Conta): contador de strikes + historico completo de
 * punicoes do usuario autenticado (ativas, perdoadas e revogadas).
 */
export function MinhasPunicoesPage() {
  const [historico, setHistorico] = useState<HistoricoPunicoesResponse | null>(null);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState<string | null>(null);

  useEffect(() => {
    let cancelado = false;
    usuarioService
      .buscarMinhasPunicoes()
      .then((dados) => {
        if (!cancelado) setHistorico(dados);
      })
      .catch((err) => {
        if (!cancelado) setErro(extrairErroApi(err).mensagem);
      })
      .finally(() => {
        if (!cancelado) setCarregando(false);
      });
    return () => {
      cancelado = true;
    };
  }, []);

  if (carregando) {
    return <p className="estado-carregando">Carregando punições...</p>;
  }

  if (erro) {
    return <div className="alerta alerta-erro">{erro}</div>;
  }

  return (
    <section className="card" style={{ maxWidth: '100%' }}>
      <div className="topo-perfil">
        <div>
          <h2>Minhas Punições</h2>
          <p className="subtitulo" style={{ marginBottom: 0 }}>
            Historico completo de punicoes da sua conta e contagem de strikes.
          </p>
        </div>
      </div>

      <HistoricoPunicoesLista
        punicoes={historico?.punicoes ?? []}
        strikes={historico?.strikes ?? 0}
      />
    </section>
  );
}