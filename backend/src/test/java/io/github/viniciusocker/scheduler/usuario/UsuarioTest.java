package io.github.viniciusocker.scheduler.usuario;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UsuarioTest {

    @Test
    @DisplayName("Deve criar usuario com status ATIVO, admin falso e datas de controle nulas por padrao")
    void deveCriarUsuarioComValoresPadrao() {
        Usuario usuario = Usuario.builder()
                .nome("Vinicius")
                .sobrenome("Ocker")
                .email("vinicius@exemplo.com")
                .senhaHash("hash_seguro")
                .build();

        assertEquals(StatusUsuario.ATIVO, usuario.getStatus());
        assertTrue(usuario.estaAtivo());
        assertFalse(usuario.isAdmin());
        assertNull(usuario.getDesativadoEm());
        assertNull(usuario.getBloqueadoEm());
    }

    @Test
    @DisplayName("Deve desativar usuario alterando status para INATIVO e preenchendo desativadoEm")
    void deveDesativarUsuario() {
        Usuario usuario = Usuario.builder()
                .nome("Sofia")
                .sobrenome("Fagundes")
                .email("sofia@exemplo.com")
                .senhaHash("hash_seguro")
                .build();

        usuario.desativar();

        assertEquals(StatusUsuario.INATIVO, usuario.getStatus());
        assertFalse(usuario.estaAtivo());
        assertNotNull(usuario.getDesativadoEm());
        assertNull(usuario.getBloqueadoEm());
    }

    @Test
    @DisplayName("Deve bloquear usuario alterando status para BLOQUEADO e preenchendo bloqueadoEm")
    void deveBloquearUsuario() {
        Usuario usuario = Usuario.builder()
                .nome("Sofia")
                .sobrenome("Fagundes")
                .email("sofia@exemplo.com")
                .senhaHash("hash_seguro")
                .build();

        usuario.bloquear();

        assertEquals(StatusUsuario.BLOQUEADO, usuario.getStatus());
        assertFalse(usuario.estaAtivo());
        assertNotNull(usuario.getBloqueadoEm());
    }

    @Test
    @DisplayName("Deve reativar usuario limpando datas de desativacao e bloqueio")
    void deveReativarUsuario() {
        Usuario usuario = Usuario.builder()
                .nome("Sofia")
                .sobrenome("Fagundes")
                .email("sofia@exemplo.com")
                .senhaHash("hash_seguro")
                .build();

        usuario.desativar();
        usuario.bloquear();
        usuario.ativar();

        assertEquals(StatusUsuario.ATIVO, usuario.getStatus());
        assertTrue(usuario.estaAtivo());
        assertNull(usuario.getDesativadoEm());
        assertNull(usuario.getBloqueadoEm());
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
}