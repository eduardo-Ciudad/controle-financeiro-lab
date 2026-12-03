package com.eduardo.financialcontrol.pessoal.dto;

import com.eduardo.financialcontrol.pessoal.CategoriaConta;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record AtualizarContaRequest(
        @NotBlank @Size(max = 200) String descricao,
        CategoriaConta categoria,
        @NotNull @Positive BigDecimal valor,
        @NotNull LocalDate dataVencimento,
        boolean aplicarNasProximas
) {}
