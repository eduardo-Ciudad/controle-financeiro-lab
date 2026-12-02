package com.eduardo.financialcontrol.estoque;

import java.math.BigDecimal;

public enum SituacaoEstoque {
    SEM_ESTOQUE, BAIXO, OK;

    public static SituacaoEstoque de(BigDecimal quantidade, BigDecimal estoqueMinimo) {
        BigDecimal atual = quantidade == null ? BigDecimal.ZERO : quantidade;
        if (atual.signum() <= 0) {
            return SEM_ESTOQUE;
        }
        if (estoqueMinimo != null && atual.compareTo(estoqueMinimo) <= 0) {
            return BAIXO;
        }
        return OK;
    }

    public boolean precisaRepor() {
        return this != OK;
    }
}
