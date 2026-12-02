package com.eduardo.financialcontrol.estoque;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface MovimentacaoEstoqueView {

    Long getId();

    LocalDate getData();

    String getTipo();

    String getOrigem();

    BigDecimal getQuantidade();

    String getClienteNome();

    String getFornecedorNome();

    String getMotivoAjuste();

    String getObservacao();
}
