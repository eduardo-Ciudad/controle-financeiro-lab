package com.eduardo.financialcontrol.estoque;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class CoberturaEstoque {

    private static final BigDecimal DIAS_DA_JANELA = BigDecimal.valueOf(30);

    private CoberturaEstoque() {
    }

    public static Integer emDias(BigDecimal quantidade, BigDecimal vendidosUltimos30Dias) {
        if (vendidosUltimos30Dias == null || vendidosUltimos30Dias.signum() <= 0) {
            return null;
        }
        if (quantidade == null || quantidade.signum() <= 0) {
            return 0;
        }
        return quantidade.multiply(DIAS_DA_JANELA)
                .divide(vendidosUltimos30Dias, 0, RoundingMode.FLOOR)
                .intValue();
    }
}
