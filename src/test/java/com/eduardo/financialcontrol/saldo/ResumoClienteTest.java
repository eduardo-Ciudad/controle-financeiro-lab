package com.eduardo.financialcontrol.saldo;

import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.lancamento.Lancamento;
import com.eduardo.financialcontrol.lancamento.Natureza;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ResumoClienteTest {

    @Test
    void calcular_somaTotaisBrutosDeCompraPagamentoEEstorno() {
        // Arrange
        Lancamento compra1 = lancamento(1L, LocalDate.of(2026, 10, 2), Natureza.DEBITO, Categoria.COMPRA, "683.40");
        Lancamento compra2 = lancamento(2L, LocalDate.of(2026, 11, 1), Natureza.DEBITO, Categoria.COMPRA, "59.90");
        Lancamento pagamento = lancamento(3L, LocalDate.of(2026, 10, 15), Natureza.CREDITO, Categoria.PAGAMENTO, "309.90");
        Lancamento estorno = lancamento(4L, LocalDate.of(2026, 11, 3), Natureza.CREDITO, Categoria.ESTORNO, "59.90");
        Lancamento ajuste = lancamento(5L, LocalDate.of(2026, 11, 4), Natureza.DEBITO, Categoria.AJUSTE, "10.00");

        // Act
        ResumoCliente resumo = ResumoCliente.calcular(List.of(compra1, compra2, pagamento, estorno, ajuste));

        // Assert
        assertThat(resumo.comprouTotal()).isEqualByComparingTo("743.30");
        assertThat(resumo.pagouTotal()).isEqualByComparingTo("309.90");
        assertThat(resumo.estornadoTotal()).isEqualByComparingTo("59.90");
    }

    @Test
    void calcular_ultimoPagamentoEOMaisRecenteENaoOPrimeiroDaLista() {
        // Arrange
        Lancamento pagamentoNovo = lancamento(7L, LocalDate.of(2026, 11, 20), Natureza.CREDITO, Categoria.PAGAMENTO, "300.00");
        Lancamento pagamentoAntigo = lancamento(2L, LocalDate.of(2026, 10, 15), Natureza.CREDITO, Categoria.PAGAMENTO, "309.90");

        // Act
        ResumoCliente resumo = ResumoCliente.calcular(List.of(pagamentoAntigo, pagamentoNovo));

        // Assert
        assertThat(resumo.ultimoPagamentoData()).isEqualTo(LocalDate.of(2026, 11, 20));
        assertThat(resumo.ultimoPagamentoValor()).isEqualByComparingTo("300.00");
    }

    @Test
    void calcular_doisPagamentosNoMesmoDia_usaODeMaiorId() {
        // Arrange
        Lancamento primeiro = lancamento(3L, LocalDate.of(2026, 11, 20), Natureza.CREDITO, Categoria.PAGAMENTO, "100.00");
        Lancamento segundo = lancamento(4L, LocalDate.of(2026, 11, 20), Natureza.CREDITO, Categoria.PAGAMENTO, "50.00");

        // Act
        ResumoCliente resumo = ResumoCliente.calcular(List.of(segundo, primeiro));

        // Assert
        assertThat(resumo.ultimoPagamentoValor()).isEqualByComparingTo("50.00");
    }

    @Test
    void calcular_compradoDesdeUltimoPagamento_somaSoComprasPosteriores() {
        // Arrange
        Lancamento compraAntes = lancamento(1L, LocalDate.of(2026, 11, 12), Natureza.DEBITO, Categoria.COMPRA, "139.90");
        Lancamento pagamento = lancamento(2L, LocalDate.of(2026, 11, 20), Natureza.CREDITO, Categoria.PAGAMENTO, "300.00");
        Lancamento compraMesmoDiaDepois = lancamento(3L, LocalDate.of(2026, 11, 20), Natureza.DEBITO, Categoria.COMPRA, "20.00");
        Lancamento compraDepois = lancamento(4L, LocalDate.of(2026, 11, 28), Natureza.DEBITO, Categoria.COMPRA, "209.70");

        // Act
        ResumoCliente resumo = ResumoCliente.calcular(List.of(compraAntes, pagamento, compraMesmoDiaDepois, compraDepois));

        // Assert
        assertThat(resumo.compradoDesdeUltimoPagamento()).isEqualByComparingTo("229.70");
    }

    @Test
    void calcular_clienteQueNuncaPagou_semUltimoPagamentoEComTudoComprado() {
        // Arrange
        Lancamento compra1 = lancamento(1L, LocalDate.of(2026, 11, 1), Natureza.DEBITO, Categoria.COMPRA, "100.00");
        Lancamento compra2 = lancamento(2L, LocalDate.of(2026, 11, 5), Natureza.DEBITO, Categoria.COMPRA, "50.00");

        // Act
        ResumoCliente resumo = ResumoCliente.calcular(List.of(compra1, compra2));

        // Assert
        assertThat(resumo.ultimoPagamentoData()).isNull();
        assertThat(resumo.ultimoPagamentoValor()).isNull();
        assertThat(resumo.compradoDesdeUltimoPagamento()).isEqualByComparingTo("150.00");
    }

    @Test
    void calcular_listaVazia_retornaZeros() {
        // Act
        ResumoCliente resumo = ResumoCliente.calcular(List.of());

        // Assert
        assertThat(resumo.comprouTotal()).isEqualByComparingTo("0.00");
        assertThat(resumo.pagouTotal()).isEqualByComparingTo("0.00");
        assertThat(resumo.estornadoTotal()).isEqualByComparingTo("0.00");
        assertThat(resumo.ultimoPagamentoData()).isNull();
        assertThat(resumo.compradoDesdeUltimoPagamento()).isEqualByComparingTo("0.00");
    }

    private Lancamento lancamento(Long id, LocalDate data, Natureza natureza, Categoria categoria, String valor) {
        Lancamento l = new Lancamento(null);
        l.setId(id);
        l.setDataCompetencia(data);
        l.setNatureza(natureza);
        l.setCategoria(categoria);
        l.setValor(new BigDecimal(valor));
        return l;
    }
}
