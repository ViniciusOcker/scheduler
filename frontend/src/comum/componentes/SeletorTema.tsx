import { useState, type ChangeEvent } from 'react';
import {
  TEMAS,
  aplicarTema,
  obterTema,
  salvarTema,
  type PreferenciaTema,
} from '../utils/tema';

/**
 * Seletor de tema (Claro/Escuro/Sistema) exibido no header. A preferencia e
 * persistida em localStorage e aplicada imediatamente via `data-theme` no
 * <html> (o CSS reage ao atributo; `sistema` segue o prefers-color-scheme).
 */
export function SeletorTema() {
  const [tema, setTema] = useState<PreferenciaTema>(() => obterTema());

  function aoMudar(evento: ChangeEvent<HTMLSelectElement>) {
    const novo = evento.target.value as PreferenciaTema;
    setTema(novo);
    aplicarTema(novo);
    salvarTema(novo);
  }

  return (
    <div className="seletor-tema">
      <label htmlFor="seletor-tema" className="seletor-tema-rotulo">
        Tema
      </label>
      <select
        id="seletor-tema"
        value={tema}
        onChange={aoMudar}
        title="Aparência da interface"
      >
        {TEMAS.map((opcao) => (
          <option key={opcao.valor} value={opcao.valor}>
            {opcao.rotulo}
          </option>
        ))}
      </select>
    </div>
  );
}