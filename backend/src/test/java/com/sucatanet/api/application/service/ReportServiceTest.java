package com.sucatanet.api.application.service;

import com.sucatanet.api.application.dto.MaterialReportItem;
import com.sucatanet.api.application.dto.ReportResponse;
import com.sucatanet.api.domain.model.UnidadeMedida;
import com.sucatanet.api.domain.repository.MovimentacaoEstoqueRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private MovimentacaoEstoqueRepository repository;

    @InjectMocks
    private ReportService service;

    @Test
    void relatorioUsaOValorRealmentePagoEmCadaCompra() {
        // Cobre: 150 kg em 2 compras, pagou R$ 1.650,00 no total (ex.: 100×10 + 50×13)
        Object[] cobre = {1L, "Cobre", UnidadeMedida.KG, new BigDecimal("150"), 2L,
                new BigDecimal("1650.0000"), new BigDecimal("11.0000")};
        // Latas: 40 un em 1 compra a R$ 0,35
        Object[] latas = {2L, "Latas", UnidadeMedida.UN, new BigDecimal("40"), 1L,
                new BigDecimal("14.0000"), new BigDecimal("0.3500")};
        when(repository.findComprasAgregadasPorMaterial(any())).thenReturn(List.of(cobre, latas));

        ReportResponse r = service.getRelatorioCompras("semana");

        MaterialReportItem item = r.getItens().get(0);
        assertThat(item.getValorTotal()).isEqualByComparingTo("1650.00");
        assertThat(item.getPrecoMedioCompra()).isEqualByComparingTo("11.00");
        assertThat(item.getCustoMedioAtual()).isEqualByComparingTo("11.00");
        assertThat(item.getUnidadeMedida()).isEqualTo("KG");

        assertThat(r.getItens().get(1).getPrecoMedioCompra()).isEqualByComparingTo("0.35");
        assertThat(r.getValorTotal()).isEqualByComparingTo("1664.00");
        assertThat(r.getTotalMovimentacoes()).isEqualTo(3);
        assertThat(r.getPeriodo()).isEqualTo("SEMANA");
    }

    @Test
    void periodoInvalidoEhRecusado() {
        assertThatThrownBy(() -> service.getRelatorioCompras("ANO"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
