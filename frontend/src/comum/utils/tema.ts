/**
 * Preferencia de tema da interface: `claro`, `escuro` ou `sistema` (padrao —
 * segue o `prefers-color-scheme` do sistema operacional). Persistida em
 * localStorage e aplicada como `data-theme` em `document.documentElement`.
 *
 * O script inline no `index.html` aplica o atributo antes do primeiro paint
 * (sem flash); este modulo cuida da leitura/gravacao e das trocas em runtime.
 */
export type PreferenciaTema = 'claro' | 'escuro' | 'sistema';

export const CHAVE_TEMA = 'scheduler:tema';

export const TEMAS: Array<{ valor: PreferenciaTema; rotulo: string }> = [
  { valor: 'claro', rotulo: 'Claro' },
  { valor: 'escuro', rotulo: 'Escuro' },
  { valor: 'sistema', rotulo: 'Sistema' },
];

function ehPreferenciaTema(valor: string | null): valor is PreferenciaTema {
  return valor === 'claro' || valor === 'escuro' || valor === 'sistema';
}

/** Le a preferencia salva; sem valor valido, o padrao e `sistema`. */
export function obterTema(): PreferenciaTema {
  try {
    const salvo = localStorage.getItem(CHAVE_TEMA);
    if (ehPreferenciaTema(salvo)) {
      return salvo;
    }
  } catch {
    // localStorage indisponivel (ex.: modo privado restrito): segue o padrao
  }
  return 'sistema';
}

/** Aplica o tema no <html> (o CSS reage ao atributo [data-theme]). */
export function aplicarTema(tema: PreferenciaTema): void {
  document.documentElement.setAttribute('data-theme', tema);
}

/** Persiste a preferencia; falhas de storage sao silenciosas. */
export function salvarTema(tema: PreferenciaTema): void {
  try {
    localStorage.setItem(CHAVE_TEMA, tema);
  } catch {
    // silencioso: a preferencia so vale para a sessao atual
  }
}