package com.eduardo.financialcontrol.fornecedor.dto;

import com.eduardo.financialcontrol.lancamento.FormaPagamento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record CompraFornecedorRequest(
        @NotEmpty @Valid List<ItemCompraFornecedorRequest> itens,
        @NotNull @PastOrPresent LocalDate dataCompetencia,
        @Size(max = 255) String descricao,
        FormaPagamento formaPagamento,
        Boolean atualizarCusto
) {
    public boolean pagoNaHora() {
        return formaPagamento != null && formaPagamento != FormaPagamento.FIADO;
    }

    public boolean deveAtualizarCusto() {
        return Boolean.TRUE.equals(atualizarCusto);
    }
}
