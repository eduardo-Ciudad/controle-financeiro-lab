package com.eduardo.financialcontrol.saldo;

import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.lancamento.Lancamento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public record ResumoCliente(
        BigDecimal comprouTotal,
        BigDecimal pagouTotal,
        BigDecimal estornadoTotal,
        LocalDate ultimoPagamentoData,
        BigDecimal ultimoPagamentoValor,
        BigDecimal compradoDesdeUltimoPagamento
) {

    private static final Comparator<Lancamento> CRONOLOGICO = Comparator
            .comparing(Lancamento::getDataCompetencia)
            .thenComparing(Lancamento::getId, Comparator.nullsFirst(Comparator.naturalOrder()));

    public static ResumoCliente calcular(List<Lancamento> lancamentos) {
        Optional<Lancamento> ultimoPagamento = lancamentos.stream()
                .filter(l -> l.getCategoria() == Categoria.PAGAMENTO)
                .max(CRONOLOGICO);

        BigDecimal compradoDesde = lancamentos.stream()
                .filter(l -> l.getCategoria() == Categoria.COMPRA)
                .filter(l -> ultimoPagamento.isEmpty() || CRONOLOGICO.compare(l, ultimoPagamento.get()) > 0)
                .map(Lancamento::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new ResumoCliente(
                somar(lancamentos, Categoria.COMPRA),
                somar(lancamentos, Categoria.PAGAMENTO),
                somar(lancamentos, Categoria.ESTORNO),
                ultimoPagamento.map(Lancamento::getDataCompetencia).orElse(null),
                ultimoPagamento.map(Lancamento::getValor).orElse(null),
                compradoDesde
        );
    }

    private static BigDecimal somar(List<Lancamento> lancamentos, Categoria categoria) {
        return lancamentos.stream()
                .filter(l -> l.getCategoria() == categoria)
                .map(Lancamento::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
