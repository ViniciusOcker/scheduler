import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import type { PunicaoUsuarioResponse } from '../../usuario/tipos/usuario.types';
import { ContaBloqueada } from './ContaBloqueada';

function bloqueio(overrides: Partial<PunicaoUsuarioResponse> = {}): PunicaoUsuarioResponse {
  return {
    id: 'bloqueio-1',
    tipoAlvo: 'USUARIO',
    alvoId: 'usuario-1',
    tipo: 'BLOQUEIO_TEMPORARIO',
    restricao: null,
    motivo: 'Conduta inadequada recorrente',
    aplicadoPorId: 'admin-1',
    expiraEm: '2027-01-15T18:30:00Z',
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

describe('ContaBloqueada', () => {
  it('exibe aviso, tipo, motivo e expiração em pt-BR para bloqueio temporário', () => {
    render(<ContaBloqueada bloqueio={bloqueio()} onLogout={() => {}} />);

    const expiracaoEsperada = new Date('2027-01-15T18:30:00Z').toLocaleString('pt-BR');

    expect(screen.getByRole('alert', { name: 'Conta bloqueada' })).toBeTruthy();
    expect(screen.getByRole('heading', { level: 1, name: 'Conta bloqueada' })).toBeTruthy();
    expect(screen.getByText('Bloqueio temporário')).toBeTruthy();
    expect(screen.getByText('Conduta inadequada recorrente')).toBeTruthy();
    expect(screen.getByText(expiracaoEsperada)).toBeTruthy();
  });

  it('indica tempo indeterminado para bloqueio permanente', () => {
    render(
      <ContaBloqueada
        bloqueio={bloqueio({
          tipo: 'BLOQUEIO_PERMANENTE',
          expiraEm: null,
          motivo: 'Bloqueio permanente em cascata',
        })}
        onLogout={() => {}}
      />
    );

    expect(screen.getByText('Bloqueio permanente')).toBeTruthy();
    expect(screen.getByText('Por tempo indeterminado')).toBeTruthy();
    expect(screen.queryByText(/Expira em/)).toBeNull();
  });

  it('botão Sair aciona o logout', async () => {
    const onLogout = vi.fn();
    render(<ContaBloqueada bloqueio={bloqueio()} onLogout={onLogout} />);

    await userEvent.setup().click(screen.getByRole('button', { name: 'Sair' }));

    expect(onLogout).toHaveBeenCalledOnce();
  });
});