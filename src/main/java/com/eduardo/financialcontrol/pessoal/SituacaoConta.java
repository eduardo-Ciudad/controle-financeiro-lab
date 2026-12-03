package com.eduardo.financialcontrol.pessoal;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public enum SituacaoConta {
    PAGA, VENCIDA, VENCE_LOGO, A_PAGAR;

    public static final int DIAS_VENCE_LOGO = 3;

    public static SituacaoConta de(StatusConta status, LocalDate vencimento, LocalDate hoje) {
        if (status == StatusConta.PAGA) {
            return PAGA;
        }
        long dias = diasAteVencer(vencimento, hoje);
        if (dias < 0) {
            return VENCIDA;
        }
        return dias <= DIAS_VENCE_LOGO ? VENCE_LOGO : A_PAGAR;
    }

    public static long diasAteVencer(LocalDate vencimento, LocalDate hoje) {
        return ChronoUnit.DAYS.between(hoje, vencimento);
    }
}
