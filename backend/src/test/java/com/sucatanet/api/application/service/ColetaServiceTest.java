package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.ColetaRequest;
import com.sucatanet.api.application.dto.ColetaResponse;
import com.sucatanet.api.domain.exception.ResourceNotFoundException;
import com.sucatanet.api.domain.model.Coleta;
import com.sucatanet.api.domain.model.Role;
import com.sucatanet.api.domain.model.StatusColeta;
import com.sucatanet.api.domain.model.Usuario;
import com.sucatanet.api.domain.repository.ColetaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ColetaServiceTest {

    @Mock private ColetaRepository coletaRepository;
    @Mock private AuthService authService;

    private ColetaService service;
    private Usuario operador;

    @BeforeEach
    void setUp() {
        service = new ColetaService(coletaRepository, authService);
        operador = Usuario.builder().id(7L).nome("Operador").login("operador").role(Role.OPERADOR).build();
        when(authService.getAuthenticatedUsuario()).thenReturn(operador);
        when(coletaRepository.save(any(Coleta.class))).thenAnswer(inv -> {
            Coleta c = inv.getArgument(0);
            if (c.getId() == null) c.setId(1L);
            return c;
        });
    }

    private static ColetaRequest request() {
        ColetaRequest r = new ColetaRequest();
        r.setNome("  João da Silva ");
        r.setRua(" Rua das Flores ");
        r.setNumero(" 123 ");
        r.setBairro(" Centro ");
        r.setTelefone(" (11) 98888-7777 ");
        r.setObservacao("   ");
        return r;
    }

    private Coleta existente(StatusColeta status) {
        Coleta c = Coleta.builder().id(5L).nome("Ana").rua("Rua A").numero("1").bairro("Centro")
                .telefone("11999990000").status(status).usuario(operador).build();
        when(coletaRepository.findDetalhe(5L)).thenReturn(Optional.of(c));
        return c;
    }

    @Test
    void cadastraComoAFazerTirandoEspacos() {
        ColetaResponse r = service.cadastrar(request());

        ArgumentCaptor<Coleta> captor = ArgumentCaptor.forClass(Coleta.class);
        verify(coletaRepository).save(captor.capture());
        Coleta salva = captor.getValue();
        assertThat(salva.getNome()).isEqualTo("João da Silva");
        assertThat(salva.getRua()).isEqualTo("Rua das Flores");
        assertThat(salva.getNumero()).isEqualTo("123");
        assertThat(salva.getBairro()).isEqualTo("Centro");
        assertThat(salva.getTelefone()).isEqualTo("(11) 98888-7777");
        assertThat(salva.getObservacao()).isNull();
        assertThat(salva.getStatus()).isEqualTo(StatusColeta.PENDENTE);
        assertThat(salva.getUsuario()).isSameAs(operador);
        assertThat(r.getId()).isEqualTo(1L);
        assertThat(r.getUsuarioNome()).isEqualTo("Operador");
    }

    @Test
    void atualizaOsDados() {
        Coleta c = existente(StatusColeta.PENDENTE);
        ColetaRequest req = request();
        req.setObservacao(" Portão azul ");

        service.atualizar(5L, req);

        assertThat(c.getNome()).isEqualTo("João da Silva");
        assertThat(c.getObservacao()).isEqualTo("Portão azul");
    }

    @Test
    void marcaComoFeitaEVoltaParaAFazer() {
        Coleta c = existente(StatusColeta.PENDENTE);

        service.alterarStatus(5L, StatusColeta.REALIZADA);
        assertThat(c.getStatus()).isEqualTo(StatusColeta.REALIZADA);
        assertThat(c.getRealizadaEm()).isNotNull();

        service.alterarStatus(5L, StatusColeta.PENDENTE);
        assertThat(c.getStatus()).isEqualTo(StatusColeta.PENDENTE);
        assertThat(c.getRealizadaEm()).isNull();
    }

    @Test
    void listaComBuscaEmMinusculasEFiltroDeStatus() {
        Coleta c = existente(StatusColeta.PENDENTE);
        when(coletaRepository.buscar(eq(StatusColeta.PENDENTE), eq("%flores%"), any()))
                .thenReturn(List.of(c));

        assertThat(service.listar("  FLORES ", StatusColeta.PENDENTE)).hasSize(1);
        service.listar("  ", null);
        verify(coletaRepository).buscar(isNull(), isNull(), any());
    }

    @Test
    void excluiENaoEncontraInexistente() {
        Coleta c = existente(StatusColeta.PENDENTE);
        service.excluir(5L);
        verify(coletaRepository).delete(c);

        when(coletaRepository.findDetalhe(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.excluir(99L)).isInstanceOf(ResourceNotFoundException.class);
        verify(coletaRepository, never()).delete(eq(Coleta.builder().id(99L).build()));
    }
}
