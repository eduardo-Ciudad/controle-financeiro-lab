package com.eduardo.financialcontrol.cliente.dto;

import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.lancamento.FormaPagamento;
import com.eduardo.financialcontrol.saldo.SituacaoSaldo;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ClienteResumoResponse(
        Long id,
        String nome,
        String telefone,
        boolean ativo,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal saldo,
        SituacaoSaldo situacao,
        LocalDate ultimaData,
        Categoria ultimaCategoria,
        FormaPagamento ultimaForma
) {}
