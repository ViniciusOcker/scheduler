import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import type { PunicaoUsuarioResponse } from '../../usuario/tipos/usuario.types';
import { ModalPunicaoOrganizacao } from './ModalPunicaoOrganizacao';

function punicao(overrides: Partial<PunicaoUsuarioResponse> = {}): PunicaoUsuarioResponse {
  return {
    id: 'p1',
    tipoAlvo: 'ORGANIZACAO',
    alvoId: 'org-1',
    tipo: 'LIMITACAO',
    restricao: 'ENVIAR_CONVITES',
    motivo: 'Spam de convites',
    aplicadoPorId: 'a1',
    expiraEm: '2027-02-01T12:00:00Z',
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

describe('ModalPunicaoOrganizacao', () => {
  it('resume limitação ativa com tipo, restrição, motivo e expiração', () => {
    render(<ModalPunicaoOrganizacao punicoes={[punicao()]} onFechar={() => {}} />);

    expect(screen.getByRole('dialog', { name: 'Punições ativas na organização' })).toBeTruthy();
    expect(screen.getByText('Limitação')).toBeTruthy();
    expect(screen.getByText(/Enviar convites/)).toBeTruthy();
    expect(screen.getByText(/Spam de convites/)).toBeTruthy();
    expect(screen.getByText(/Expira em:/)).toBeTruthy();
    expect(screen.getByText(/limitações funcionais/i)).toBeTruthy();
  });

  it('avisa modo somente leitura quando ha bloqueio ativo', () => {
    render(
      <ModalPunicaoOrganizacao
        punicoes={[punicao({ tipo: 'BLOQUEIO_PERMANENTE', restricao: null, motivo: 'Irregularidade' })]}
        onFechar={() => {}}
      />
    );

    expect(screen.getByText(/modo somente leitura/i)).toBeTruthy();
    expect(screen.getByText('Bloqueio permanente')).toBeTruthy();
    expect(screen.getByText(/Sem data de expiração/)).toBeTruthy();
  });

  it('botão Fechar dispara o callback', async () => {
    const onFechar = vi.fn();
    render(<ModalPunicaoOrganizacao punicoes={[punicao()]} onFechar={onFechar} />);

    await userEvent.setup().click(screen.getByRole('button', { name: 'Fechar' }));

    expect(onFechar).toHaveBeenCalledOnce();
  });

  it('não renderiza nada sem punições ativas', () => {
    const { container } = render(<ModalPunicaoOrganizacao punicoes={[]} onFechar={() => {}} />);

    expect(container.firstChild).toBeNull();
  });
});