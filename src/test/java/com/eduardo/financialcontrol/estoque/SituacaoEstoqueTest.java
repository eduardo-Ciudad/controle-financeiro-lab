package com.eduardo.financialcontrol.estoque;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class SituacaoEstoqueTest {

    @Test
    void zeroOuNegativo_semEstoque() {
        assertThat(SituacaoEstoque.de(BigDecimal.ZERO, new BigDecimal("5"))).isEqualTo(SituacaoEstoque.SEM_ESTOQUE);
        assertThat(SituacaoEstoque.de(new BigDecimal("-2"), null)).isEqualTo(SituacaoEstoque.SEM_ESTOQUE);
        assertThat(SituacaoEstoque.de(null, null)).isEqualTo(SituacaoEstoque.SEM_ESTOQUE);
    }

    @Test
    void igualAoMinimo_baixo() {
        assertThat(SituacaoEstoque.de(new BigDecimal("5"), new BigDecimal("5.000"))).isEqualTo(SituacaoEstoque.BAIXO);
    }

    @Test
    void abaixoDoMinimo_baixo() {
        assertThat(SituacaoEstoque.de(new BigDecimal("2"), new BigDecimal("5"))).isEqualTo(SituacaoEstoque.BAIXO);
    }

    @Test
    void acimaDoMinimo_ok() {
        assertThat(SituacaoEstoque.de(new BigDecimal("6"), new BigDecimal("5"))).isEqualTo(SituacaoEstoque.OK);
    }

    @Test
    void semMinimoDefinido_soAlertaQuandoZera() {
        assertThat(SituacaoEstoque.de(BigDecimal.ONE, null)).isEqualTo(SituacaoEstoque.OK);
    }

    @Test
    void minimoZero_nuncaFicaBaixo() {
        assertThat(SituacaoEstoque.de(BigDecimal.ONE, BigDecimal.ZERO)).isEqualTo(SituacaoEstoque.OK);
    }

    @Test
    void precisaRepor_semEstoqueEBaixo() {
        assertThat(SituacaoEstoque.SEM_ESTOQUE.precisaRepor()).isTrue();
        assertThat(SituacaoEstoque.BAIXO.precisaRepor()).isTrue();
        assertThat(SituacaoEstoque.OK.precisaRepor()).isFalse();
    }
}
