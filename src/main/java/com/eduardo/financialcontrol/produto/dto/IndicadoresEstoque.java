package com.eduardo.financialcontrol.produto.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;

public record IndicadoresEstoque(
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal valorCusto,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal valorVenda,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal lucroPotencial,
        long produtosSemCusto,
        long semEstoque,
        long estoqueBaixo
) {}
