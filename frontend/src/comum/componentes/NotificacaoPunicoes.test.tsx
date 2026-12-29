import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it } from 'vitest';
import type { PunicaoUsuarioResponse } from '../../usuario/tipos/usuario.types';
import { NotificacaoPunicoes } from './NotificacaoPunicoes';

function punicao(overrides: Partial<PunicaoUsuarioResponse> = {}): PunicaoUsuarioResponse {
  return {
    id: 'punicao-1',
    tipoAlvo: 'USUARIO',
    alvoId: 'usuario-1',
    tipo: 'LIMITACAO',
    restricao: 'CRIAR_ORGANIZACAO',
    motivo: 'Uso inadequado de organizações',
    aplicadoPorId: 'admin-1',
    expiraEm: '2027-01-01T12:00:00Z',
    ativa: true,
    status: 'ATIVA',
    revogadaEm: null,
    revogadaPorId: null,
    motivoRevogacao: null,
    perdoadaEm: null,
    perdoadaPorId: null,
    motivoPerdao: null,
    criadoEm: '2026-12-29T12:00:00Z',
    ...overrides,
  };
}

describe('NotificacaoPunicoes (banner de limitações ativas)', () => {
  beforeEach(() => {
    // componente puro (props): sem mocks de servico
  });

  it('renderiza limitação ativa com tipo, restrição, motivo e expiração', () => {
    render(<NotificacaoPunicoes limitacoes={[punicao()]} />);

    expect(screen.getByRole('alert')).toBeTruthy();
    expect(screen.getByText('Limitação')).toBeTruthy();
    expect(screen.getByText(/Criar organizações/)).toBeTruthy();
    expect(screen.getByText(/Uso inadequado de organizações/)).toBeTruthy();
    expect(screen.getByText(/Expira em:/)).toBeTruthy();
  });

  it('não renderiza nada quando não há limitações ativas (ex.: só advertência)', () => {
    const { container } = render(<NotificacaoPunicoes limitacoes={[]} />);

    expect(container.querySelector('[role="alert"]')).toBeNull();
  });

  it('renderiza uma entrada por limitação ativa recebida', () => {
    render(
      <NotificacaoPunicoes
        limitacoes={[
          punicao({ id: 'l1', restricao: 'CRIAR_ORGANIZACAO' }),
          punicao({ id: 'l2', restricao: 'ACEITAR_CONVITES', motivo: 'Outro motivo' }),
        ]}
      />
    );

    expect(screen.getAllByRole('alert').length).toBe(1);
    expect(screen.getAllByText(/Motivo:/).length).toBe(2);
  });

  it('permite dispensar o banner', async () => {
    render(<NotificacaoPunicoes limitacoes={[punicao()]} />);

    const fechar = screen.getByRole('button', { name: 'Dispensar aviso de limitações' });
    await userEvent.setup().click(fechar);

    expect(screen.queryByRole('alert')).toBeNull();
  });
});