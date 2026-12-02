package com.eduardo.financialcontrol.saldo;

import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.lancamento.Lancamento;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

public record TotaisDoPeriodo(BigDecimal vendido, BigDecimal recebido) {

    public static TotaisDoPeriodo calcular(List<Lancamento> lancamentos) {
        BigDecimal vendido = BigDecimal.ZERO;
        BigDecimal recebido = BigDecimal.ZERO;

        for (Lancamento lancamento : lancamentos) {
            Categoria categoriaAfetada = categoriaAfetada(lancamento);
            BigDecimal valor = lancamento.getCategoria() == Categoria.ESTORNO
                    ? lancamento.getValor().negate()
                    : lancamento.getValor();

            if (categoriaAfetada == Categoria.COMPRA) {
                vendido = vendido.add(valor);
            } else if (categoriaAfetada == Categoria.PAGAMENTO) {
                recebido = recebido.add(valor);
            }
        }

        return new TotaisDoPeriodo(vendido, recebido);
    }

    public static SortedMap<YearMonth, TotaisDoPeriodo> porMes(List<Lancamento> lancamentos) {
        return lancamentos.stream()
                .collect(Collectors.groupingBy(
                        lancamento -> YearMonth.from(lancamento.getDataCompetencia()),
                        TreeMap::new,
                        Collectors.collectingAndThen(Collectors.toList(), TotaisDoPeriodo::calcular)));
    }

    private static Categoria categoriaAfetada(Lancamento lancamento) {
        if (lancamento.getCategoria() != Categoria.ESTORNO) {
            return lancamento.getCategoria();
        }
        Lancamento original = lancamento.getEstornoDe();
        return original == null ? null : original.getCategoria();
    }
}
