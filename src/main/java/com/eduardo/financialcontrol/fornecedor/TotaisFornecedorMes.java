package com.eduardo.financialcontrol.fornecedor;

import com.eduardo.financialcontrol.lancamento.Categoria;

import java.math.BigDecimal;
import java.util.List;

public record TotaisFornecedorMes(BigDecimal comprado, long compras, BigDecimal pago, long pagamentos) {

    public static TotaisFornecedorMes calcular(List<LancamentoFornecedor> lancamentos) {
        BigDecimal comprado = BigDecimal.ZERO.setScale(2);
        BigDecimal pago = BigDecimal.ZERO.setScale(2);
        long compras = 0;
        long pagamentos = 0;
        for (LancamentoFornecedor l : lancamentos) {
            Categoria efetiva = l.getCategoria() == Categoria.ESTORNO && l.getEstornoDe() != null
                    ? l.getEstornoDe().getCategoria()
                    : l.getCategoria();
            int sinal = l.getCategoria() == Categoria.ESTORNO ? -1 : 1;
            if (efetiva == Categoria.COMPRA) {
                comprado = comprado.add(l.getValor().multiply(BigDecimal.valueOf(sinal)));
                compras += sinal;
            } else if (efetiva == Categoria.PAGAMENTO) {
                pago = pago.add(l.getValor().multiply(BigDecimal.valueOf(sinal)));
                pagamentos += sinal;
            }
        }
        return new TotaisFornecedorMes(comprado, compras, pago, pagamentos);
    }
}
