package com.eduardo.financialcontrol.estoque.dto;

import com.eduardo.financialcontrol.estoque.OrigemMovimentacao;
import com.eduardo.financialcontrol.estoque.TipoMovimentacao;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MovimentacaoEstoqueLinha(
        Long id,
        LocalDate data,
        TipoMovimentacao tipo,
        OrigemMovimentacao origem,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal quantidade,
        String descricaoOrigem,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal saldoDepois
) {}
