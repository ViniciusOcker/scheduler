import { useState } from 'react';

/**
 * E-mail com privacidade por padrao: exibe o local-part mascarado
 * (ex.: `vi***@gmail.com` — dois primeiros caracteres + `***`, dominio
 * preservado) com um botao de olho para revelar/ocultar o valor real.
 * Uso comum: PerfilPage, listagens administrativas (dono da organizacao)
 * e paginas de membros.
 */
export function EmailMascarado({ email }: { email: string }) {
  const [revelado, setRevelado] = useState(false);

  const indiceArroba = email.indexOf('@');
  const local = indiceArroba >= 0 ? email.slice(0, indiceArroba) : email;
  const dominio = indiceArroba >= 0 ? email.slice(indiceArroba) : '';
  const prefixo = local.length > 0 ? local.slice(0, 2) : '';
  const emailMascarado = `${prefixo}***${dominio}`;

  return (
    <span className="email-mascarado">
      <span className="email-mascarado-valor">{revelado ? email : emailMascarado}</span>
      <button
        type="button"
        className="email-mascarado-toggle"
        aria-label={revelado ? 'Ocultar e-mail' : 'Mostrar e-mail'}
        title={revelado ? 'Ocultar e-mail' : 'Mostrar e-mail'}
        aria-pressed={revelado}
        onClick={() => setRevelado((atual) => !atual)}
      >
        <span aria-hidden="true">{revelado ? '🙈' : '👁️'}</span>
      </button>
    </span>
  );
}