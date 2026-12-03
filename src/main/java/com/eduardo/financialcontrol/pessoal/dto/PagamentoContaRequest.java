package com.eduardo.financialcontrol.pessoal.dto;

import com.eduardo.financialcontrol.pessoal.FormaPagamentoConta;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PagamentoContaRequest(
        @Positive BigDecimal valorPago,
        LocalDate dataPagamento,
        FormaPagamentoConta formaPagamento,
        @Size(max = 255) String observacao
) {}
