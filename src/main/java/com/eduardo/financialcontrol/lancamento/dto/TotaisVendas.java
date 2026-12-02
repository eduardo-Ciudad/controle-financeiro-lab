package com.eduardo.financialcontrol.lancamento.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;

public record TotaisVendas(
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal vendido,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal pagoNaHora,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal fiado,
        long quantidade,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal ticketMedio,
        long estornadas
) {}
