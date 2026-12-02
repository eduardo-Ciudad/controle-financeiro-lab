package com.eduardo.financialcontrol.saldo;

import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.lancamento.Lancamento;

import java.math.BigDecimal;
import java.util.List;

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

    private static Categoria categoriaAfetada(Lancamento lancamento) {
        if (lancamento.getCategoria() != Categoria.ESTORNO) {
            return lancamento.getCategoria();
        }
        Lancamento original = lancamento.getEstornoDe();
        return original == null ? null : original.getCategoria();
    }
}
