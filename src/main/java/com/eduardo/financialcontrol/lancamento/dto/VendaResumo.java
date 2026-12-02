package com.eduardo.financialcontrol.lancamento.dto;

import com.eduardo.financialcontrol.lancamento.FormaPagamento;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record VendaResumo(
        Long id,
        LocalDate data,
        Long clienteId,
        String clienteNome,
        boolean balcao,
        FormaPagamento formaPagamento,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal valor,
        boolean estornada,
        List<ItemVendaResponse> itens
) {}
