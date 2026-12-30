import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import { EmailMascarado } from './EmailMascarado';

describe('EmailMascarado', () => {
  it('exibe o e-mail mascarado por padrao (dois primeiros caracteres do local-part)', () => {
    render(<EmailMascarado email="vinicius@gmail.com" />);

    expect(screen.getByText('vi***@gmail.com')).toBeTruthy();
    expect(screen.queryByText('vinicius@gmail.com')).toBeNull();
  });

  it('botao revela o e-mail real e volta a mascarar (aria-label dinamico)', async () => {
    const user = userEvent.setup();
    render(<EmailMascarado email="vi@gmail.com" />);

    const mostrar = screen.getByRole('button', { name: 'Mostrar e-mail' });
    await user.click(mostrar);

    expect(screen.getByText('vi@gmail.com')).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Ocultar e-mail' })).toBeTruthy();
    expect(screen.queryByText('vi***@gmail.com')).toBeNull();

    await user.click(screen.getByRole('button', { name: 'Ocultar e-mail' }));
    expect(screen.getByText('vi***@gmail.com')).toBeTruthy();
  });

  it('lida com local-part muito curto e e-mail sem dominio sem expor dados', () => {
    const { unmount } = render(<EmailMascarado email="a@x.com" />);
    expect(screen.getByText('a***@x.com')).toBeTruthy();
    unmount();

    render(<EmailMascarado email="ab" />);
    expect(screen.getByText('ab***')).toBeTruthy();
  });
});