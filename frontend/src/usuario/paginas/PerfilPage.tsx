import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { useAuth } from '../../comum/contextos/AuthContext';
import { EmailMascarado } from '../../comum/componentes/EmailMascarado';
import { extrairErroApi } from '../../comum/api/problemDetail';
import { LABEL_STATUS_USUARIO, formatarPapelGlobal } from '../../comum/utils/papeis';
import { usuarioService } from '../servicos/usuarioService';

const perfilSchema = z.object({
  nome: z.string().trim().min(1, 'Nome e obrigatorio').max(100, 'Maximo de 100 caracteres'),
  sobrenome: z
    .string()
    .trim()
    .min(1, 'Sobrenome e obrigatorio')
    .max(150, 'Maximo de 150 caracteres'),
});

type PerfilFormData = z.infer<typeof perfilSchema>;

export function PerfilPage() {
  const { usuario, atualizarUsuario } = useAuth();
  const [erroGeral, setErroGeral] = useState<string | null>(null);
  const [sucesso, setSucesso] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    setError,
    reset,
    formState: { errors, isSubmitting, isDirty },
  } = useForm<PerfilFormData>({
    resolver: zodResolver(perfilSchema),
    values: usuario ? { nome: usuario.nome, sobrenome: usuario.sobrenome } : undefined,
  });

  if (!usuario) {
    return null;
  }

  const papeisFormatados =
    usuario.papeisGlobais?.length > 0
      ? usuario.papeisGlobais.map((papel) => formatarPapelGlobal(papel)).join(', ')
      : 'Nenhum';

  async function onSubmit(dados: PerfilFormData) {
    setErroGeral(null);
    setSucesso(null);
    try {
      const atualizado = await usuarioService.atualizarMeuPerfil(dados);
      // Reflete o novo nome/sobrenome imediatamente (header, saudos, contexto)
      // sem exigir F5.
      atualizarUsuario(atualizado);
      reset(dados);
      setSucesso('Perfil atualizado com sucesso.');
    } catch (erro) {
      const problema = extrairErroApi(erro);
      if (problema.errosCampos) {
        Object.entries(problema.errosCampos).forEach(([campo, mensagem]) => {
          if (campo in dados) {
            setError(campo as keyof PerfilFormData, { message: mensagem });
          }
        });
      }
      setErroGeral(problema.mensagem);
    }
  }

  return (
    <main className="container-painel">
      <section className="card">
        <div className="topo-perfil">
          <h2>Meu Perfil</h2>
          <span className="badge-status">{LABEL_STATUS_USUARIO[usuario.status]}</span>
        </div>

        <dl className="lista-dados">
          <div>
            <dt>E-mail</dt>
            <dd>
              <EmailMascarado email={usuario.email} />
            </dd>
          </div>
          <div>
            <dt>Perfil do sistema</dt>
            <dd>{papeisFormatados}</dd>
          </div>
          <div>
            <dt>Cadastrado em</dt>
            <dd>{new Date(usuario.criadoEm).toLocaleString('pt-BR')}</dd>
          </div>
        </dl>

        <h3 className="titulo-secao">Editar dados pessoais</h3>
        <p className="subtitulo">
          O e-mail e a sua identidade de acesso e nao pode ser alterado por aqui.
        </p>

        {erroGeral && (
          <div className="alerta alerta-erro" role="alert">
            {erroGeral}
          </div>
        )}
        {sucesso && (
          <div className="alerta alerta-sucesso" role="status">
            {sucesso}
          </div>
        )}

        <form onSubmit={handleSubmit(onSubmit)} noValidate>
          <div className="campo">
            <label htmlFor="perfil-nome">Nome</label>
            <input id="perfil-nome" type="text" autoComplete="given-name" {...register('nome')} />
            {errors.nome && <span className="erro-campo">{errors.nome.message}</span>}
          </div>

          <div className="campo">
            <label htmlFor="perfil-sobrenome">Sobrenome</label>
            <input
              id="perfil-sobrenome"
              type="text"
              autoComplete="family-name"
              {...register('sobrenome')}
            />
            {errors.sobrenome && <span className="erro-campo">{errors.sobrenome.message}</span>}
          </div>

          <button
            type="submit"
            className="btn-primario"
            disabled={isSubmitting || !isDirty}
          >
            {isSubmitting ? 'Salvando...' : 'Salvar alterações'}
          </button>
        </form>
      </section>
    </main>
  );
}