package com.eduardo.financialcontrol.fornecedor.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;

public record IndicadoresFornecedores(
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal voceDeve,
        long fornecedoresDevendo,
        String maiorDividaNome,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal maiorDividaValor,
        String mes,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal compradoNoMes,
        long comprasNoMes,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal itensCompradosNoMes,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal pagoNoMes,
        long pagamentosNoMes
) {}
