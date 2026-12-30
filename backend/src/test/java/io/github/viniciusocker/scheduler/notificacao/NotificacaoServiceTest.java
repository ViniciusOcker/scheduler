package io.github.viniciusocker.scheduler.notificacao;

import io.github.viniciusocker.scheduler.notificacao.dto.NotificacaoDtos.MinhasNotificacoesResponse;
import io.github.viniciusocker.scheduler.notificacao.excecao.NotificacaoNaoEncontradaException;
import io.github.viniciusocker.scheduler.organizacao.MembroOrganizacao;
import io.github.viniciusocker.scheduler.organizacao.MembroOrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.Organizacao;
import io.github.viniciusocker.scheduler.organizacao.OrganizacaoRepository;
import io.github.viniciusocker.scheduler.organizacao.PapelOrganizacao;
import io.github.viniciusocker.scheduler.usuario.Usuario;
import io.github.viniciusocker.scheduler.usuario.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificacaoServiceTest {

    @Mock
    private NotificacaoRepository notificacaoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private OrganizacaoRepository organizacaoRepository;

    @Mock
    private MembroOrganizacaoRepository membroRepository;

    @InjectMocks
    private NotificacaoService notificacaoService;

    private Usuario usuario(UUID id) {
        return Usuario.builder().id(id).nome("Usuaria").sobrenome("Teste")
                .email("u" + id + "@exemplo.com").senhaHash("hash").build();
    }

    @Test
    @DisplayName("notificar deve persistir a notificacao nao lida com os dados informados")
    void notificarDevePersistirNotificacao() {
        UUID destinatario = UUID.randomUUID();
        UUID referencia = UUID.randomUUID();
        when(usuarioRepository.findById(destinatario)).thenReturn(Optional.of(usuario(destinatario)));
        when(notificacaoRepository.save(any(Notificacao.class))).thenAnswer(inv -> inv.getArgument(0));

        notificacaoService.notificar(destinatario, TipoNotificacao.ADVERTENCIA,
                "Advertencia registrada", "Motivo: spam", referencia);

        ArgumentCaptor<Notificacao> captor = ArgumentCaptor.forClass(Notificacao.class);
        verify(notificacaoRepository).save(captor.capture());
        Notificacao salva = captor.getValue();
        assertEquals(destinatario, salva.getUsuario().getId());
        assertEquals(TipoNotificacao.ADVERTENCIA, salva.getTipo());
        assertEquals("Advertencia registrada", salva.getTitulo());
        assertEquals("Motivo: spam", salva.getMensagem());
        assertEquals(referencia, salva.getReferenciaId());
        assertFalse(salva.isLida());
    }

    @Test
    @DisplayName("notificar com destinatario inexistente deve falhar explicitamente")
    void notificarDeveFalharComDestinatarioInexistente() {
        UUID inexistente = UUID.randomUUID();
        when(usuarioRepository.findById(inexistente)).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, () -> notificacaoService.notificar(
                inexistente, TipoNotificacao.SISTEMA, "Titulo", "Mensagem", null));
        verify(notificacaoRepository, never()).save(any(Notificacao.class));
    }

    @Test
    @DisplayName("notificarOrganizacao deve notificar dono e membros GERENCIA, sem duplicar o dono GERENCIA")
    void notificarOrganizacaoDeveAtingirDonoEGerencia() {
        UUID organizacaoId = UUID.randomUUID();
        UUID donoId = UUID.randomUUID();
        UUID gerenteId = UUID.randomUUID();
        UUID atendimentoId = UUID.randomUUID();

        Organizacao organizacao = Organizacao.builder()
                .id(organizacaoId).nome("Clinica").dono(usuario(donoId)).build();
        when(organizacaoRepository.findById(organizacaoId)).thenReturn(Optional.of(organizacao));
        when(membroRepository.findByOrganizacaoId(organizacaoId)).thenReturn(List.of(
                MembroOrganizacao.builder().organizacao(organizacao).usuario(usuario(donoId))
                        .papel(PapelOrganizacao.GERENCIA).build(),
                MembroOrganizacao.builder().organizacao(organizacao).usuario(usuario(gerenteId))
                        .papel(PapelOrganizacao.GERENCIA).build(),
                MembroOrganizacao.builder().organizacao(organizacao).usuario(usuario(atendimentoId))
                        .papel(PapelOrganizacao.ATENDENTE).build()));
        when(usuarioRepository.findById(any())).thenAnswer(inv ->
                Optional.of(usuario(inv.getArgument(0))));
        when(notificacaoRepository.save(any(Notificacao.class))).thenAnswer(inv -> inv.getArgument(0));

        notificacaoService.notificarOrganizacao(organizacaoId, TipoNotificacao.PUNICAO_ORGANIZACAO,
                "Punicao aplicada a organizacao Clinica", "Motivo", null);

        // dono (GERENCIA) + gerente; ATENDENTE fica de fora; dono nao duplica
        verify(notificacaoRepository, times(2)).save(any(Notificacao.class));
        ArgumentCaptor<Notificacao> captor = ArgumentCaptor.forClass(Notificacao.class);
        verify(notificacaoRepository, times(2)).save(captor.capture());
        List<UUID> destinatarios = captor.getAllValues().stream()
                .map(n -> n.getUsuario().getId()).toList();
        assertTrue(destinatarios.contains(donoId));
        assertTrue(destinatarios.contains(gerenteId));
        assertFalse(destinatarios.contains(atendimentoId));
    }

    @Test
    @DisplayName("listarMinhas deve devolver notificacoes mais recentes + contagem de nao lidas")
    void listarMinhasDeveRetornarListaEContagem() {
        UUID usuarioId = UUID.randomUUID();
        Notificacao lida = Notificacao.builder()
                .id(UUID.randomUUID()).usuario(usuario(usuarioId))
                .tipo(TipoNotificacao.SISTEMA).titulo("Antiga").mensagem("Ja lida")
                .lida(true).lidaEm(Instant.now()).criadoEm(Instant.now().minusSeconds(120)).build();
        Notificacao nova = Notificacao.builder()
                .id(UUID.randomUUID()).usuario(usuario(usuarioId))
                .tipo(TipoNotificacao.PUNICAO_BLOQUEIO).titulo("Bloqueio").mensagem("Motivo")
                .criadoEm(Instant.now()).build();

        when(notificacaoRepository.findByUsuarioIdOrderByCriadoEmDesc(usuarioId))
                .thenReturn(List.of(nova, lida));
        when(notificacaoRepository.countByUsuarioIdAndLidaFalse(usuarioId)).thenReturn(1L);

        MinhasNotificacoesResponse resposta = notificacaoService.listarMinhas(usuarioId);

        assertEquals(1L, resposta.naoLidas());
        assertEquals(2, resposta.notificacoes().size());
        assertEquals(nova.getId(), resposta.notificacoes().get(0).id());
        assertFalse(resposta.notificacoes().get(0).lida());
        assertTrue(resposta.notificacoes().get(1).lida());
    }

    @Test
    @DisplayName("marcarComoLida deve registrar lidaEm e salvar")
    void marcarComoLidaDeveRegistrarLeitura() {
        UUID usuarioId = UUID.randomUUID();
        Notificacao notificacao = Notificacao.builder()
                .id(UUID.randomUUID()).usuario(usuario(usuarioId))
                .tipo(TipoNotificacao.SISTEMA).titulo("Titulo").mensagem("Mensagem").build();
        when(notificacaoRepository.findByIdAndUsuarioId(notificacao.getId(), usuarioId))
                .thenReturn(Optional.of(notificacao));

        notificacaoService.marcarComoLida(usuarioId, notificacao.getId());

        assertTrue(notificacao.isLida());
        assertTrue(notificacao.getLidaEm() != null);
        verify(notificacaoRepository).save(notificacao);
    }

    @Test
    @DisplayName("marcarComoLida de notificacao de outro usuario deve resultar em 404 de dominio")
    void marcarComoLidaDeNaoPertencerDeveFalhar() {
        UUID usuarioId = UUID.randomUUID();
        when(notificacaoRepository.findByIdAndUsuarioId(any(), any())).thenReturn(Optional.empty());

        assertThrows(NotificacaoNaoEncontradaException.class,
                () -> notificacaoService.marcarComoLida(usuarioId, UUID.randomUUID()));
    }

    @Test
    @DisplayName("marcarTodasComoLidas deve marcar apenas as nao lidas do proprio usuario")
    void marcarTodasComoLidasDeveMarcarApenasNaoLidas() {
        UUID usuarioId = UUID.randomUUID();
        Notificacao naoLida1 = Notificacao.builder()
                .id(UUID.randomUUID()).usuario(usuario(usuarioId))
                .tipo(TipoNotificacao.SISTEMA).titulo("A").mensagem("M").build();
        Notificacao naoLida2 = Notificacao.builder()
                .id(UUID.randomUUID()).usuario(usuario(usuarioId))
                .tipo(TipoNotificacao.SISTEMA).titulo("B").mensagem("M").build();
        when(notificacaoRepository.findByUsuarioIdAndLidaFalseOrderByCriadoEmDesc(usuarioId))
                .thenReturn(List.of(naoLida1, naoLida2));

        notificacaoService.marcarTodasComoLidas(usuarioId);

        assertTrue(naoLida1.isLida());
        assertTrue(naoLida2.isLida());
        verify(notificacaoRepository).saveAll(List.of(naoLida1, naoLida2));
    }

    @Test
    @DisplayName("notificarTodosMembros notifica todos os membros, exceto quem praticou a acao")
    void notificarTodosMembrosDeveExcetoUsuario() {
        UUID organizacaoId = UUID.randomUUID();
        Usuario dono = usuario(UUID.randomUUID());
        Usuario secretaria = usuario(UUID.randomUUID());
        Usuario atendente = usuario(UUID.randomUUID());
        Organizacao organizacao = Organizacao.builder()
                .id(organizacaoId).nome("Clinica").dono(dono).build();

        when(membroRepository.findByOrganizacaoId(organizacaoId)).thenReturn(List.of(
                MembroOrganizacao.builder().organizacao(organizacao).usuario(dono)
                        .papel(PapelOrganizacao.GERENCIA).build(),
                MembroOrganizacao.builder().organizacao(organizacao).usuario(secretaria)
                        .papel(PapelOrganizacao.SECRETARIA).build(),
                MembroOrganizacao.builder().organizacao(organizacao).usuario(atendente)
                        .papel(PapelOrganizacao.ATENDENTE).build()));
        when(usuarioRepository.findById(any())).thenAnswer(inv ->
                Optional.of(usuario(inv.getArgument(0))));
        when(notificacaoRepository.save(any(Notificacao.class))).thenAnswer(inv -> inv.getArgument(0));

        notificacaoService.notificarTodosMembros(organizacaoId, TipoNotificacao.ORGANIZACAO_RENOMEADA,
                "Organização renomeada", "Mensagem", null, dono.getId());

        ArgumentCaptor<Notificacao> captor = ArgumentCaptor.forClass(Notificacao.class);
        verify(notificacaoRepository, times(2)).save(captor.capture());
        List<UUID> destinatarios = captor.getAllValues().stream()
                .map(n -> n.getUsuario().getId()).toList();
        assertFalse(destinatarios.contains(dono.getId()), "Ator da acao nao deve ser notificado");
        assertTrue(destinatarios.contains(secretaria.getId()));
        assertTrue(destinatarios.contains(atendente.getId()));
    }

    @Test
    @DisplayName("notificarTodosMembros sem exclusao notifica todos os membros, incluindo o dono")
    void notificarTodosMembrosSemExclusaoDeveIncluirDono() {
        UUID organizacaoId = UUID.randomUUID();
        Usuario dono = usuario(UUID.randomUUID());
        Organizacao organizacao = Organizacao.builder()
                .id(organizacaoId).nome("Clinica").dono(dono).build();

        when(membroRepository.findByOrganizacaoId(organizacaoId)).thenReturn(List.of(
                MembroOrganizacao.builder().organizacao(organizacao).usuario(dono)
                        .papel(PapelOrganizacao.GERENCIA).build()));
        when(usuarioRepository.findById(dono.getId())).thenReturn(Optional.of(dono));
        when(notificacaoRepository.save(any(Notificacao.class))).thenAnswer(inv -> inv.getArgument(0));

        notificacaoService.notificarTodosMembros(organizacaoId, TipoNotificacao.ORGANIZACAO_EXCLUIDA,
                "Organização excluída", "Mensagem", null, null);

        verify(notificacaoRepository).save(any(Notificacao.class));
    }
}