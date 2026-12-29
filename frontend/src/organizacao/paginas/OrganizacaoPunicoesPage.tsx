import { useEffect, useState } from 'react';
import { useOutletContext } from 'react-router-dom';
import { organizacaoService } from '../servicos/organizacaoService';
import type { HistoricoPunicoesResponse } from '../../usuario/tipos/usuario.types';
import { HistoricoPunicoesLista } from '../../comum/componentes/HistoricoPunicoesLista';
import { extrairErroApi } from '../../comum/api/problemDetail';
import type { OrganizacaoOutletContext } from '../layout/OrganizacaoLayout';

/**
 * Aba "Punições" da organizacao: contador de strikes + historico completo de
 * punicoes aplicadas a organizacao. Acesso: dono/gerencia (mesma regra da
 * auditoria); demais membros recebem erro da API exibido aqui.
 */
export function OrganizacaoPunicoesPage() {
  const { organizacao } = useOutletContext<OrganizacaoOutletContext>();
  const [historico, setHistorico] = useState<HistoricoPunicoesResponse | null>(null);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState<string | null>(null);

  useEffect(() => {
    let cancelado = false;
    organizacaoService
      .buscarPunicoesOrganizacao(organizacao.id)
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
  }, [organizacao.id]);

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
          <h2>Punições da organização</h2>
          <p className="subtitulo" style={{ marginBottom: 0 }}>
            Historico de punicoes aplicadas a {organizacao.nome} e contagem de
            strikes.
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