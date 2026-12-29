import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Link, useNavigate } from 'react-router-dom';
import { usuarioService } from '../servicos/usuarioService';
import { extrairErroApi } from '../../comum/api/problemDetail';

const registroSchema = z.object({
  nome: z.string().trim().min(1, 'Nome e obrigatorio').max(100, 'Maximo de 100 caracteres'),
  sobrenome: z.string().trim().min(1, 'Sobrenome e obrigatorio').max(150, 'Maximo de 150 caracteres'),
  email: z.string().trim().min(1, 'E-mail e obrigatorio').email('E-mail invalido').max(255),
  senha: z.string().min(8, 'Senha deve ter no minimo 8 caracteres').max(100),
});

type RegistroFormData = z.infer<typeof registroSchema>;

export function RegistroPage() {
  const navigate = useNavigate();
  const [erroGeral, setErroGeral] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<RegistroFormData>({
    resolver: zodResolver(registroSchema),
  });

  async function onSubmit(dados: RegistroFormData) {
    setErroGeral(null);
    try {
      await usuarioService.registrar(dados);
      navigate('/login', {
        replace: true,
        state: { mensagem: 'Cadastro realizado com sucesso! Faca login para continuar.' },
      });
    } catch (erro) {
      const problema = extrairErroApi(erro);
      if (problema.errosCampos) {
        Object.entries(problema.errosCampos).forEach(([campo, mensagem]) => {
          if (campo in dados) {
            setError(campo as keyof RegistroFormData, { message: mensagem });
          }
        });
      }
      setErroGeral(problema.mensagem);
    }
  }

  return (
    <main className="container-auth">
      <section className="card">
        <h1>Criar Conta</h1>
        <p className="subtitulo">Preencha seus dados para acessar o sistema.</p>

        {erroGeral && (
          <div className="alerta alerta-erro" role="alert">
            {erroGeral}
          </div>
        )}

        <form onSubmit={handleSubmit(onSubmit)} noValidate>
          <div className="campo">
            <label htmlFor="nome">Nome</label>
            <input id="nome" type="text" autoComplete="given-name" {...register('nome')} />
            {errors.nome && <span className="erro-campo">{errors.nome.message}</span>}
          </div>

          <div className="campo">
            <label htmlFor="sobrenome">Sobrenome</label>
            <input id="sobrenome" type="text" autoComplete="family-name" {...register('sobrenome')} />
            {errors.sobrenome && <span className="erro-campo">{errors.sobrenome.message}</span>}
          </div>

          <div className="campo">
            <label htmlFor="email">E-mail</label>
            <input id="email" type="email" autoComplete="email" {...register('email')} />
            {errors.email && <span className="erro-campo">{errors.email.message}</span>}
          </div>

          <div className="campo">
            <label htmlFor="senha">Senha</label>
            <input id="senha" type="password" autoComplete="new-password" {...register('senha')} />
            {errors.senha && <span className="erro-campo">{errors.senha.message}</span>}
          </div>

          <button type="submit" className="btn-primario" disabled={isSubmitting}>
            {isSubmitting ? 'Cadastrando...' : 'Criar conta'}
          </button>
        </form>

        <p className="rodape-link">
          Ja possui cadastro? <Link to="/login">Entrar</Link>
        </p>
      </section>
    </main>
  );
}