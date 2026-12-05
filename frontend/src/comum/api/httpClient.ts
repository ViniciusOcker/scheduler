import axios from 'axios';

const CHAVE_TOKEN = 'scheduler.auth.token';
const CHAVE_EXPIRACAO = 'scheduler.auth.expiraEm';

export const sessaoStorage = {
  obterToken(): string | null {
    const token = localStorage.getItem(CHAVE_TOKEN);
    const expiraEm = localStorage.getItem(CHAVE_EXPIRACAO);

    if (!token || !expiraEm) {
      return null;
    }

    if (Date.now() >= Number(expiraEm)) {
      this.limpar();
      return null;
    }

    return token;
  },

  salvar(token: string, expiraEmSegundos: number): void {
    const expiraEmTimestamp = Date.now() + expiraEmSegundos * 1000;
    localStorage.setItem(CHAVE_TOKEN, token);
    localStorage.setItem(CHAVE_EXPIRACAO, String(expiraEmTimestamp));
  },

  limpar(): void {
    localStorage.removeItem(CHAVE_TOKEN);
    localStorage.removeItem(CHAVE_EXPIRACAO);
  },
};

export const httpClient = axios.create({
  baseURL: import.meta.env.VITE_API_URL ?? 'http://localhost:8080',
  headers: {
    'Content-Type': 'application/json',
  },
});

httpClient.interceptors.request.use((config) => {
  const token = sessaoStorage.obterToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});