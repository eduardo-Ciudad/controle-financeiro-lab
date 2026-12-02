package com.eduardo.financialcontrol.produto.dto;

import com.eduardo.financialcontrol.estoque.SituacaoEstoque;
import com.eduardo.financialcontrol.produto.ProdutoComEstoque;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;

public record ProdutoResumoResponse(
        Long id,
        String nome,
        String descricao,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal precoCusto,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal precoVenda,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal margemLucro,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal quantidade,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal estoqueMinimo,
        SituacaoEstoque situacao,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal valorCusto,
        boolean ativo
) {
    public static ProdutoResumoResponse de(ProdutoComEstoque p) {
        return new ProdutoResumoResponse(p.id(), p.nome(), p.descricao(), p.precoCusto(), p.precoVenda(),
                p.margemLucro(), p.quantidade(), p.estoqueMinimo(), p.situacao(), p.valorCusto(), p.ativo());
    }
}
