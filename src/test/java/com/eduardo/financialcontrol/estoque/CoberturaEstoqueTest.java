package com.eduardo.financialcontrol.estoque;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CoberturaEstoqueTest {

    @Test
    void semVendas_naoDaParaEstimar() {
        assertThat(CoberturaEstoque.emDias(new BigDecimal("24"), BigDecimal.ZERO)).isNull();
        assertThat(CoberturaEstoque.emDias(new BigDecimal("24"), null)).isNull();
    }

    @Test
    void semEstoque_zeroDias() {
        assertThat(CoberturaEstoque.emDias(BigDecimal.ZERO, new BigDecimal("5"))).isZero();
    }

    @Test
    void divideAQuantidadePeloGiroDiario() {
        assertThat(CoberturaEstoque.emDias(new BigDecimal("24"), new BigDecimal("5"))).isEqualTo(144);
    }

    @Test
    void arredondaParaBaixo() {
        assertThat(CoberturaEstoque.emDias(new BigDecimal("2"), new BigDecimal("7"))).isEqualTo(8);
    }
}
