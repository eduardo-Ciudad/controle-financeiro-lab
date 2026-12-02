package com.eduardo.financialcontrol.produto.dto;

import org.springframework.data.domain.Page;

public record ProdutosResumoResponse(
        IndicadoresEstoque indicadores,
        ContagemProdutos contagem,
        Page<ProdutoResumoResponse> produtos
) {}
