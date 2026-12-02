package com.eduardo.financialcontrol.estoque.dto;

import com.eduardo.financialcontrol.estoque.MotivoAjuste;
import com.eduardo.financialcontrol.estoque.TipoMovimentacao;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AjusteEstoqueRequest(
        @NotNull TipoMovimentacao tipo,
        @NotNull @Positive BigDecimal quantidade,
        @Size(max = 255) String motivo,
        MotivoAjuste categoria
) {}
