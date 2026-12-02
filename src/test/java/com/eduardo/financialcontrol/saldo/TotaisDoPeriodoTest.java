package com.eduardo.financialcontrol.saldo;

import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.lancamento.Lancamento;
import com.eduardo.financialcontrol.lancamento.Natureza;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.SortedMap;

import static org.assertj.core.api.Assertions.assertThat;

class TotaisDoPeriodoTest {

    @Test
    void calcular_vendaEPagamento_somamCadaUmNoSeuLado() {
        // Arrange
        Lancamento venda = lancamento(Natureza.DEBITO, Categoria.COMPRA, "200.00");
        Lancamento pagamento = lancamento(Natureza.CREDITO, Categoria.PAGAMENTO, "50.00");

        // Act
        TotaisDoPeriodo totais = TotaisDoPeriodo.calcular(List.of(venda, pagamento));

        // Assert
        assertThat(totais.vendido()).isEqualByComparingTo("200.00");
        assertThat(totais.recebido()).isEqualByComparingTo("50.00");
    }

    @Test
    void calcular_estornoDeVenda_descontaDoVendidoENaoDoRecebido() {
        // Arrange
        Lancamento venda = lancamento(Natureza.DEBITO, Categoria.COMPRA, "300.00");
        Lancamento vendaEstornada = lancamento(Natureza.DEBITO, Categoria.COMPRA, "100.00");
        Lancamento estorno = estornoDe(vendaEstornada);
        Lancamento pagamento = lancamento(Natureza.CREDITO, Categoria.PAGAMENTO, "80.00");

        // Act
        TotaisDoPeriodo totais = TotaisDoPeriodo.calcular(List.of(venda, vendaEstornada, estorno, pagamento));

        // Assert
        assertThat(totais.vendido()).isEqualByComparingTo("300.00");
        assertThat(totais.recebido()).isEqualByComparingTo("80.00");
    }

    @Test
    void calcular_estornoDePagamento_descontaDoRecebidoENaoDoVendido() {
        // Arrange
        Lancamento venda = lancamento(Natureza.DEBITO, Categoria.COMPRA, "300.00");
        Lancamento pagamento = lancamento(Natureza.CREDITO, Categoria.PAGAMENTO, "100.00");
        Lancamento estorno = estornoDe(pagamento);

        // Act
        TotaisDoPeriodo totais = TotaisDoPeriodo.calcular(List.of(venda, pagamento, estorno));

        // Assert
        assertThat(totais.vendido()).isEqualByComparingTo("300.00");
        assertThat(totais.recebido()).isEqualByComparingTo("0.00");
    }

    @Test
    void calcular_estornoDeVendaDeOutroMes_deixaOVendidoDoMesNegativo() {
        // Arrange
        Lancamento vendaDoMesAnterior = lancamento(Natureza.DEBITO, Categoria.COMPRA, "120.00");
        Lancamento estornoNesteMes = estornoDe(vendaDoMesAnterior);

        // Act
        TotaisDoPeriodo totais = TotaisDoPeriodo.calcular(List.of(estornoNesteMes));

        // Assert
        assertThat(totais.vendido()).isEqualByComparingTo("-120.00");
        assertThat(totais.recebido()).isEqualByComparingTo("0.00");
    }

    @Test
    void calcular_ajuste_eIgnorado() {
        // Arrange
        Lancamento ajusteDebito = lancamento(Natureza.DEBITO, Categoria.AJUSTE, "40.00");
        Lancamento ajusteCredito = lancamento(Natureza.CREDITO, Categoria.AJUSTE, "15.00");

        // Act
        TotaisDoPeriodo totais = TotaisDoPeriodo.calcular(List.of(ajusteDebito, ajusteCredito));

        // Assert
        assertThat(totais.vendido()).isEqualByComparingTo("0.00");
        assertThat(totais.recebido()).isEqualByComparingTo("0.00");
    }

    @Test
    void calcular_listaVazia_retornaZeroEZero() {
        // Act
        TotaisDoPeriodo totais = TotaisDoPeriodo.calcular(List.of());

        // Assert
        assertThat(totais.vendido()).isEqualByComparingTo("0.00");
        assertThat(totais.recebido()).isEqualByComparingTo("0.00");
    }

    @Test
    void calcular_vendaNaoFiado_apareceNoVendidoENoRecebido() {
        // Arrange
        Lancamento venda = lancamento(Natureza.DEBITO, Categoria.COMPRA, "150.00");
        Lancamento pagamentoAutomatico = lancamento(Natureza.CREDITO, Categoria.PAGAMENTO, "150.00");

        // Act
        TotaisDoPeriodo totais = TotaisDoPeriodo.calcular(List.of(venda, pagamentoAutomatico));

        // Assert
        assertThat(totais.vendido()).isEqualByComparingTo("150.00");
        assertThat(totais.recebido()).isEqualByComparingTo("150.00");
    }

