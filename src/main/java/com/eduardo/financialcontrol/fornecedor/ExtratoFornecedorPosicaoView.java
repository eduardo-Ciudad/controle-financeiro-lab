package com.eduardo.financialcontrol.fornecedor;

import java.math.BigDecimal;

public interface ExtratoFornecedorPosicaoView {

    Long getId();

    BigDecimal getMaisRecentes();

    Boolean getEstornado();

    String getCategoriaOriginal();
}
