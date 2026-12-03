package com.eduardo.financialcontrol.fornecedor;

import com.eduardo.financialcontrol.auth.Usuario;
import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.lancamento.Natureza;

import java.math.BigDecimal;
import java.time.LocalDate;

final class LancamentosFornecedorFixture {

    static final Usuario USUARIO = new Usuario("Teste", "teste@lab.com", "hash");

    private LancamentosFornecedorFixture() {
    }

    static LancamentoFornecedor compra(long id, String valor, LocalDate data) {
        return lancamento(id, Natureza.DEBITO, Categoria.COMPRA, valor, data);
    }

    static LancamentoFornecedor pagamento(long id, String valor, LocalDate data) {
        return lancamento(id, Natureza.CREDITO, Categoria.PAGAMENTO, valor, data);
    }

    static LancamentoFornecedor estorno(long id, LancamentoFornecedor original, LocalDate data) {
        Natureza oposta = original.getNatureza() == Natureza.DEBITO ? Natureza.CREDITO : Natureza.DEBITO;
        LancamentoFornecedor estorno = lancamento(id, oposta, Categoria.ESTORNO, original.getValor().toPlainString(), data);
        estorno.setEstornoDe(original);
        return estorno;
    }

    static LancamentoFornecedor lancamento(long id, Natureza natureza, Categoria categoria, String valor, LocalDate data) {
        LancamentoFornecedor l = new LancamentoFornecedor(USUARIO);
        l.setId(id);
        l.setNatureza(natureza);
        l.setCategoria(categoria);
        l.setValor(new BigDecimal(valor));
        l.setDataCompetencia(data);
        return l;
    }
}
