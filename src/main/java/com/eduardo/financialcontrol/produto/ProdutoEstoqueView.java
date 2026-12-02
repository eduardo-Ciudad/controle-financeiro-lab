package com.eduardo.financialcontrol.produto;

import java.math.BigDecimal;

public interface ProdutoEstoqueView {

    Long getId();

    String getNome();

    String getDescricao();

    BigDecimal getPrecoCusto();

    BigDecimal getPrecoVenda();

    BigDecimal getEstoqueMinimo();

    Boolean getAtivo();

    BigDecimal getQuantidade();
}