    @Test
    void calcular_estornoSemOriginal_eIgnorado() {
        // Arrange
        Lancamento estornoOrfao = lancamento(Natureza.CREDITO, Categoria.ESTORNO, "70.00");

        // Act
        TotaisDoPeriodo totais = TotaisDoPeriodo.calcular(List.of(estornoOrfao));

        // Assert
        assertThat(totais.vendido()).isEqualByComparingTo("0.00");
        assertThat(totais.recebido()).isEqualByComparingTo("0.00");
    }

    @Test
    void porMes_separaLancamentosDeMesesDiferentes() {
        // Arrange
        Lancamento vendaOutubro = lancamentoEm(LocalDate.of(2026, 10, 5), Natureza.DEBITO, Categoria.COMPRA, "100.00");
        Lancamento vendaNovembro = lancamentoEm(LocalDate.of(2026, 11, 8), Natureza.DEBITO, Categoria.COMPRA, "250.00");
        Lancamento pagamentoNovembro = lancamentoEm(LocalDate.of(2026, 11, 20), Natureza.CREDITO, Categoria.PAGAMENTO, "90.00");

        // Act
        SortedMap<YearMonth, TotaisDoPeriodo> porMes =
                TotaisDoPeriodo.porMes(List.of(vendaOutubro, vendaNovembro, pagamentoNovembro));

        // Assert
        assertThat(porMes).hasSize(2);
        assertThat(porMes.get(YearMonth.of(2026, 10)).vendido()).isEqualByComparingTo("100.00");
        assertThat(porMes.get(YearMonth.of(2026, 10)).recebido()).isEqualByComparingTo("0.00");
        assertThat(porMes.get(YearMonth.of(2026, 11)).vendido()).isEqualByComparingTo("250.00");
        assertThat(porMes.get(YearMonth.of(2026, 11)).recebido()).isEqualByComparingTo("90.00");
    }

    @Test
    void porMes_devolveMesesEmOrdemCrescente() {
        // Arrange
        Lancamento dezembro = lancamentoEm(LocalDate.of(2026, 12, 1), Natureza.DEBITO, Categoria.COMPRA, "10.00");
        Lancamento junho = lancamentoEm(LocalDate.of(2026, 6, 1), Natureza.DEBITO, Categoria.COMPRA, "10.00");
        Lancamento setembro = lancamentoEm(LocalDate.of(2026, 9, 1), Natureza.DEBITO, Categoria.COMPRA, "10.00");

        // Act
        SortedMap<YearMonth, TotaisDoPeriodo> porMes = TotaisDoPeriodo.porMes(List.of(dezembro, junho, setembro));

        // Assert
        assertThat(porMes.keySet())
                .containsExactly(YearMonth.of(2026, 6), YearMonth.of(2026, 9), YearMonth.of(2026, 12));
    }

    @Test
    void porMes_estornoDeVendaDoMesAnterior_descontaNoMesDoEstorno() {
        // Arrange
        Lancamento vendaNovembro = lancamentoEm(LocalDate.of(2026, 11, 28), Natureza.DEBITO, Categoria.COMPRA, "200.00");
        Lancamento estornoDezembro = lancamentoEm(LocalDate.of(2026, 12, 2), Natureza.CREDITO, Categoria.ESTORNO, "200.00");
        estornoDezembro.setEstornoDe(vendaNovembro);

        // Act
        SortedMap<YearMonth, TotaisDoPeriodo> porMes = TotaisDoPeriodo.porMes(List.of(vendaNovembro, estornoDezembro));

        // Assert
        assertThat(porMes.get(YearMonth.of(2026, 11)).vendido()).isEqualByComparingTo("200.00");
        assertThat(porMes.get(YearMonth.of(2026, 12)).vendido()).isEqualByComparingTo("-200.00");
        assertThat(porMes.get(YearMonth.of(2026, 12)).recebido()).isEqualByComparingTo("0.00");
    }

    @Test
    void porMes_listaVazia_retornaMapaVazio() {
        // Act
        SortedMap<YearMonth, TotaisDoPeriodo> porMes = TotaisDoPeriodo.porMes(List.of());

        // Assert
        assertThat(porMes).isEmpty();
    }

    private Lancamento lancamentoEm(LocalDate data, Natureza natureza, Categoria categoria, String valor) {
        Lancamento l = lancamento(natureza, categoria, valor);
        l.setDataCompetencia(data);
        return l;
    }

    private Lancamento lancamento(Natureza natureza, Categoria categoria, String valor) {
        Lancamento l = new Lancamento(null);
        l.setNatureza(natureza);
        l.setCategoria(categoria);
        l.setValor(new BigDecimal(valor));
        l.setDataCompetencia(LocalDate.of(2026, 11, 10));
        return l;
    }

    private Lancamento estornoDe(Lancamento original) {
        Natureza oposta = original.getNatureza() == Natureza.DEBITO ? Natureza.CREDITO : Natureza.DEBITO;
        Lancamento estorno = lancamento(oposta, Categoria.ESTORNO, original.getValor().toPlainString());
        estorno.setEstornoDe(original);
        return estorno;
    }
}
