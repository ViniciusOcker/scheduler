import { describe, expect, it } from 'vitest';
import { AxiosError, AxiosHeaders } from 'axios';
import { extrairErroApi } from './problemDetail';

describe('extrairErroApi', () => {
  it('deve extrair detail, status, type e erros de campos de um ProblemDetail', () => {
    const axiosError = new AxiosError(
      'Request failed',
      'ERR_BAD_REQUEST',
      undefined,
      undefined,
      {
        status: 400,
        statusText: 'Bad Request',
        headers: {},
        config: { headers: new AxiosHeaders() },
        data: {
          type: 'urn:scheduler:erro:validacao',
          title: 'Dados de entrada invalidos',
          status: 400,
          detail: 'Um ou mais campos falharam na validacao.',
          erros: {
            email: 'E-mail invalido',
          },
        },
      }
    );

    const resultado = extrairErroApi(axiosError);

    expect(resultado.mensagem).toBe('Um ou mais campos falharam na validacao.');
    expect(resultado.status).toBe(400);
    expect(resultado.type).toBe('urn:scheduler:erro:validacao');
    expect(resultado.errosCampos).toEqual({ email: 'E-mail invalido' });
  });

  it('deve usar title como fallback quando detail estiver ausente', () => {
    const axiosError = new AxiosError(
      'Conflict',
      'ERR_BAD_REQUEST',
      undefined,
      undefined,
      {
        status: 409,
        statusText: 'Conflict',
        headers: {},
        config: { headers: new AxiosHeaders() },
        data: {
          title: 'E-mail ja cadastrado',
        },
      }
    );

    const resultado = extrairErroApi(axiosError);

    expect(resultado.mensagem).toBe('E-mail ja cadastrado');
    expect(resultado.status).toBe(409);
  });

  it('deve retornar mensagem de conexao quando nao houver resposta do servidor', () => {
    const axiosError = new AxiosError('Network Error', 'ERR_NETWORK');

    const resultado = extrairErroApi(axiosError);

    expect(resultado.mensagem).toContain('Nao foi possivel conectar ao servidor');
    expect(resultado.status).toBeUndefined();
  });

  it('deve retornar mensagem padrao para excecoes nao Axios', () => {
    const resultado = extrairErroApi(new Error('Falha qualquer'));

    expect(resultado.mensagem).toBe('Ocorreu um erro inesperado.');
  });
});