package com.eduardo.financialcontrol.produto;

import com.eduardo.financialcontrol.estoque.SituacaoEstoque;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record ProdutoComEstoque(
        Long id,
        String nome,
        String descricao,
        BigDecimal precoCusto,
        BigDecimal precoVenda,
        BigDecimal estoqueMinimo,
        boolean ativo,
        BigDecimal quantidade
) {

    public ProdutoComEstoque {
        quantidade = quantidade == null ? BigDecimal.ZERO : quantidade;
    }

    public static ProdutoComEstoque de(ProdutoEstoqueView view) {
        return new ProdutoComEstoque(view.getId(), view.getNome(), view.getDescricao(), view.getPrecoCusto(),
                view.getPrecoVenda(), view.getEstoqueMinimo(), Boolean.TRUE.equals(view.getAtivo()), view.getQuantidade());
    }

    public static ProdutoComEstoque de(Produto produto, BigDecimal quantidade) {
        return new ProdutoComEstoque(produto.getId(), produto.getNome(), produto.getDescricao(), produto.getPrecoCusto(),
                produto.getPrecoVenda(), produto.getEstoqueMinimo(), Boolean.TRUE.equals(produto.getAtivo()), quantidade);
    }

    public SituacaoEstoque situacao() {
        return SituacaoEstoque.de(quantidade, estoqueMinimo);
    }

    public boolean semCusto() {
        return precoCusto == null;
    }

    public BigDecimal lucroPorUnidade() {
        if (precoCusto == null || precoVenda == null) {
            return null;
        }
        return precoVenda.subtract(precoCusto);
    }

    public BigDecimal margemLucro() {
        BigDecimal lucro = lucroPorUnidade();
        if (lucro == null || precoVenda.signum() == 0) {
            return null;
        }
        return lucro.divide(precoVenda, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100))
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal valorCusto() {
        return valorParado(precoCusto);
    }

    public BigDecimal valorVenda() {
        return valorParado(precoVenda);
    }

    public BigDecimal lucroPotencial() {
        BigDecimal custo = valorCusto();
        BigDecimal venda = valorVenda();
        if (custo == null || venda == null) {
            return null;
        }
        return venda.subtract(custo);
    }

    private BigDecimal valorParado(BigDecimal preco) {
        if (preco == null) {
            return null;
        }
        if (quantidade.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return quantidade.multiply(preco).setScale(2, RoundingMode.HALF_UP);
    }
}
