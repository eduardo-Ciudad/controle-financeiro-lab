package com.eduardo.financialcontrol.fornecedor;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.compra;
import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.estorno;
import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.pagamento;
import static org.assertj.core.api.Assertions.assertThat;

class TotaisFornecedorMesTest {

    private static final LocalDate DIA = LocalDate.of(2026, 11, 10);

    @Test
    void somaComprasEPagamentosDoPeriodo() {
        TotaisFornecedorMes totais = TotaisFornecedorMes.calcular(List.of(
                compra(1L, "630.00", DIA), compra(2L, "720.00", DIA), pagamento(3L, "500.00", DIA)));

        assertThat(totais.comprado()).isEqualByComparingTo("1350.00");
        assertThat(totais.compras()).isEqualTo(2);
        assertThat(totais.pago()).isEqualByComparingTo("500.00");
        assertThat(totais.pagamentos()).isEqualTo(1);
    }

    @Test
    void estornoDescontaConformeACategoriaDoOriginal() {
        LancamentoFornecedor compraEstornada = compra(1L, "90.00", DIA);
        LancamentoFornecedor pagamentoEstornado = pagamento(2L, "100.00", DIA);
        TotaisFornecedorMes totais = TotaisFornecedorMes.calcular(List.of(
                compra(3L, "630.00", DIA), compraEstornada, estorno(4L, compraEstornada, DIA),
                pagamento(5L, "500.00", DIA), pagamentoEstornado, estorno(6L, pagamentoEstornado, DIA)));

        assertThat(totais.comprado()).isEqualByComparingTo("630.00");
        assertThat(totais.compras()).isEqualTo(1);
        assertThat(totais.pago()).isEqualByComparingTo("500.00");
        assertThat(totais.pagamentos()).isEqualTo(1);
    }

    @Test
    void estornoDeLancamentoDeOutroMes_descontaNesteMes() {
        LancamentoFornecedor compraAntiga = compra(1L, "90.00", DIA.minusMonths(1));

        TotaisFornecedorMes totais = TotaisFornecedorMes.calcular(List.of(estorno(2L, compraAntiga, DIA)));

        assertThat(totais.comprado()).isEqualByComparingTo("-90.00");
    }

    @Test
    void vazio_zerado() {
        TotaisFornecedorMes totais = TotaisFornecedorMes.calcular(List.of());

        assertThat(totais.comprado()).isEqualByComparingTo("0");
        assertThat(totais.pagamentos()).isZero();
    }
}
