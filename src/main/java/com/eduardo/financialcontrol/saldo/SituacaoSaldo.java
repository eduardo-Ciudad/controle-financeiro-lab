package com.eduardo.financialcontrol.saldo;

import java.math.BigDecimal;

public enum SituacaoSaldo {
    DEVEDOR, CREDOR, QUITADO;

    public static SituacaoSaldo de(BigDecimal saldo) {
        if (saldo == null || saldo.signum() == 0) {
            return QUITADO;
        }
        return saldo.signum() > 0 ? DEVEDOR : CREDOR;
    }
}
