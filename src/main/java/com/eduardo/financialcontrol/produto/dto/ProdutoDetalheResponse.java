package com.eduardo.financialcontrol.produto.dto;

import com.eduardo.financialcontrol.estoque.SituacaoEstoque;
import com.eduardo.financialcontrol.produto.ProdutoComEstoque;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;

public record ProdutoDetalheResponse(
        Long id,
        String nome,
        String descricao,
        boolean ativo,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal precoCusto,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal precoVenda,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal lucroPorUnidade,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal margemLucro,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal quantidade,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal estoqueMinimo,
        SituacaoEstoque situacao,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal valorCusto,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal valorVenda,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal lucroPotencial,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal vendidosUltimos30Dias,
        Integer diasDeEstoque
) {
    public static ProdutoDetalheResponse de(ProdutoComEstoque p, BigDecimal vendidosUltimos30Dias, Integer diasDeEstoque) {
        return new ProdutoDetalheResponse(p.id(), p.nome(), p.descricao(), p.ativo(), p.precoCusto(), p.precoVenda(),
                p.lucroPorUnidade(), p.margemLucro(), p.quantidade(), p.estoqueMinimo(), p.situacao(),
                p.valorCusto(), p.valorVenda(), p.lucroPotencial(), vendidosUltimos30Dias, diasDeEstoque);
    }
}
