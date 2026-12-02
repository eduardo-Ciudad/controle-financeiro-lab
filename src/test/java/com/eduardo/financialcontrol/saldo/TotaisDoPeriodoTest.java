package com.eduardo.financialcontrol.saldo;

import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.lancamento.Lancamento;
import com.eduardo.financialcontrol.lancamento.Natureza;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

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
