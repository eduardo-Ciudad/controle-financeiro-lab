package com.eduardo.financialcontrol.fornecedor;

import com.eduardo.financialcontrol.estoque.MovimentacaoEstoque;
import com.eduardo.financialcontrol.fornecedor.dto.LinhaExtratoFornecedor;
import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public final class ExtratoFornecedor {

    private static final List<String> TIPOS = List.of("TODOS", "COMPRAS", "PAGAMENTOS");

    private ExtratoFornecedor() {
    }

    public static String tipo(String tipo) {
        String valor = tipo == null || tipo.isBlank() ? "TODOS" : tipo.trim().toUpperCase(Locale.ROOT);
        if (!TIPOS.contains(valor)) {
            throw new RegraDeNegocioException("Tipo de extrato inválido: " + tipo);
        }
        return valor;
    }

    public static List<LinhaExtratoFornecedor> montar(List<? extends ExtratoFornecedorPosicaoView> posicoes,
                                                      Map<Long, LancamentoFornecedor> lancamentos,
                                                      Map<Long, String> itensPorCompra,
                                                      BigDecimal saldoAtual) {
        BigDecimal atual = saldoAtual == null ? BigDecimal.ZERO : saldoAtual;
        List<LinhaExtratoFornecedor> linhas = new ArrayList<>();
        for (ExtratoFornecedorPosicaoView posicao : posicoes) {
            LancamentoFornecedor l = lancamentos.get(posicao.getId());
            if (l == null) {
                continue;
            }
            BigDecimal maisRecentes = posicao.getMaisRecentes() == null ? BigDecimal.ZERO : posicao.getMaisRecentes();
            String itens = itensPorCompra.get(l.getId());
            String descricao = itens != null && !itens.isBlank() ? itens : l.getDescricao();
            Categoria original = posicao.getCategoriaOriginal() == null
                    ? null
                    : Categoria.valueOf(posicao.getCategoriaOriginal());
            linhas.add(new LinhaExtratoFornecedor(
                    l.getId(), l.getNatureza(), l.getCategoria(), l.getValor(),
                    atual.subtract(maisRecentes), l.getDataCompetencia(), descricao,
                    l.getFormaPagamento(), l.getCriadoEm(),
                    Boolean.TRUE.equals(posicao.getEstornado()), original,
                    itens != null && !itens.isBlank() ? l.getDescricao() : null
            ));
        }
        return linhas;
    }

    public static Map<Long, String> itensPorCompra(List<MovimentacaoEstoque> movimentacoes) {
        return movimentacoes.stream()
                .filter(m -> m.getLancamentoFornecedorId() != null)
                .collect(Collectors.groupingBy(
                        MovimentacaoEstoque::getLancamentoFornecedorId,
                        java.util.LinkedHashMap::new,
                        Collectors.mapping(ExtratoFornecedor::descreverItem, Collectors.joining(", "))));
    }

    private static String descreverItem(MovimentacaoEstoque m) {
        return m.getQuantidade().stripTrailingZeros().toPlainString() + "x " + m.getProduto().getNome();
    }
}
