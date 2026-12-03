package com.eduardo.financialcontrol.fornecedor;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.compra;
import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.estorno;
import static com.eduardo.financialcontrol.fornecedor.LancamentosFornecedorFixture.pagamento;
import static org.assertj.core.api.Assertions.assertThat;

class ResumoFornecedorTest {

    private static final LocalDate DIA_06 = LocalDate.of(2026, 11, 6);
    private static final LocalDate DIA_14 = LocalDate.of(2026, 11, 14);
    private static final LocalDate DIA_18 = LocalDate.of(2026, 11, 18);

    @Test
    void somaComprasEPagamentosEAchaOsUltimos() {
        ResumoFornecedor resumo = ResumoFornecedor.calcular(List.of(
                compra(1L, "720.00", DIA_06),
                pagamento(2L, "500.00", DIA_14),
                compra(3L, "630.00", DIA_18)));

        assertThat(resumo.compradoTotal()).isEqualByComparingTo("1350.00");
        assertThat(resumo.pagoTotal()).isEqualByComparingTo("500.00");
        assertThat(resumo.quantidadeCompras()).isEqualTo(2);
        assertThat(resumo.ultimaCompraData()).isEqualTo(DIA_18);
        assertThat(resumo.ultimoPagamentoData()).isEqualTo(DIA_14);
        assertThat(resumo.ultimoPagamentoValor()).isEqualByComparingTo("500.00");
    }

    @Test
    void ignoraLancamentosEstornadosEOsProprioEstornos() {
        LancamentoFornecedor compraEstornada = compra(1L, "90.00", DIA_06);
        LancamentoFornecedor pagamentoEstornado = pagamento(3L, "200.00", DIA_18);
        ResumoFornecedor resumo = ResumoFornecedor.calcular(List.of(
                compraEstornada,
                estorno(2L, compraEstornada, DIA_14),
                compra(4L, "630.00", DIA_14),
                pagamentoEstornado,
                estorno(5L, pagamentoEstornado, DIA_18)));

        assertThat(resumo.compradoTotal()).isEqualByComparingTo("630.00");
        assertThat(resumo.quantidadeCompras()).isEqualTo(1);
        assertThat(resumo.pagoTotal()).isEqualByComparingTo("0");
        assertThat(resumo.ultimoPagamentoData()).isNull();
    }

    @Test
    void mesmoDia_desempataPeloId() {
        ResumoFornecedor resumo = ResumoFornecedor.calcular(List.of(
                pagamento(7L, "300.00", DIA_14),
                pagamento(5L, "100.00", DIA_14)));

        assertThat(resumo.ultimoPagamentoValor()).isEqualByComparingTo("300.00");
    }

    @Test
    void semLancamentos_zerado() {
        ResumoFornecedor resumo = ResumoFornecedor.calcular(List.of());

        assertThat(resumo.compradoTotal()).isEqualByComparingTo("0");
        assertThat(resumo.quantidadeCompras()).isZero();
        assertThat(resumo.ultimaCompraData()).isNull();
    }
}
