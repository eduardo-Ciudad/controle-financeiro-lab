package com.eduardo.financialcontrol.fornecedor;

import com.eduardo.financialcontrol.fornecedor.dto.ContagemFornecedores;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;

public final class CatalogoFornecedores {

    private static final Comparator<FornecedorComSaldo> ORDEM = Comparator
            .comparing((FornecedorComSaldo f) -> f.devendo() ? 0 : 1)
            .thenComparing(f -> f.devendo() ? f.saldo().negate() : BigDecimal.ZERO)
            .thenComparing(f -> normalizar(f.nome()));

    private CatalogoFornecedores() {
    }

    public static List<FornecedorComSaldo> filtrar(List<FornecedorComSaldo> fornecedores, String filtro, String busca) {
        Predicate<FornecedorComSaldo> porFiltro = filtroPor(filtro);
        String termo = normalizar(busca);
        String digitos = soDigitos(busca);
        return fornecedores.stream()
                .filter(porFiltro)
                .filter(f -> termo.isEmpty() || contem(f, termo, digitos))
                .sorted(ORDEM)
                .toList();
    }

    public static ContagemFornecedores contagem(List<FornecedorComSaldo> fornecedores) {
        List<FornecedorComSaldo> ativos = ativos(fornecedores);
        long devendo = ativos.stream().filter(FornecedorComSaldo::devendo).count();
        return new ContagemFornecedores(ativos.size(), devendo, ativos.size() - devendo,
                fornecedores.size() - ativos.size());
    }

    public static BigDecimal totalDevido(List<FornecedorComSaldo> fornecedores) {
        return ativos(fornecedores).stream()
                .filter(FornecedorComSaldo::devendo)
                .map(FornecedorComSaldo::saldo)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    public static Optional<FornecedorComSaldo> maiorDivida(List<FornecedorComSaldo> fornecedores) {
        return ativos(fornecedores).stream()
                .filter(FornecedorComSaldo::devendo)
                .max(Comparator.comparing(FornecedorComSaldo::saldo));
    }

    private static Predicate<FornecedorComSaldo> filtroPor(String filtro) {
        String valor = filtro == null || filtro.isBlank() ? "TODOS" : filtro.trim().toUpperCase(Locale.ROOT);
        return switch (valor) {
            case "TODOS" -> FornecedorComSaldo::ativo;
            case "DEVENDO" -> f -> f.ativo() && f.devendo();
            case "EM_DIA" -> f -> f.ativo() && !f.devendo();
            case "INATIVOS" -> f -> !f.ativo();
            default -> throw new RegraDeNegocioException("Filtro de fornecedores inválido: " + filtro);
        };
    }

    private static boolean contem(FornecedorComSaldo f, String termo, String digitos) {
        if (normalizar(f.nome()).contains(termo) || normalizar(f.email()).contains(termo)) {
            return true;
        }
        return digitos.length() >= 3
                && (soDigitos(f.telefone()).contains(digitos) || soDigitos(f.documento()).contains(digitos));
    }

    private static List<FornecedorComSaldo> ativos(List<FornecedorComSaldo> fornecedores) {
        return fornecedores.stream().filter(FornecedorComSaldo::ativo).toList();
    }

    private static String soDigitos(String texto) {
        return texto == null ? "" : texto.replaceAll("\\D", "");
    }

    private static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String semAcento = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcento.toLowerCase(Locale.ROOT);
    }
}
