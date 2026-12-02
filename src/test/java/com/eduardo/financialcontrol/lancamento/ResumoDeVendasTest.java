package com.eduardo.financialcontrol.lancamento;

import com.eduardo.financialcontrol.lancamento.dto.ItemVendaResponse;
import com.eduardo.financialcontrol.lancamento.dto.VendaResumo;
import com.eduardo.financialcontrol.lancamento.dto.VendasDoMesResponse;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResumoDeVendasTest {

    @Test
    void montar_totaisIgnoramVendasEstornadas() {
        // Arrange
        List<VendaResumo> vendas = List.of(
                venda(1L, "Carlos", FormaPagamento.CARTAO, "119.70", false, "Paleta de Sombras"),
                venda(2L, "Patrícia", FormaPagamento.PIX, "59.90", true, "Base Líquida"),
                venda(3L, "Mariana", FormaPagamento.FIADO, "209.70", false, "Kit Hidratação"));

        // Act
        VendasDoMesResponse resumo = ResumoDeVendas.montar("2026-11", vendas, null, null);

        // Assert
        assertThat(resumo.totais().vendido()).isEqualByComparingTo("329.40");
        assertThat(resumo.totais().quantidade()).isEqualTo(2);
        assertThat(resumo.totais().estornadas()).isEqualTo(1);
        assertThat(resumo.vendas()).hasSize(3);
    }

    @Test
    void montar_separaPagoNaHoraDeFiado_eFormaNulaContaComoFiado() {
        // Arrange
        List<VendaResumo> vendas = List.of(
                venda(1L, "Juliana", FormaPagamento.PIX, "139.90", false, "Perfume"),
                venda(2L, "Lucas", FormaPagamento.DINHEIRO, "69.80", false, "Creme"),
                venda(3L, "Mariana", FormaPagamento.FIADO, "209.70", false, "Kit"),
                venda(4L, "Roberto", null, "49.90", false, "Óleo"));

        // Act
        VendasDoMesResponse resumo = ResumoDeVendas.montar("2026-11", vendas, null, null);

        // Assert
        assertThat(resumo.totais().pagoNaHora()).isEqualByComparingTo("209.70");
        assertThat(resumo.totais().fiado()).isEqualByComparingTo("259.60");
    }

    @Test
    void montar_ticketMedio_semVendasFicaZeroSemDividirPorZero() {
        // Act
        VendasDoMesResponse resumo = ResumoDeVendas.montar("2026-11", List.of(), null, null);

        // Assert
        assertThat(resumo.totais().ticketMedio()).isEqualByComparingTo("0.00");
        assertThat(resumo.totais().quantidade()).isZero();
    }

    @Test
    void montar_ticketMedio_arredondaEmDuasCasas() {
        // Arrange
        List<VendaResumo> vendas = List.of(
                venda(1L, "A", FormaPagamento.PIX, "100.00", false, "X"),
                venda(2L, "B", FormaPagamento.PIX, "100.00", false, "Y"),
                venda(3L, "C", FormaPagamento.PIX, "100.01", false, "Z"));

        // Act
        VendasDoMesResponse resumo = ResumoDeVendas.montar("2026-11", vendas, null, null);

        // Assert
        assertThat(resumo.totais().ticketMedio()).isEqualByComparingTo("100.00");
    }

    @Test
    void montar_filtroPorTipo_naoMudaOsTotaisDoMes() {
        // Arrange
        List<VendaResumo> vendas = List.of(
                venda(1L, "Juliana", FormaPagamento.PIX, "139.90", false, "Perfume"),
                venda(2L, "Mariana", FormaPagamento.FIADO, "209.70", false, "Kit"),
                venda(3L, "Roberto", null, "49.90", false, "Óleo"));

        // Act
        VendasDoMesResponse pagas = ResumoDeVendas.montar("2026-11", vendas, "PAGAS", null);
        VendasDoMesResponse fiado = ResumoDeVendas.montar("2026-11", vendas, "fiado", null);

        // Assert
        assertThat(pagas.vendas()).extracting(VendaResumo::id).containsExactly(1L);
        assertThat(fiado.vendas()).extracting(VendaResumo::id).containsExactly(2L, 3L);
        assertThat(pagas.totais().vendido()).isEqualByComparingTo("399.50");
    }

    @Test
    void montar_buscaPorClienteOuProduto_ignorandoMaiusculasEAcentos() {
        // Arrange
        List<VendaResumo> vendas = List.of(
                venda(1L, "Patrícia Gomes", FormaPagamento.PIX, "59.90", false, "Base Líquida"),
                venda(2L, "Lucas Pereira", FormaPagamento.DINHEIRO, "69.80", false, "Creme Hidratante"),
                venda(3L, "Ana Paula", FormaPagamento.PIX, "49.90", false, "Óleo de Argan"));

        // Act
        VendasDoMesResponse porCliente = ResumoDeVendas.montar("2026-11", vendas, null, "patricia");
        VendasDoMesResponse porProduto = ResumoDeVendas.montar("2026-11", vendas, null, "  OLEO ");

        // Assert
        assertThat(porCliente.vendas()).extracting(VendaResumo::id).containsExactly(1L);
        assertThat(porProduto.vendas()).extracting(VendaResumo::id).containsExactly(3L);
    }

    @Test
    void montar_tipoInvalido_lancaRegraDeNegocio() {
        // Act + Assert
        assertThatThrownBy(() -> ResumoDeVendas.montar("2026-11", List.of(), "CARTAO", null))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Tipo de venda inválido: CARTAO");
    }

    private VendaResumo venda(Long id, String cliente, FormaPagamento forma, String valor, boolean estornada,
                              String produto) {
        ItemVendaResponse item = new ItemVendaResponse(1L, produto, BigDecimal.ONE, new BigDecimal(valor),
                null, new BigDecimal(valor));
        return new VendaResumo(id, LocalDate.of(2026, 11, 20), 10L, cliente, false, forma,
                new BigDecimal(valor), estornada, List.of(item));
    }
}
