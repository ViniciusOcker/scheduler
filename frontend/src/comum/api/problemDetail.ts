import axios from 'axios';

export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  timestamp?: string;
  erros?: Record<string, string>;
}

export interface ErroApiNormalizado {
  mensagem: string;
  status?: number;
  type?: string;
  errosCampos?: Record<string, string>;
}

export function extrairErroApi(erro: unknown): ErroApiNormalizado {
  if (axios.isAxiosError(erro)) {
    const dados = erro.response?.data as ProblemDetail | undefined;

    if (dados && (dados.detail || dados.title)) {
      return {
        mensagem: dados.detail ?? dados.title ?? 'Erro na requisicao.',
        status: dados.status ?? erro.response?.status,
        type: dados.type,
        errosCampos: dados.erros,
      };
    }

    if (!erro.response) {
      return {
        mensagem: 'Nao foi possivel conectar ao servidor. Verifique se a API esta ativa.',
      };
    }
  }

  return {
    mensagem: 'Ocorreu um erro inesperado.',
  };
}