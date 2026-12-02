package com.eduardo.financialcontrol.produto;

import com.eduardo.financialcontrol.estoque.SituacaoEstoque;
import com.eduardo.financialcontrol.produto.dto.ContagemProdutos;
import com.eduardo.financialcontrol.produto.dto.IndicadoresEstoque;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CatalogoEstoqueTest {

    private final ProdutoComEstoque paleta = produto(1L, "Paleta de Sombras", "45.00", "89.90", "5", true, "0");
    private final ProdutoComEstoque base = produto(2L, "Base Líquida", "29.00", "59.90", "5", true, "2");
    private final ProdutoComEstoque argan = produto(3L, "Óleo de Argan", null, "49.90", "5", true, "15");
    private final ProdutoComEstoque kit = produto(4L, "Kit Hidratação", "38.00", "69.90", "10", true, "24");
    private final ProdutoComEstoque antigo = produto(5L, "Batom antigo", "10.00", "20.00", null, false, "3");
    private final List<ProdutoComEstoque> catalogo = List.of(kit, argan, antigo, base, paleta);

    @Test
    void indicadores_somamSoAtivosComEstoquePositivo() {
        IndicadoresEstoque ind = CatalogoEstoque.indicadores(catalogo);

        assertThat(ind.valorCusto()).isEqualByComparingTo("970.00");
        assertThat(ind.valorVenda()).isEqualByComparingTo("2545.90");
    }

    @Test
    void indicadores_lucroPotencialDeixaDeForaProdutoSemCusto() {
        IndicadoresEstoque ind = CatalogoEstoque.indicadores(catalogo);

        assertThat(ind.lucroPotencial()).isEqualByComparingTo("827.40");
        assertThat(ind.produtosSemCusto()).isEqualTo(1);
    }

    @Test
    void indicadores_contamSemEstoqueEBaixo() {
        IndicadoresEstoque ind = CatalogoEstoque.indicadores(catalogo);

        assertThat(ind.semEstoque()).isEqualTo(1);
        assertThat(ind.estoqueBaixo()).isEqualTo(1);
    }

    @Test
    void indicadores_catalogoVazio_zerado() {
        IndicadoresEstoque ind = CatalogoEstoque.indicadores(List.of());

        assertThat(ind.valorCusto()).isEqualByComparingTo("0");
        assertThat(ind.lucroPotencial()).isEqualByComparingTo("0");
    }

    @Test
    void contagem_dasPilulas() {
        ContagemProdutos contagem = CatalogoEstoque.contagem(catalogo);

        assertThat(contagem.todos()).isEqualTo(4);
        assertThat(contagem.repor()).isEqualTo(2);
        assertThat(contagem.semCusto()).isEqualTo(1);
        assertThat(contagem.inativos()).isEqualTo(1);
    }

    @Test
    void filtrar_todos_ordenaReposicaoPrimeiroEDeixaInativosDeFora() {
        assertThat(CatalogoEstoque.filtrar(catalogo, null, null)).extracting(ProdutoComEstoque::nome)
                .containsExactly("Paleta de Sombras", "Base Líquida", "Kit Hidratação", "Óleo de Argan");
    }

    @Test
    void filtrar_repor() {
        assertThat(CatalogoEstoque.filtrar(catalogo, "repor", null)).containsExactly(paleta, base);
    }

    @Test
    void filtrar_semCusto() {
        assertThat(CatalogoEstoque.filtrar(catalogo, "SEM_CUSTO", null)).containsExactly(argan);
    }

    @Test
    void filtrar_inativos() {
        assertThat(CatalogoEstoque.filtrar(catalogo, "INATIVOS", null)).containsExactly(antigo);
    }

    @Test
    void filtrar_buscaSemAcentoEMaiusculas() {
        assertThat(CatalogoEstoque.filtrar(catalogo, "TODOS", "  HIDRATACAO ")).containsExactly(kit);
        assertThat(CatalogoEstoque.filtrar(catalogo, "TODOS", "oleo")).containsExactly(argan);
    }

    @Test
    void filtrar_invalido_lancaExcecao() {
        assertThatThrownBy(() -> CatalogoEstoque.filtrar(catalogo, "VENCIDOS", null))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void produto_margemELucroPorUnidade() {
        assertThat(kit.lucroPorUnidade()).isEqualByComparingTo("31.90");
        assertThat(kit.margemLucro()).isEqualByComparingTo("45.64");
        assertThat(argan.margemLucro()).isNull();
    }

    @Test
    void produto_valorParado() {
        assertThat(kit.valorCusto()).isEqualByComparingTo("912.00");
        assertThat(argan.valorCusto()).isNull();
        assertThat(paleta.valorVenda()).isEqualByComparingTo("0.00");
        assertThat(argan.lucroPotencial()).isNull();
    }

    @Test
    void produto_situacaoUsaOMinimo() {
        assertThat(base.situacao()).isEqualTo(SituacaoEstoque.BAIXO);
        assertThat(kit.situacao()).isEqualTo(SituacaoEstoque.OK);
    }

    @Test
    void produto_quantidadeNulaViraZero() {
        ProdutoComEstoque semMovimento = new ProdutoComEstoque(9L, "Novo", null, null, BigDecimal.TEN, null, true, null);

        assertThat(semMovimento.quantidade()).isEqualByComparingTo("0");
        assertThat(semMovimento.situacao()).isEqualTo(SituacaoEstoque.SEM_ESTOQUE);
    }

    private static ProdutoComEstoque produto(Long id, String nome, String custo, String venda, String minimo,
                                             boolean ativo, String quantidade) {
        return new ProdutoComEstoque(id, nome, null,
                custo == null ? null : new BigDecimal(custo),
                new BigDecimal(venda),
                minimo == null ? null : new BigDecimal(minimo),
                ativo,
                new BigDecimal(quantidade));
    }
}
