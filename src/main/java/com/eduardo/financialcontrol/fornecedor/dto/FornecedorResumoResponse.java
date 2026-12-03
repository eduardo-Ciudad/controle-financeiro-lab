package com.eduardo.financialcontrol.fornecedor.dto;

import com.eduardo.financialcontrol.fornecedor.FornecedorComSaldo;
import com.eduardo.financialcontrol.saldo.SituacaoSaldo;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

public record FornecedorResumoResponse(
        Long id,
        String nome,
        String documento,
        String telefone,
        String email,
        boolean ativo,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal saldo,
        SituacaoSaldo situacao,
        LocalDate ultimaData,
        String ultimaCategoria,
        String ultimaCategoriaOriginal,
        String ultimaForma,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal ultimaQuantidadeItens
) {
    public static FornecedorResumoResponse de(FornecedorComSaldo f) {
        return new FornecedorResumoResponse(f.id(), f.nome(), f.documento(), f.telefone(), f.email(), f.ativo(),
                f.saldo(), f.situacao(), f.ultimaData(), f.ultimaCategoria(), f.ultimaCategoriaOriginal(),
                f.ultimaForma(), f.ultimaQuantidadeItens());
    }
}
