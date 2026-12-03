package com.eduardo.financialcontrol.fornecedor;

import com.eduardo.financialcontrol.lancamento.Categoria;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public record ResumoFornecedor(
        BigDecimal compradoTotal,
        BigDecimal pagoTotal,
        long quantidadeCompras,
        LocalDate ultimaCompraData,
        LocalDate ultimoPagamentoData,
        BigDecimal ultimoPagamentoValor
) {

    private static final Comparator<LancamentoFornecedor> CRONOLOGICO = Comparator
            .comparing(LancamentoFornecedor::getDataCompetencia)
            .thenComparing(LancamentoFornecedor::getId, Comparator.nullsFirst(Comparator.naturalOrder()));

    public static ResumoFornecedor calcular(List<LancamentoFornecedor> lancamentos) {
        Set<Long> estornados = lancamentos.stream()
                .map(LancamentoFornecedor::getEstornoDe)
                .filter(Objects::nonNull)
                .map(LancamentoFornecedor::getId)
                .collect(Collectors.toSet());
        List<LancamentoFornecedor> validos = lancamentos.stream()
                .filter(l -> l.getCategoria() != Categoria.ESTORNO)
                .filter(l -> !estornados.contains(l.getId()))
                .toList();
        List<LancamentoFornecedor> compras = doTipo(validos, Categoria.COMPRA);
        List<LancamentoFornecedor> pagamentos = doTipo(validos, Categoria.PAGAMENTO);
        Optional<LancamentoFornecedor> ultimaCompra = compras.stream().max(CRONOLOGICO);
        Optional<LancamentoFornecedor> ultimoPagamento = pagamentos.stream().max(CRONOLOGICO);
        return new ResumoFornecedor(
                somar(compras),
                somar(pagamentos),
                compras.size(),
                ultimaCompra.map(LancamentoFornecedor::getDataCompetencia).orElse(null),
                ultimoPagamento.map(LancamentoFornecedor::getDataCompetencia).orElse(null),
                ultimoPagamento.map(LancamentoFornecedor::getValor).orElse(null)
        );
    }

    private static List<LancamentoFornecedor> doTipo(List<LancamentoFornecedor> lancamentos, Categoria categoria) {
        return lancamentos.stream().filter(l -> l.getCategoria() == categoria).toList();
    }

    private static BigDecimal somar(List<LancamentoFornecedor> lancamentos) {
        return lancamentos.stream()
                .map(LancamentoFornecedor::getValor)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }
}
