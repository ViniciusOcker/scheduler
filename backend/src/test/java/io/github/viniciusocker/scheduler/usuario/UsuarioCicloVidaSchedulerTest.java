package io.github.viniciusocker.scheduler.usuario;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioCicloVidaSchedulerTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private UsuarioCicloVidaScheduler scheduler;

    @Test
    @DisplayName("Deve marcar como INATIVO usuarios ativos sem atividade ha mais de 180 dias")
    void deveInativarUsuariosSemAtividade() {
        Usuario usuario = Usuario.builder()
                .id(UUID.randomUUID())
                .nome("Vinicius")
                .sobrenome("Fagundes")
                .email("Vinicius@exemplo.com")
                .senhaHash("hash")
                .status(StatusUsuario.ATIVO)
                .ultimaAtividadeEm(Instant.now().minus(190, ChronoUnit.DAYS))
                .build();

        when(usuarioRepository.findByStatusAndUltimaAtividadeEmBefore(eq(StatusUsuario.ATIVO), any(Instant.class)))
                .thenReturn(List.of(usuario));

        int total = scheduler.inativarContasSemAtividade();

        assertEquals(1, total);
        assertEquals(StatusUsuario.INATIVO, usuario.getStatus());
        verify(usuarioRepository).saveAll(List.of(usuario));
    }

    @Test
    @DisplayName("Deve expurgar fisicamente usuarios excluidos cujo prazo de 30 dias venceu")
    void deveExecutarPurgaFisicaDeUsuariosExcluidos() {
        Usuario excluido = Usuario.builder()
                .id(UUID.randomUUID())
                .nome("Antigo")
                .sobrenome("Usuario")
                .email("antigo@exemplo.com")
                .senhaHash("hash")
                .status(StatusUsuario.EXCLUIDO)
                .excluidoEm(Instant.now().minus(31, ChronoUnit.DAYS))
                .exclusaoFisicaPrevistaPara(Instant.now().minus(1, ChronoUnit.DAYS))
                .build();

        when(usuarioRepository.findByStatusAndExclusaoFisicaPrevistaParaBefore(eq(StatusUsuario.EXCLUIDO), any(Instant.class)))
                .thenReturn(List.of(excluido));

        int total = scheduler.executarPurgaFisica();

        assertEquals(1, total);
        verify(usuarioRepository).deleteAll(List.of(excluido));
    }
}