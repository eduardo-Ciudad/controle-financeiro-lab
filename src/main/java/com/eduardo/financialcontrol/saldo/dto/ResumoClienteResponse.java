package com.eduardo.financialcontrol.saldo.dto;

import com.eduardo.financialcontrol.saldo.SituacaoSaldo;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ResumoClienteResponse(
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal saldo,
        SituacaoSaldo situacao,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal comprouTotal,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal pagouTotal,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal estornadoTotal,
        LocalDate ultimoPagamentoData,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal ultimoPagamentoValor,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal compradoDesdeUltimoPagamento
) {}
