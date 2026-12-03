package com.eduardo.financialcontrol.fornecedor;

import com.eduardo.financialcontrol.fornecedor.dto.ContagemFornecedores;
import com.eduardo.financialcontrol.saldo.SituacaoSaldo;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CatalogoFornecedoresTest {

    private final FornecedorComSaldo atacado = fornecedor(1L, "Atacado Rio Preto", "12.345.678/0001-90", "(17) 3222-4410", true, "1284.00");
    private final FornecedorComSaldo beleza = fornecedor(2L, "Distribuidora Beleza Sul", null, "(11) 98811-2030", true, "648.50");
    private final FornecedorComSaldo perfumaria = fornecedor(3L, "Perfumaria Central", null, null, true, "0");
    private final FornecedorComSaldo embalagens = fornecedor(4L, "Embalagens Noroeste", null, "(17) 99702-1188", true, "-40.00");
    private final FornecedorComSaldo antigo = fornecedor(5L, "Cosméticos Vale", null, null, false, "300.00");
    private final List<FornecedorComSaldo> todos = List.of(perfumaria, embalagens, antigo, beleza, atacado);

    @Test
    void todos_ordenaQuemVoceDevePrimeiroPeloMaiorValorEDepoisPorNome() {
        assertThat(CatalogoFornecedores.filtrar(todos, null, null)).extracting(FornecedorComSaldo::nome)
                .containsExactly("Atacado Rio Preto", "Distribuidora Beleza Sul", "Embalagens Noroeste", "Perfumaria Central");
    }

    @Test
    void devendo_soComSaldoPositivoEAtivos() {
        assertThat(CatalogoFornecedores.filtrar(todos, "devendo", null)).containsExactly(atacado, beleza);
    }

    @Test
    void emDia_incluiCreditoEZerado() {
        assertThat(CatalogoFornecedores.filtrar(todos, "EM_DIA", null)).containsExactly(embalagens, perfumaria);
    }

    @Test
    void inativos() {
        assertThat(CatalogoFornecedores.filtrar(todos, "INATIVOS", null)).containsExactly(antigo);
    }

    @Test
    void filtroInvalido_lancaExcecao() {
        assertThatThrownBy(() -> CatalogoFornecedores.filtrar(todos, "VENCIDOS", null))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void busca_porNomeSemAcento() {
        assertThat(CatalogoFornecedores.filtrar(todos, "INATIVOS", "cosmeticos")).containsExactly(antigo);
    }

    @Test
    void busca_porTelefoneOuCnpjComparandoSoDigitos() {
        assertThat(CatalogoFornecedores.filtrar(todos, null, "3222-4410")).containsExactly(atacado);
        assertThat(CatalogoFornecedores.filtrar(todos, null, "12345678")).containsExactly(atacado);
    }

    @Test
    void busca_poucosDigitosNaoCasaTelefone() {
        assertThat(CatalogoFornecedores.filtrar(todos, null, "17")).isEmpty();
    }

    @Test
    void contagem() {
        ContagemFornecedores contagem = CatalogoFornecedores.contagem(todos);

        assertThat(contagem.todos()).isEqualTo(4);
        assertThat(contagem.devendo()).isEqualTo(2);
        assertThat(contagem.emDia()).isEqualTo(2);
        assertThat(contagem.inativos()).isEqualTo(1);
    }

    @Test
    void totalDevido_somaSoAtivosComSaldoPositivo() {
        assertThat(CatalogoFornecedores.totalDevido(todos)).isEqualByComparingTo("1932.50");
    }

    @Test
    void maiorDivida() {
        assertThat(CatalogoFornecedores.maiorDivida(todos)).contains(atacado);
        assertThat(CatalogoFornecedores.maiorDivida(List.of(perfumaria))).isEmpty();
    }

    @Test
    void situacao() {
        assertThat(atacado.situacao()).isEqualTo(SituacaoSaldo.DEVEDOR);
        assertThat(embalagens.situacao()).isEqualTo(SituacaoSaldo.CREDOR);
        assertThat(perfumaria.situacao()).isEqualTo(SituacaoSaldo.QUITADO);
    }

    private static FornecedorComSaldo fornecedor(Long id, String nome, String documento, String telefone,
                                                 boolean ativo, String saldo) {
        return new FornecedorComSaldo(id, nome, documento, telefone, null, ativo, new BigDecimal(saldo),
                null, null, null, null, null);
    }
}
