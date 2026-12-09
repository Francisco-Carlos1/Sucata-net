package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.MovimentacaoRequest;
import com.sucatanet.api.application.dto.MovimentacaoResponse;
import com.sucatanet.api.domain.exception.BusinessException;
import com.sucatanet.api.domain.exception.EstoqueInsuficienteException;
import com.sucatanet.api.domain.exception.ResourceNotFoundException;
import com.sucatanet.api.domain.model.Material;
import com.sucatanet.api.domain.model.MovimentacaoEstoque;
import com.sucatanet.api.domain.model.Role;
import com.sucatanet.api.domain.model.TipoMovimentacao;
import com.sucatanet.api.domain.model.UnidadeMedida;
import com.sucatanet.api.domain.model.Usuario;
import com.sucatanet.api.domain.repository.MaterialRepository;
import com.sucatanet.api.domain.repository.MovimentacaoEstoqueRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Saídas e ajustes avulsos. Entradas (compras) são testadas em {@link CompraServiceTest}. */
@ExtendWith(MockitoExtension.class)
class MovimentacaoServiceTest {

    @Mock
    private MovimentacaoEstoqueRepository movimentacaoRepository;
    @Mock
    private MaterialRepository materialRepository;
    @Mock
    private AuthService authService;

    @InjectMocks
    private MovimentacaoService service;

    private Usuario operador;
    private Material cobre;

    @BeforeEach
    void setUp() {
        operador = Usuario.builder().id(7L).nome("Operador").login("operador").role(Role.OPERADOR).build();
        cobre = Material.builder()
                .id(1L)
                .nome("Cobre")
                .unidadeMedida(UnidadeMedida.KG)
                .quantidadeAtual(new BigDecimal("100.00"))
                .build();
    }

    private MovimentacaoRequest request(TipoMovimentacao tipo, String quantidade) {
        MovimentacaoRequest r = new MovimentacaoRequest();
        r.setMaterialId(1L);
        r.setTipo(tipo);
        r.setQuantidade(new BigDecimal(quantidade));
        r.setObservacao("teste");
        return r;
    }

    private void stubFluxoFeliz() {
        when(authService.getAuthenticatedUsuario()).thenReturn(operador);
        when(materialRepository.findByIdComLock(1L)).thenReturn(Optional.of(cobre));
        when(movimentacaoRepository.save(any(MovimentacaoEstoque.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void entradaAvulsaEhRecusadaPoisTodaEntradaEhUmaCompra() {
        assertThatThrownBy(() -> service.registrar(request(TipoMovimentacao.ENTRADA, "10")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Compras");

        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("100.00");
        verify(movimentacaoRepository, never()).save(any());
    }

    @Test
    void saidaSubtraiDoEstoqueERegistraSaldoAnteriorEPosterior() {
        stubFluxoFeliz();

        MovimentacaoResponse resp = service.registrar(request(TipoMovimentacao.SAIDA, "40"));

        ArgumentCaptor<MovimentacaoEstoque> captor = ArgumentCaptor.forClass(MovimentacaoEstoque.class);
        verify(movimentacaoRepository).save(captor.capture());
        assertThat(captor.getValue().getQuantidadePosterior()).isEqualByComparingTo("60");
        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("60");
        assertThat(resp.getQuantidadeAnterior()).isEqualByComparingTo("100.00");
        assertThat(resp.getUsuarioId()).isEqualTo(7L);
        assertThat(resp.getCompraId()).isNull();
        verify(materialRepository).save(cobre);
    }

    private void comoAdministrador() {
        when(authService.getAuthenticatedUsuario())
                .thenReturn(Usuario.builder().id(1L).nome("Admin").login("admin").role(Role.ADMIN).build());
    }

    @Test
    void ajustePositivoSomaAoEstoqueSemAlterarOCustoMedio() {
        cobre.setCustoMedio(new BigDecimal("11.50"));
        stubFluxoFeliz();
        comoAdministrador();

        service.registrar(request(TipoMovimentacao.AJUSTE_POSITIVO, "10"));

        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("110");
        assertThat(cobre.getCustoMedio()).isEqualByComparingTo("11.50");
    }

    @Test
    void saidaDeTodoOEstoqueZeraOSaldo() {
        stubFluxoFeliz();

        service.registrar(request(TipoMovimentacao.SAIDA, "100"));

        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("0");
    }

    @Test
    void operadorNaoAcertaOEstoque() {
        when(authService.getAuthenticatedUsuario()).thenReturn(operador);

        assertThatThrownBy(() -> service.registrar(request(TipoMovimentacao.AJUSTE_NEGATIVO, "10")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("administrador");
        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("100");
    }

    @Test
    void acertoDeEstoqueSemMotivoEhRecusado() {
        comoAdministrador();
        MovimentacaoRequest r = request(TipoMovimentacao.AJUSTE_NEGATIVO, "10");
        r.setObservacao("  ");

        assertThatThrownBy(() -> service.registrar(r))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("motivo");
    }

    @Test
    void saidaMaiorQueOEstoqueEhRecusadaSemGravarNada() {
        when(authService.getAuthenticatedUsuario()).thenReturn(operador);
        when(materialRepository.findByIdComLock(1L)).thenReturn(Optional.of(cobre));

        assertThatThrownBy(() -> service.registrar(request(TipoMovimentacao.SAIDA, "100.01")))
                .isInstanceOf(EstoqueInsuficienteException.class)
                .hasMessageContaining("Cobre");

        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("100.00");
        verify(movimentacaoRepository, never()).save(any());
        verify(materialRepository, never()).save(any());
    }

    @Test
    void saidaNaoAlteraOCustoMedioNemGravaPreco() {
        cobre.setCustoMedio(new BigDecimal("11.50"));
        stubFluxoFeliz();

        MovimentacaoResponse resp = service.registrar(request(TipoMovimentacao.SAIDA, "30"));

        assertThat(cobre.getCustoMedio()).isEqualByComparingTo("11.50");
        assertThat(resp.getPrecoUnitario()).isNull();
        assertThat(resp.getValorTotal()).isNull();
    }

    @Test
    void precoInformadoEmSaidaEhRecusado() {
        MovimentacaoRequest r = request(TipoMovimentacao.SAIDA, "10");
        r.setPrecoUnitario(new BigDecimal("5"));

        assertThatThrownBy(() -> service.registrar(r)).isInstanceOf(BusinessException.class);
        verify(movimentacaoRepository, never()).save(any());
    }

    @Test
    void materialInexistenteLancaNotFound() {
        when(authService.getAuthenticatedUsuario()).thenReturn(operador);
        when(materialRepository.findByIdComLock(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.registrar(request(TipoMovimentacao.SAIDA, "1")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void materialDesativadoNaoAceitaMovimentacao() {
        cobre.setAtivo(false);
        when(authService.getAuthenticatedUsuario()).thenReturn(operador);
        when(materialRepository.findByIdComLock(1L)).thenReturn(Optional.of(cobre));

        assertThatThrownBy(() -> service.registrar(request(TipoMovimentacao.SAIDA, "1")))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(movimentacaoRepository, never()).save(any());
    }
}
