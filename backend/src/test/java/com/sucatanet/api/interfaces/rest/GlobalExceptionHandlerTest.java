package com.sucatanet.api.interfaces.rest;

import com.sucatanet.api.application.service.MovimentacaoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Entradas malformadas devem responder 400 com mensagem clara, nunca 500. */
class GlobalExceptionHandlerTest {

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders
                .standaloneSetup(new MovimentacaoController(mock(MovimentacaoService.class)))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void jsonMalformadoRetorna400() throws Exception {
        mvc.perform(post("/api/movimentacoes").contentType(MediaType.APPLICATION_JSON).content("{ isto não é json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value("Dados inválidos"));
    }

    @Test
    void enumInvalidoNoCorpoRetorna400() throws Exception {
        mvc.perform(post("/api/movimentacoes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"materialId\":1,\"tipo\":\"ROUBO\",\"quantidade\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void parametroDeFiltroInvalidoRetorna400ComNomeDoCampo() throws Exception {
        mvc.perform(get("/api/movimentacoes").param("tipo", "ROUBO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Valor inválido para o parâmetro 'tipo'."));
    }

    @Test
    void validacaoDeCamposContinuaListandoOsErros() throws Exception {
        mvc.perform(post("/api/movimentacoes").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos").isArray());
    }
}
