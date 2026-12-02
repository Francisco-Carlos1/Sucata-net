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
    void entradaSomaAoEstoqueERegistraSaldoAnteriorEPosterior() {
        stubFluxoFeliz();

        MovimentacaoResponse resp = service.registrar(request(TipoMovimentacao.ENTRADA, "25.50"));

        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("125.50");
        assertThat(resp.getQuantidadeAnterior()).isEqualByComparingTo("100.00");
        assertThat(resp.getQuantidadePosterior()).isEqualByComparingTo("125.50");
        assertThat(resp.getUsuarioId()).isEqualTo(7L);
        verify(materialRepository).save(cobre);
    }

    @Test
    void ajustePositivoSomaAoEstoque() {
        stubFluxoFeliz();

        service.registrar(request(TipoMovimentacao.AJUSTE_POSITIVO, "10"));

        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("110");
    }

    @Test
    void saidaSubtraiDoEstoque() {
        stubFluxoFeliz();

        service.registrar(request(TipoMovimentacao.SAIDA, "40"));

        ArgumentCaptor<MovimentacaoEstoque> captor = ArgumentCaptor.forClass(MovimentacaoEstoque.class);
        verify(movimentacaoRepository).save(captor.capture());
        assertThat(captor.getValue().getQuantidadePosterior()).isEqualByComparingTo("60");
        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("60");
    }

    @Test
    void saidaDeTodoOEstoqueZeraOSaldo() {
        stubFluxoFeliz();

        service.registrar(request(TipoMovimentacao.AJUSTE_NEGATIVO, "100"));

        assertThat(cobre.getQuantidadeAtual()).isEqualByComparingTo("0");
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

    // ─── Preço de compra e custo médio ─────────────────────────────

    @Test
    void compraComPrecoNegociadoRecalculaCustoMedioPonderado() {
        // 100 kg em estoque a R$ 10,00 + compra de 50 kg a R$ 13,00 = R$ 11,00/kg
        cobre.setCustoMedio(new BigDecimal("10.00"));
        cobre.setPreco(new BigDecimal("10.00"));
        stubFluxoFeliz();

        MovimentacaoRequest r = request(TipoMovimentacao.ENTRADA, "50");
        r.setPrecoUnitario(new BigDecimal("13.00"));
        MovimentacaoResponse resp = service.registrar(r);

        assertThat(cobre.getCustoMedio()).isEqualByComparingTo("11.00");
        assertThat(resp.getPrecoUnitario()).isEqualByComparingTo("13.00");
        assertThat(resp.getValorTotal()).isEqualByComparingTo("650.00");
    }

    @Test
    void compraSemPrecoUsaOPrecoDeReferenciaDoMaterial() {
        cobre.setCustoMedio(new BigDecimal("10.00"));
        cobre.setPreco(new BigDecimal("16.00"));
        stubFluxoFeliz();

        MovimentacaoResponse resp = service.registrar(request(TipoMovimentacao.ENTRADA, "100"));

        assertThat(resp.getPrecoUnitario()).isEqualByComparingTo("16.00");
        assertThat(cobre.getCustoMedio()).isEqualByComparingTo("13.00");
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
    void ajustePositivoNaoAlteraOCustoMedio() {
        cobre.setCustoMedio(new BigDecimal("11.50"));
        stubFluxoFeliz();

        service.registrar(request(TipoMovimentacao.AJUSTE_POSITIVO, "30"));

        assertThat(cobre.getCustoMedio()).isEqualByComparingTo("11.50");
    }

    @Test
    void precoInformadoEmSaidaEhRecusado() {
        when(authService.getAuthenticatedUsuario()).thenReturn(operador);
        when(materialRepository.findByIdComLock(1L)).thenReturn(Optional.of(cobre));

        MovimentacaoRequest r = request(TipoMovimentacao.SAIDA, "10");
        r.setPrecoUnitario(new BigDecimal("5"));

        assertThatThrownBy(() -> service.registrar(r)).isInstanceOf(BusinessException.class);
        verify(movimentacaoRepository, never()).save(any());
    }

    @Test
    void compraComEstoqueZeradoAdotaOPrecoDaCompra() {
        cobre.setQuantidadeAtual(BigDecimal.ZERO);
        cobre.setCustoMedio(new BigDecimal("10.00"));
        stubFluxoFeliz();

        MovimentacaoRequest r = request(TipoMovimentacao.ENTRADA, "20");
        r.setPrecoUnitario(new BigDecimal("14.00"));
        service.registrar(r);

        assertThat(cobre.getCustoMedio()).isEqualByComparingTo("14.00");
    }

    @Test
    void materialInexistenteLancaNotFound() {
        when(authService.getAuthenticatedUsuario()).thenReturn(operador);
        when(materialRepository.findByIdComLock(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.registrar(request(TipoMovimentacao.ENTRADA, "1")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void materialDesativadoNaoAceitaMovimentacao() {
        cobre.setAtivo(false);
        when(authService.getAuthenticatedUsuario()).thenReturn(operador);
        when(materialRepository.findByIdComLock(1L)).thenReturn(Optional.of(cobre));

        assertThatThrownBy(() -> service.registrar(request(TipoMovimentacao.ENTRADA, "1")))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(movimentacaoRepository, never()).save(any());
    }
}
