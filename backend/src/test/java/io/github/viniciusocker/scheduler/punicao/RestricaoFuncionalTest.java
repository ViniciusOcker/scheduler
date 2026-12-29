package io.github.viniciusocker.scheduler.punicao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RestricaoFuncionalTest {

    @Test
    @DisplayName("Deve retornar true para combinacoes validas de restricao e tipo de alvo")
    void deveValidarCombinacoesCorretas() {
        assertTrue(RestricaoFuncional.ehValidaPara(RestricaoFuncional.CRIAR_ORGANIZACAO, TipoAlvoPunicao.USUARIO));
        assertTrue(RestricaoFuncional.ehValidaPara(RestricaoFuncional.ACEITAR_CONVITES, TipoAlvoPunicao.USUARIO));
        assertTrue(RestricaoFuncional.ehValidaPara(RestricaoFuncional.ENVIAR_CONVITES, TipoAlvoPunicao.ORGANIZACAO));
        assertTrue(RestricaoFuncional.ehValidaPara(RestricaoFuncional.EDITAR_DADOS_ORGANIZACAO, TipoAlvoPunicao.ORGANIZACAO));
        assertTrue(RestricaoFuncional.ehValidaPara(RestricaoFuncional.CRIAR_NOVOS_AGENDAMENTOS, TipoAlvoPunicao.ORGANIZACAO));
    }

    @Test
    @DisplayName("Deve retornar false para combinacoes invalidas ou nulas")
    void deveRejeitarCombinacoesInvalidasOuNulas() {
        assertFalse(RestricaoFuncional.ehValidaPara(RestricaoFuncional.CRIAR_ORGANIZACAO, TipoAlvoPunicao.ORGANIZACAO));
        assertFalse(RestricaoFuncional.ehValidaPara(RestricaoFuncional.ENVIAR_CONVITES, TipoAlvoPunicao.USUARIO));
        assertFalse(RestricaoFuncional.ehValidaPara(null, TipoAlvoPunicao.USUARIO));
        assertFalse(RestricaoFuncional.ehValidaPara(RestricaoFuncional.CRIAR_ORGANIZACAO, null));
    }

    @Test
    @DisplayName("Deve listar corretamente as restricoes permitidas por tipo de alvo")
    void deveListarRestricoesPorAlvo() {
        List<RestricaoFuncional> doUsuario = RestricaoFuncional.listarPorAlvo(TipoAlvoPunicao.USUARIO);
        List<RestricaoFuncional> daOrganizacao = RestricaoFuncional.listarPorAlvo(TipoAlvoPunicao.ORGANIZACAO);

        assertEquals(List.of(
                RestricaoFuncional.CRIAR_ORGANIZACAO,
                RestricaoFuncional.ACEITAR_CONVITES
        ), doUsuario);

        assertEquals(List.of(
                RestricaoFuncional.ENVIAR_CONVITES,
                RestricaoFuncional.EDITAR_DADOS_ORGANIZACAO,
                RestricaoFuncional.CRIAR_NOVOS_AGENDAMENTOS
        ), daOrganizacao);
    }

    @Test
    @DisplayName("Deve retornar o conjunto de alvos permitidos por restricao")
    void deveRetornarAlvosPermitidos() {
        assertEquals(Set.of(TipoAlvoPunicao.USUARIO), RestricaoFuncional.CRIAR_ORGANIZACAO.getAlvosPermitidos());
        assertEquals(Set.of(TipoAlvoPunicao.ORGANIZACAO), RestricaoFuncional.ENVIAR_CONVITES.getAlvosPermitidos());
    }
}