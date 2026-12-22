package io.github.viniciusocker.scheduler.usuario;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PapelGlobalTest {

    @Test
    @DisplayName("Deve prefixar ROLE_ corretamente em todos os papeis globais")
    void deveRetornarAuthorityComPrefixoRole() {
        assertEquals("ROLE_USUARIO", PapelGlobal.USUARIO.getAuthority());
        assertEquals("ROLE_OPERADOR", PapelGlobal.OPERADOR.getAuthority());
        assertEquals("ROLE_AUDITOR", PapelGlobal.AUDITOR.getAuthority());
        assertEquals("ROLE_SYSADMIN", PapelGlobal.SYSADMIN.getAuthority());
    }
}