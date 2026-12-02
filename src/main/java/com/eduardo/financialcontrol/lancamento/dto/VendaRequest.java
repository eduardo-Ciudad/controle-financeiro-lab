package com.eduardo.financialcontrol.lancamento.dto;

import com.eduardo.financialcontrol.lancamento.FormaPagamento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record VendaRequest(
        Long clienteId,
        @Valid List<ItemCompraRequest> itens,
        Long produtoId,
        @Positive BigDecimal quantidade,
        @Positive BigDecimal precoUnitario,
        FormaPagamento formaPagamento,
        @NotNull @PastOrPresent LocalDate dataCompetencia,
        @Size(max = 255) String descricao
) {}
