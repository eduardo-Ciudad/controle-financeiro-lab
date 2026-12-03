package com.eduardo.financialcontrol.fornecedor;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface FornecedorComSaldoView {

    Long getId();

    String getNome();

    String getDocumento();

    String getTelefone();

    String getEmail();

    Boolean getAtivo();

    BigDecimal getSaldo();

    LocalDate getUltimaData();

    String getUltimaCategoria();

    String getUltimaCategoriaOriginal();

    String getUltimaForma();

    BigDecimal getUltimaQuantidadeItens();
}
