package com.eduardo.financialcontrol.fornecedor.dto;

import com.eduardo.financialcontrol.fornecedor.Fornecedor;
import com.eduardo.financialcontrol.fornecedor.ResumoFornecedor;
import com.eduardo.financialcontrol.saldo.SituacaoSaldo;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

public record FornecedorDetalheResponse(
        Long id,
        String nome,
        String documento,
        String telefone,
        String email,
        String observacao,
        boolean ativo,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal saldo,
        SituacaoSaldo situacao,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal compradoTotal,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal pagoTotal,
        long quantidadeCompras,
        LocalDate ultimaCompraData,
        LocalDate ultimoPagamentoData,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal ultimoPagamentoValor
) {
    public static FornecedorDetalheResponse de(Fornecedor f, BigDecimal saldo, ResumoFornecedor resumo) {
        BigDecimal atual = saldo == null ? BigDecimal.ZERO : saldo;
        return new FornecedorDetalheResponse(f.getId(), f.getNome(), f.getDocumento(), f.getTelefone(), f.getEmail(),
                f.getObservacao(), Boolean.TRUE.equals(f.getAtivo()), atual, SituacaoSaldo.de(atual),
                resumo.compradoTotal(), resumo.pagoTotal(), resumo.quantidadeCompras(), resumo.ultimaCompraData(),
                resumo.ultimoPagamentoData(), resumo.ultimoPagamentoValor());
    }
}
