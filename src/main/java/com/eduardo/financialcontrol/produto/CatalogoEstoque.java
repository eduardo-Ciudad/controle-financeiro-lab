package com.eduardo.financialcontrol.produto;

import com.eduardo.financialcontrol.estoque.SituacaoEstoque;
import com.eduardo.financialcontrol.produto.dto.ContagemProdutos;
import com.eduardo.financialcontrol.produto.dto.IndicadoresEstoque;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

public final class CatalogoEstoque {

    private static final Comparator<ProdutoComEstoque> ORDEM = Comparator
            .comparingInt((ProdutoComEstoque p) -> p.situacao().ordinal())
            .thenComparing(p -> normalizar(p.nome()));

    private CatalogoEstoque() {
    }

    public static IndicadoresEstoque indicadores(List<ProdutoComEstoque> produtos) {
        List<ProdutoComEstoque> ativos = ativos(produtos);
        return new IndicadoresEstoque(
                somar(ativos, ProdutoComEstoque::valorCusto),
                somar(ativos, ProdutoComEstoque::valorVenda),
                somar(ativos, ProdutoComEstoque::lucroPotencial),
                contar(ativos, ProdutoComEstoque::semCusto),
                contar(ativos, p -> p.situacao() == SituacaoEstoque.SEM_ESTOQUE),
                contar(ativos, p -> p.situacao() == SituacaoEstoque.BAIXO)
        );
    }

    public static ContagemProdutos contagem(List<ProdutoComEstoque> produtos) {
        List<ProdutoComEstoque> ativos = ativos(produtos);
        return new ContagemProdutos(
                ativos.size(),
                contar(ativos, p -> p.situacao().precisaRepor()),
                contar(ativos, ProdutoComEstoque::semCusto),
                produtos.size() - ativos.size()
        );
    }

    public static List<ProdutoComEstoque> filtrar(List<ProdutoComEstoque> produtos, String filtro, String busca) {
        Predicate<ProdutoComEstoque> porFiltro = filtroPor(filtro);
        String termo = normalizar(busca);
        return produtos.stream()
                .filter(porFiltro)
                .filter(p -> termo.isEmpty() || normalizar(p.nome()).contains(termo))
                .sorted(ORDEM)
                .toList();
    }

    private static Predicate<ProdutoComEstoque> filtroPor(String filtro) {
        String valor = filtro == null || filtro.isBlank() ? "TODOS" : filtro.trim().toUpperCase(Locale.ROOT);
        return switch (valor) {
            case "TODOS" -> ProdutoComEstoque::ativo;
            case "REPOR" -> p -> p.ativo() && p.situacao().precisaRepor();
            case "SEM_CUSTO" -> p -> p.ativo() && p.semCusto();
            case "INATIVOS" -> p -> !p.ativo();
            default -> throw new RegraDeNegocioException("Filtro de produtos inválido: " + filtro);
        };
    }

    private static List<ProdutoComEstoque> ativos(List<ProdutoComEstoque> produtos) {
        return produtos.stream().filter(ProdutoComEstoque::ativo).toList();
    }

    private static BigDecimal somar(List<ProdutoComEstoque> produtos, Function<ProdutoComEstoque, BigDecimal> valor) {
        return produtos.stream()
                .map(valor)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    private static long contar(List<ProdutoComEstoque> produtos, Predicate<ProdutoComEstoque> condicao) {
        return produtos.stream().filter(condicao).count();
    }

    private static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String semAcento = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcento.toLowerCase(Locale.ROOT);
    }
}
