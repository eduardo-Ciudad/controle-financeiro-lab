package com.eduardo.financialcontrol.pessoal.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;

public record IndicadoresContas(
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal vencidasTotal,
        long vencidasQuantidade,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal aPagarTotal,
        long aPagarQuantidade,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal proximos7DiasTotal,
        long proximos7DiasQuantidade,
        String proximos7DiasResumo,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal pagoTotal,
        long pagoQuantidade
) {}
