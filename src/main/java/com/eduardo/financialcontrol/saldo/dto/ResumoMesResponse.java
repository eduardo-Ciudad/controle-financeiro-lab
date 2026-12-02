package com.eduardo.financialcontrol.saldo.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;

public record ResumoMesResponse(
        String mes,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal vendido,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal recebido,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal vendidoMesAnterior,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal recebidoMesAnterior,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal totalAReceber,
        long clientesDevendo,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal totalAPagarFornecedores,
        long fornecedoresAPagar
) {}
