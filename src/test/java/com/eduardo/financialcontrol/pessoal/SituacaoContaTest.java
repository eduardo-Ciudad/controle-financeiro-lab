package com.eduardo.financialcontrol.pessoal;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class SituacaoContaTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 3);

    @Test
    void paga_independeDaData() {
        assertThat(SituacaoConta.de(StatusConta.PAGA, HOJE.minusDays(30), HOJE)).isEqualTo(SituacaoConta.PAGA);
    }

    @Test
    void pendenteAntesDeHoje_vencida() {
        assertThat(SituacaoConta.de(StatusConta.PENDENTE, HOJE.minusDays(1), HOJE)).isEqualTo(SituacaoConta.VENCIDA);
    }

    @Test
    void venceHojeOuEmAte3Dias_venceLogo() {
        assertThat(SituacaoConta.de(StatusConta.PENDENTE, HOJE, HOJE)).isEqualTo(SituacaoConta.VENCE_LOGO);
        assertThat(SituacaoConta.de(StatusConta.PENDENTE, HOJE.plusDays(3), HOJE)).isEqualTo(SituacaoConta.VENCE_LOGO);
    }

    @Test
    void depoisDe3Dias_aPagar() {
        assertThat(SituacaoConta.de(StatusConta.PENDENTE, HOJE.plusDays(4), HOJE)).isEqualTo(SituacaoConta.A_PAGAR);
    }

    @Test
    void diasAteVencer_negativoQuandoPassou() {
        assertThat(SituacaoConta.diasAteVencer(LocalDate.of(2026, 11, 28), HOJE)).isEqualTo(-5);
        assertThat(SituacaoConta.diasAteVencer(LocalDate.of(2026, 12, 5), HOJE)).isEqualTo(2);
    }
}
