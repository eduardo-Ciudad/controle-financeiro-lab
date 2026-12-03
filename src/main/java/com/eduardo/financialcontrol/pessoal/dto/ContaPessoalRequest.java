package com.eduardo.financialcontrol.pessoal.dto;

import com.eduardo.financialcontrol.pessoal.CategoriaConta;
import com.eduardo.financialcontrol.pessoal.Repeticao;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ContaPessoalRequest(
        @NotBlank @Size(max = 200) String descricao,
        @NotNull @Positive BigDecimal valor,
        @NotNull LocalDate dataVencimento,
        CategoriaConta categoria,
        Repeticao repeticao,
        Integer parcelas
) {
    public ContaPessoalRequest(String descricao, BigDecimal valor, LocalDate dataVencimento) {
        this(descricao, valor, dataVencimento, null, null, null);
    }

    public CategoriaConta categoriaOuPadrao() {
        return categoria == null ? CategoriaConta.OUTROS : categoria;
    }

    public Repeticao repeticaoOuPadrao() {
        return repeticao == null ? Repeticao.UNICA : repeticao;
    }
}
