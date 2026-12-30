package io.github.viniciusocker.scheduler.organizacao;

import io.github.viniciusocker.scheduler.comum.auditoria.AuditoriaLogService;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrganizacaoCicloVidaSchedulerTest {

    @Mock
    private OrganizacaoRepository organizacaoRepository;
    @Mock
    private MembroOrganizacaoRepository membroRepository;
    @Mock
    private ConviteOrganizacaoRepository conviteRepository;
    @Mock
    private AuditoriaOrganizacaoRepository auditoriaRepository;
    @Mock
    private AuditoriaLogService auditoriaLog;

    @InjectMocks
    private OrganizacaoCicloVidaScheduler scheduler;

    @Test
    @DisplayName("Deve excluir logicamente organizacoes ativas sem atividade ha mais de 180 dias")
    void deveExcluirLogicamenteSemAtividade() {
        Organizacao inativa = Organizacao.builder()
                .id(UUID.randomUUID())
                .nome("Clinica Antiga")
                .status(StatusOrganizacao.ATIVA)
                .ultimaAtividadeEm(Instant.now().minus(190, ChronoUnit.DAYS))
                .build();

        when(organizacaoRepository.findByStatusAndUltimaAtividadeEmBefore(eq(StatusOrganizacao.ATIVA), any(Instant.class)))
                .thenReturn(List.of(inativa));

        int total = scheduler.excluirLogicamenteSemAtividade();

        assertEquals(1, total);
        assertEquals(StatusOrganizacao.EXCLUIDA, inativa.getStatus());
        assertNotNull(inativa.getExcluidaEm());
        assertNotNull(inativa.getExclusaoFisicaPrevistaPara());
        verify(organizacaoRepository).saveAll(List.of(inativa));
    }

    @Test
    @DisplayName("Deve executar purga fisica removendo auditoria, convites, membros e organizacao")
    void deveExecutarPurgaFisica() {
        UUID orgId = UUID.randomUUID();
        Organizacao paraExpurgo = Organizacao.builder()
                .id(orgId)
                .nome("Clinica Expurgada")
                .status(StatusOrganizacao.EXCLUIDA)
                .excluidaEm(Instant.now().minus(35, ChronoUnit.DAYS))
                .exclusaoFisicaPrevistaPara(Instant.now().minus(5, ChronoUnit.DAYS))
                .build();

        when(organizacaoRepository.findByStatusAndExclusaoFisicaPrevistaParaBefore(eq(StatusOrganizacao.EXCLUIDA), any(Instant.class)))
                .thenReturn(List.of(paraExpurgo));

        int total = scheduler.executarPurgaFisica();

        assertEquals(1, total);
        verify(auditoriaRepository).deleteByOrganizacaoId(orgId);
        verify(conviteRepository).deleteByOrganizacaoId(orgId);
        verify(membroRepository).deleteByOrganizacaoId(orgId);
        verify(organizacaoRepository).delete(paraExpurgo);
    }

    @Test
    @DisplayName("Deve retornar zero quando nao houver organizacoes para expurgo fisico")
    void deveRetornarZeroQuandoSemExpurgo() {
        when(organizacaoRepository.findByStatusAndExclusaoFisicaPrevistaParaBefore(eq(StatusOrganizacao.EXCLUIDA), any(Instant.class)))
                .thenReturn(List.of());

        assertEquals(0, scheduler.executarPurgaFisica());
        verifyNoInteractions(auditoriaRepository, conviteRepository, membroRepository);
        verify(organizacaoRepository, never()).delete(any());
    }
}