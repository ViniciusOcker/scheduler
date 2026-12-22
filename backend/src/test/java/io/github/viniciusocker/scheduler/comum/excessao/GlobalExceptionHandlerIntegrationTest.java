package io.github.viniciusocker.scheduler.comum.excessao;

import io.github.viniciusocker.scheduler.comum.excecao.NegocioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(GlobalExceptionHandlerIntegrationTest.RotaErroTestConfig.class)
class GlobalExceptionHandlerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @TestConfiguration
    static class RotaErroTestConfig {

        @Bean
        RotaErroController rotaErroController() {
            return new RotaErroController();
        }
    }

    @RestController
    static class RotaErroController {

        @GetMapping("/teste-erro/negocio")
        public void dispararNegocio() {
            throw new NegocioException("Regra generica violada") {};
        }

        @GetMapping("/teste-erro/inesperado")
        public void dispararInesperado() {
            throw new IllegalStateException("Falha interna simulada");
        }
    }

    @Test
    @WithMockUser
    @DisplayName("Deve mapear NegocioException generica para ProblemDetail 422 Unprocessable Entity")
    void deveRetornar422ParaNegocioExceptionGenerica() throws Exception {
        mockMvc.perform(get("/teste-erro/negocio"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:regra-negocio"))
                .andExpect(jsonPath("$.title").value("Violacao de regra de negocio"))
                .andExpect(jsonPath("$.detail").value("Regra generica violada"));
    }

    @Test
    @WithMockUser
    @DisplayName("Deve mapear Exception nao tratada para ProblemDetail 500 sem expor mensagem interna")
    void deveRetornar500ParaErroInesperado() throws Exception {
        mockMvc.perform(get("/teste-erro/inesperado"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:scheduler:erro:interno"))
                .andExpect(jsonPath("$.detail").value("Ocorreu um erro inesperado. Tente novamente mais tarde."));
    }
}