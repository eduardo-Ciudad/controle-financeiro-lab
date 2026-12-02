package com.eduardo.financialcontrol.cliente;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface ClienteResumoView {

    Long getId();

    String getNome();

    String getTelefone();

    Boolean getAtivo();

    BigDecimal getSaldo();

    LocalDate getUltimaData();

    String getUltimaCategoria();

    String getUltimaForma();
}
