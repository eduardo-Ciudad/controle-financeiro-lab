package com.eduardo.financialcontrol.pessoal;

import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecorrenciaTest {

    @Test
    void parcelas_divisaoExata() {
        assertThat(Recorrencia.valoresDasParcelas(new BigDecimal("4500.00"), 10))
                .allSatisfy(v -> assertThat(v).isEqualByComparingTo("450.00"));
    }

    @Test
    void parcelas_sobraDeCentavosVaiNaUltima() {
        List<BigDecimal> valores = Recorrencia.valoresDasParcelas(new BigDecimal("100.00"), 3);

        assertThat(valores).extracting(BigDecimal::toPlainString).containsExactly("33.33", "33.33", "33.34");
    }

    @Test
    void parcelas_quantidadeForaDoLimite() {
        assertThatThrownBy(() -> Recorrencia.valoresDasParcelas(BigDecimal.TEN, 1)).isInstanceOf(RegraDeNegocioException.class);
        assertThatThrownBy(() -> Recorrencia.valoresDasParcelas(BigDecimal.TEN, 49)).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void datas_dia31AjustaAoFimDoMesSemPerderODia() {
        assertThat(Recorrencia.datas(LocalDate.of(2027, 1, 31), 4)).containsExactly(
                LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31), LocalDate.of(2027, 4, 30));
    }

    @Test
    void datasAte_incluiOMesFinal() {
        assertThat(Recorrencia.datasAte(LocalDate.of(2026, 12, 5), YearMonth.of(2027, 2))).containsExactly(
                LocalDate.of(2026, 12, 5), LocalDate.of(2027, 1, 5), LocalDate.of(2027, 2, 5));
    }

    @Test
    void datasAte_vencimentoDepoisDoLimite_geraPeloMenosUma() {
        assertThat(Recorrencia.datasAte(LocalDate.of(2028, 3, 10), YearMonth.of(2027, 2)))
                .containsExactly(LocalDate.of(2028, 3, 10));
    }

    @Test
    void proximasDatas_completaAPartirDaUltimaUsandoODiaOriginal() {
        assertThat(Recorrencia.proximasDatas(LocalDate.of(2027, 2, 28), 31, YearMonth.of(2027, 4))).containsExactly(
                LocalDate.of(2027, 3, 31), LocalDate.of(2027, 4, 30));
    }

    @Test
    void proximasDatas_jaNoLimite_naoGeraNada() {
        assertThat(Recorrencia.proximasDatas(LocalDate.of(2027, 11, 5), 5, YearMonth.of(2027, 11))).isEmpty();
    }

    @Test
    void horizonte_doze_mesesContandoOAtual() {
        assertThat(Recorrencia.horizonte(LocalDate.of(2026, 12, 3))).isEqualTo(YearMonth.of(2027, 11));
    }
}
