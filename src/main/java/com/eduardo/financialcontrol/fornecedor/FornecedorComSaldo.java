package com.eduardo.financialcontrol.fornecedor;

import com.eduardo.financialcontrol.saldo.SituacaoSaldo;

import java.math.BigDecimal;
import java.time.LocalDate;

public record FornecedorComSaldo(
        Long id,
        String nome,
        String documento,
        String telefone,
        String email,
        boolean ativo,
        BigDecimal saldo,
        LocalDate ultimaData,
        String ultimaCategoria,
        String ultimaCategoriaOriginal,
        String ultimaForma,
        BigDecimal ultimaQuantidadeItens
) {

    public FornecedorComSaldo {
        saldo = saldo == null ? BigDecimal.ZERO : saldo;
    }

    public static FornecedorComSaldo de(FornecedorComSaldoView view) {
        return new FornecedorComSaldo(view.getId(), view.getNome(), view.getDocumento(), view.getTelefone(),
                view.getEmail(), Boolean.TRUE.equals(view.getAtivo()), view.getSaldo(), view.getUltimaData(),
                view.getUltimaCategoria(), view.getUltimaCategoriaOriginal(), view.getUltimaForma(),
                view.getUltimaQuantidadeItens());
    }

    public SituacaoSaldo situacao() {
        return SituacaoSaldo.de(saldo);
    }

    public boolean devendo() {
        return saldo.signum() > 0;
    }
}
