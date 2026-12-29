package io.github.viniciusocker.scheduler.usuario;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UsuarioTest {

    @Test
    @DisplayName("Deve criar usuario com status ATIVO, papel USUARIO por padrao e datas de controle nulas")
    void deveCriarUsuarioComValoresPadrao() {
        Usuario usuario = Usuario.builder()
                .nome("Vinicius")
                .sobrenome("Ocker")
                .email("vinicius@exemplo.com")
                .senhaHash("hash_seguro")
                .build();

        assertEquals(StatusUsuario.ATIVO, usuario.getStatus());
        assertTrue(usuario.estaAtivo());
        assertFalse(usuario.estaExcluido());
        assertFalse(usuario.isSysAdmin());
        assertTrue(usuario.possuiPapel(PapelGlobal.USUARIO));
        assertNull(usuario.getUltimoLoginEm());
        assertNull(usuario.getUltimaAtividadeEm());
        assertNull(usuario.getExcluidoEm());
        assertNull(usuario.getExclusaoFisicaPrevistaPara());
    }

    @Test
    @DisplayName("Deve registrar login atualizando ultimoLoginEm, ultimaAtividadeEm e reativando conta INATIVA")
    void deveRegistrarLoginEReativarContaInativa() {
        Usuario usuario = Usuario.builder()
                .nome("Vinicius")
                .sobrenome("Fagundes")
                .email("Vinicius@exemplo.com")
                .senhaHash("hash_seguro")
                .status(StatusUsuario.INATIVO)
                .build();

        usuario.registrarLogin();

        assertEquals(StatusUsuario.ATIVO, usuario.getStatus());
        assertTrue(usuario.estaAtivo());
        assertNotNull(usuario.getUltimoLoginEm());
        assertNotNull(usuario.getUltimaAtividadeEm());
    }

    @Test
    @DisplayName("Deve marcar usuario ATIVO como INATIVO sem alterar usuario EXCLUIDO")
    void deveMarcarComoInativoApenasQuandoAtivo() {
        Usuario ativo = Usuario.builder()
                .nome("Vinicius")
                .sobrenome("Fagundes")
                .email("Vinicius@exemplo.com")
                .senhaHash("hash_seguro")
                .status(StatusUsuario.ATIVO)
                .build();

        ativo.marcarComoInativo();
        assertEquals(StatusUsuario.INATIVO, ativo.getStatus());
        assertFalse(ativo.estaAtivo());

        Usuario excluido = Usuario.builder()
                .nome("Excluido")
                .sobrenome("Teste")
                .email("excluido@exemplo.com")
                .senhaHash("hash_seguro")
                .status(StatusUsuario.EXCLUIDO)
                .build();

        excluido.marcarComoInativo();
        assertEquals(StatusUsuario.EXCLUIDO, excluido.getStatus());
    }

    @Test
    @DisplayName("Deve excluir logicamente definindo janela de 30 dias para purga fisica e impedir dupla exclusao")
    void deveExcluirLogicamenteComJanelaDe30Dias() {
        Usuario usuario = Usuario.builder()
                .nome("Vinicius")
                .sobrenome("Fagundes")
                .email("Vinicius@exemplo.com")
                .senhaHash("hash_seguro")
                .build();

        Instant referencia = Instant.parse("2026-12-22T10:00:00Z");
        usuario.excluirLogicamente(referencia);

        assertEquals(StatusUsuario.EXCLUIDO, usuario.getStatus());
        assertTrue(usuario.estaExcluido());
        assertFalse(usuario.estaAtivo());
        assertEquals(referencia, usuario.getExcluidoEm());
        assertEquals(referencia.plus(30, ChronoUnit.DAYS), usuario.getExclusaoFisicaPrevistaPara());

        assertThrows(IllegalStateException.class, () -> usuario.excluirLogicamente(Instant.now()));
    }

    @Test
    @DisplayName("Deve restaurar usuario EXCLUIDO limpando datas de exclusao e impedindo restauracao de ATIVO")
    void deveRestaurarUsuarioExcluido() {
        Usuario usuario = Usuario.builder()
                .nome("Vinicius")
                .sobrenome("Fagundes")
                .email("Vinicius@exemplo.com")
                .senhaHash("hash_seguro")
                .build();

        assertThrows(IllegalStateException.class, usuario::restaurar);

        usuario.excluirLogicamente(Instant.now());
        usuario.restaurar();

        assertEquals(StatusUsuario.ATIVO, usuario.getStatus());
        assertTrue(usuario.estaAtivo());
        assertFalse(usuario.estaExcluido());
        assertNull(usuario.getExcluidoEm());
        assertNull(usuario.getExclusaoFisicaPrevistaPara());
        assertNotNull(usuario.getUltimaAtividadeEm());
    }

    @Test
    @DisplayName("Deve considerar dois usuarios iguais apenas quando possuem o mesmo ID")
    void deveCompararUsuariosPorId() {
        UUID idComum = UUID.randomUUID();

        Usuario u1 = Usuario.builder().id(idComum).nome("A").sobrenome("B").email("a@b.com").senhaHash("1").build();
        Usuario u2 = Usuario.builder().id(idComum).nome("C").sobrenome("D").email("c@d.com").senhaHash("2").build();
        Usuario u3 = Usuario.builder().id(UUID.randomUUID()).nome("A").sobrenome("B").email("a@b.com").senhaHash("1").build();

        assertEquals(u1, u2);
        assertEquals(u1.hashCode(), u2.hashCode());
        assertNotEquals(u1, u3);
    }

    @Test
    @DisplayName("Deve aplicar valores padrao no aoCriar quando status ou papeisGlobais estiverem nulos ou vazios")
    void deveAplicarValoresPadraoNoAoCriar() {
        Usuario comNulos = Usuario.builder()
                .nome("Teste")
                .sobrenome("Nulo")
                .email("nulo@exemplo.com")
                .senhaHash("hash")
                .status(null)
                .papeisGlobais(null)
                .build();

        comNulos.aoCriar();

        assertEquals(StatusUsuario.ATIVO, comNulos.getStatus());
        assertTrue(comNulos.possuiPapel(PapelGlobal.USUARIO));
        assertNotNull(comNulos.getCriadoEm());
        assertNotNull(comNulos.getAlteradoEm());
        assertNotNull(comNulos.getUltimaAtividadeEm());

        Usuario comConjuntoVazio = Usuario.builder()
                .nome("Teste")
                .sobrenome("Vazio")
                .email("vazio@exemplo.com")
                .senhaHash("hash")
                .papeisGlobais(new java.util.HashSet<>())
                .build();

        comConjuntoVazio.aoCriar();
        assertTrue(comConjuntoVazio.possuiPapel(PapelGlobal.USUARIO));
    }

    @Test
    @DisplayName("Deve atualizar ultimaAtividadeEm ao registrar atividade")
    void deveRegistrarAtividade() {
        Usuario usuario = Usuario.builder()
                .nome("Vinicius")
                .sobrenome("Ocker")
                .email("vinicius@exemplo.com")
                .senhaHash("hash")
                .build();

        assertNull(usuario.getUltimaAtividadeEm());
        usuario.registrarAtividade();
        assertNotNull(usuario.getUltimaAtividadeEm());
    }

    @Test
    @DisplayName("Deve retornar false em possuiPapel quando papeisGlobais for nulo")
    void deveRetornarFalseEmPossuiPapelQuandoNulo() {
        Usuario usuario = Usuario.builder()
                .nome("Teste")
                .sobrenome("SemPapel")
                .email("sempapel@exemplo.com")
                .senhaHash("hash")
                .papeisGlobais(null)
                .build();

        assertFalse(usuario.possuiPapel(PapelGlobal.USUARIO));
        assertFalse(usuario.isSysAdmin());
        assertFalse(usuario.isOperadorOuSuperior());
        assertFalse(usuario.podeAuditarGlobalmente());
    }

    @Test
    @DisplayName("Deve validar todos os niveis em podeAuditarGlobalmente e isOperadorOuSuperior")
    void deveValidarHierarquiaDeAuditoriaEOperacao() {
        Usuario comum = Usuario.builder().papeisGlobais(new java.util.HashSet<>(java.util.Set.of(PapelGlobal.USUARIO))).build();
        Usuario auditor = Usuario.builder().papeisGlobais(new java.util.HashSet<>(java.util.Set.of(PapelGlobal.AUDITOR))).build();
        Usuario operador = Usuario.builder().papeisGlobais(new java.util.HashSet<>(java.util.Set.of(PapelGlobal.OPERADOR))).build();
        Usuario sysadmin = Usuario.builder().papeisGlobais(new java.util.HashSet<>(java.util.Set.of(PapelGlobal.SYSADMIN))).build();

        assertFalse(comum.podeAuditarGlobalmente());
        assertFalse(comum.isOperadorOuSuperior());

        assertTrue(auditor.podeAuditarGlobalmente());
        assertFalse(auditor.isOperadorOuSuperior());

        assertTrue(operador.podeAuditarGlobalmente());
        assertTrue(operador.isOperadorOuSuperior());

        assertTrue(sysadmin.podeAuditarGlobalmente());
        assertTrue(sysadmin.isOperadorOuSuperior());
    }

    @Test
    @DisplayName("Deve adicionar e remover papeis globais, inclusive inicializando quando nulo e bloqueando remocao de USUARIO")
    void deveAdicionarERemoverPapeisGlobais() {
        Usuario usuario = Usuario.builder()
                .nome("Teste")
                .sobrenome("Papeis")
                .email("papeis@exemplo.com")
                .senhaHash("hash")
                .papeisGlobais(null)
                .build();

        // Remover quando papeisGlobais ainda e nulo nao deve falhar
        assertDoesNotThrow(() -> usuario.removerPapelGlobal(PapelGlobal.OPERADOR));

        // Adicionar inicializa o Set e adiciona o papel
        usuario.adicionarPapelGlobal(PapelGlobal.OPERADOR);
        assertTrue(usuario.possuiPapel(PapelGlobal.OPERADOR));

        // Adicionar novo papel quando Set ja existe
        usuario.adicionarPapelGlobal(PapelGlobal.AUDITOR);
        assertTrue(usuario.possuiPapel(PapelGlobal.AUDITOR));

        // Remover papel secundario funciona
        usuario.removerPapelGlobal(PapelGlobal.OPERADOR);
        assertFalse(usuario.possuiPapel(PapelGlobal.OPERADOR));

        // Tentar remover papel base USUARIO deve lancar excecao
        assertThrows(IllegalArgumentException.class, () -> usuario.removerPapelGlobal(PapelGlobal.USUARIO));
    }

    @Test
    @DisplayName("atualizarDadosBasicos deve alterar nome e sobrenome preservando demais campos")
    void atualizarDadosBasicosDeveAlterarNomeESobrenome() {
        Usuario usuario = Usuario.builder()
                .nome("Antigo").sobrenome("Nome")
                .email("antigo@exemplo.com").senhaHash("hash")
                .build();

        usuario.atualizarDadosBasicos("Novo", "Sobrenome");

        assertEquals("Novo", usuario.getNome());
        assertEquals("Sobrenome", usuario.getSobrenome());
        assertEquals("antigo@exemplo.com", usuario.getEmail());
        assertEquals("hash", usuario.getSenhaHash());
    }

    @Test
    @DisplayName("substituirPapeisGlobais deve trocar papeis administrativos e manter o papel base USUARIO")
    void substituirPapeisGlobaisDeveManterUsuarioBase() {
        Usuario usuario = Usuario.builder()
                .papeisGlobais(new java.util.HashSet<>(java.util.Set.of(
                        PapelGlobal.USUARIO, PapelGlobal.OPERADOR, PapelGlobal.SYSADMIN)))
                .build();

        usuario.substituirPapeisGlobais(java.util.Set.of(PapelGlobal.AUDITOR));

        assertEquals(java.util.Set.of(PapelGlobal.USUARIO, PapelGlobal.AUDITOR), usuario.getPapeisGlobais());
        assertFalse(usuario.possuiPapel(PapelGlobal.OPERADOR));
        assertFalse(usuario.possuiPapel(PapelGlobal.SYSADMIN));
    }

    @Test
    @DisplayName("substituirPapeisGlobais deve reconhecer USUARIO mesmo quando ausente do conjunto informado")
    void substituirPapeisGlobaisDeveIncluirUsuarioBaseAusente() {
        Usuario usuario = Usuario.builder()
                .papeisGlobais(new java.util.HashSet<>(java.util.Set.of(PapelGlobal.USUARIO)))
                .build();

        usuario.substituirPapeisGlobais(java.util.Set.of(PapelGlobal.OPERADOR));

        assertTrue(usuario.possuiPapel(PapelGlobal.USUARIO));
        assertTrue(usuario.possuiPapel(PapelGlobal.OPERADOR));
    }

    @Test
    @DisplayName("substituirPapeisGlobais deve rejeitar conjunto vazio ou nulo")
    void substituirPapeisGlobaisDeveRejeitarConjuntoVazio() {
        Usuario usuario = Usuario.builder()
                .papeisGlobais(new java.util.HashSet<>(java.util.Set.of(PapelGlobal.USUARIO)))
                .build();

        assertThrows(IllegalStateException.class, () -> usuario.substituirPapeisGlobais(java.util.Set.of()));
        assertThrows(IllegalStateException.class, () -> usuario.substituirPapeisGlobais(null));
        assertTrue(usuario.possuiPapel(PapelGlobal.USUARIO));
    }
}