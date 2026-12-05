import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../../comum/contextos/AuthContext';
import { extrairErroApi } from '../../comum/api/problemDetail';

const loginSchema = z.object({
  email: z.string().min(1, 'E-mail e obrigatorio').email('E-mail invalido'),
  senha: z.string().min(1, 'Senha e obrigatoria'),
});

type LoginFormData = z.infer<typeof loginSchema>;

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [erroGeral, setErroGeral] = useState<string | null>(null);

  const mensagemSucessoCadastro = (location.state as { mensagem?: string } | null)?.mensagem;

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginFormData>({
    resolver: zodResolver(loginSchema),
  });

  async function onSubmit(dados: LoginFormData) {
    setErroGeral(null);
    try {
      await login(dados);
      navigate('/perfil', { replace: true });
    } catch (erro) {
      const problema = extrairErroApi(erro);
      setErroGeral(problema.mensagem);
    }
  }

  return (
    <main className="container-auth">
      <section className="card">
        <h1>Entrar no Scheduler</h1>
        <p className="subtitulo">Acesse sua conta para gerenciar agendamentos.</p>

        {mensagemSucessoCadastro && (
          <div className="alerta alerta-sucesso" role="status">
            {mensagemSucessoCadastro}
          </div>
        )}

        {erroGeral && (
          <div className="alerta alerta-erro" role="alert">
            {erroGeral}
          </div>
        )}

        <form onSubmit={handleSubmit(onSubmit)} noValidate>
          <div className="campo">
            <label htmlFor="email">E-mail</label>
            <input id="email" type="email" autoComplete="email" {...register('email')} />
            {errors.email && <span className="erro-campo">{errors.email.message}</span>}
          </div>

          <div className="campo">
            <label htmlFor="senha">Senha</label>
            <input id="senha" type="password" autoComplete="current-password" {...register('senha')} />
            {errors.senha && <span className="erro-campo">{errors.senha.message}</span>}
          </div>

          <button type="submit" className="btn-primario" disabled={isSubmitting}>
            {isSubmitting ? 'Entrando...' : 'Entrar'}
          </button>
        </form>

        <p className="rodape-link">
          Ainda nao tem conta? <Link to="/registrar">Cadastre-se</Link>
        </p>
      </section>
    </main>
  );
}
