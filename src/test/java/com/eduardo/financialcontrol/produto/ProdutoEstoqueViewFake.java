package com.eduardo.financialcontrol.produto;

import java.math.BigDecimal;

public record ProdutoEstoqueViewFake(
        Long id,
        String nome,
        BigDecimal precoCusto,
        BigDecimal precoVenda,
        BigDecimal estoqueMinimo,
        Boolean ativo,
        BigDecimal quantidade
) implements ProdutoEstoqueView {

    public static ProdutoEstoqueViewFake ativo(Long id, String nome, String custo, String venda, String quantidade) {
        return new ProdutoEstoqueViewFake(id, nome, custo == null ? null : new BigDecimal(custo),
                new BigDecimal(venda), null, true, new BigDecimal(quantidade));
    }

    @Override
    public Long getId() {
        return id;
    }

    @Override
    public String getNome() {
        return nome;
    }

    @Override
    public String getDescricao() {
        return null;
    }

    @Override
    public BigDecimal getPrecoCusto() {
        return precoCusto;
    }

    @Override
    public BigDecimal getPrecoVenda() {
        return precoVenda;
    }

    @Override
    public BigDecimal getEstoqueMinimo() {
        return estoqueMinimo;
    }

    @Override
    public Boolean getAtivo() {
        return ativo;
    }

    @Override
    public BigDecimal getQuantidade() {
        return quantidade;
    }
}
