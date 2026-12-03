package com.eduardo.financialcontrol.pessoal;

import com.eduardo.financialcontrol.pessoal.dto.ContaPessoalResponse;
import com.eduardo.financialcontrol.pessoal.dto.ContagemContas;
import com.eduardo.financialcontrol.pessoal.dto.IndicadoresContas;
import com.eduardo.financialcontrol.pessoal.dto.PainelContasResponse;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public final class PainelContas {

    private static final int DIAS_PROXIMOS = 7;
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd");
    private static final Comparator<ContaPessoal> POR_VENCIMENTO = Comparator
            .comparing(ContaPessoal::getDataVencimento)
            .thenComparing(ContaPessoal::getId, Comparator.nullsLast(Comparator.naturalOrder()));
    private static final Comparator<ContaPessoal> PAGAMENTO_RECENTE = Comparator
            .comparing(ContaPessoal::getDataPagamento, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(ContaPessoal::getId, Comparator.nullsLast(Comparator.reverseOrder()));

    private PainelContas() {
    }

    public static PainelContasResponse montar(List<ContaPessoal> contas, YearMonth mes, LocalDate hoje,
                                              String filtro, String busca) {
        String filtroValido = filtro(filtro);
        List<ContaPessoal> vencidas = contas.stream()
                .filter(c -> c.getStatus() == StatusConta.PENDENTE && c.getDataVencimento().isBefore(hoje))
                .sorted(POR_VENCIMENTO).toList();
        List<ContaPessoal> aPagar = contas.stream()
                .filter(c -> c.getStatus() == StatusConta.PENDENTE && !c.getDataVencimento().isBefore(hoje))
                .filter(c -> YearMonth.from(c.getDataVencimento()).equals(mes))
                .sorted(POR_VENCIMENTO).toList();
        List<ContaPessoal> pagas = contas.stream()
                .filter(c -> c.getStatus() == StatusConta.PAGA && c.getDataPagamento() != null)
                .filter(c -> YearMonth.from(c.getDataPagamento()).equals(mes))
                .sorted(PAGAMENTO_RECENTE).toList();
        List<ContaPessoal> proximos = contas.stream()
                .filter(c -> c.getStatus() == StatusConta.PENDENTE)
                .filter(c -> !c.getDataVencimento().isBefore(hoje)
                        && c.getDataVencimento().isBefore(hoje.plusDays(DIAS_PROXIMOS)))
                .sorted(POR_VENCIMENTO).toList();

        IndicadoresContas indicadores = new IndicadoresContas(
                somar(vencidas, ContaPessoal::getValor), vencidas.size(),
                somar(aPagar, ContaPessoal::getValor), aPagar.size(),
                somar(proximos, ContaPessoal::getValor), proximos.size(), resumir(proximos),
                somar(pagas, PainelContas::valorEfetivo), pagas.size());
        ContagemContas contagem = new ContagemContas(
                vencidas.size() + aPagar.size() + pagas.size(), aPagar.size(), vencidas.size(), pagas.size());

        String termo = normalizar(busca);
        Predicate<ContaPessoal> buscaOk = c -> termo.isEmpty() || normalizar(c.getDescricao()).contains(termo);
        return new PainelContasResponse(
                mes.toString(), indicadores, contagem,
                grupo(vencidas, filtroValido, "VENCIDAS", buscaOk, hoje),
                grupo(aPagar, filtroValido, "A_PAGAR", buscaOk, hoje),
                grupo(pagas, filtroValido, "PAGAS", buscaOk, hoje));
    }

    public static BigDecimal valorEfetivo(ContaPessoal conta) {
        return conta.getValorPago() != null ? conta.getValorPago() : conta.getValor();
    }

    static String filtro(String filtro) {
        String valor = filtro == null || filtro.isBlank() ? "TODAS" : filtro.trim().toUpperCase(Locale.ROOT);
        if (!List.of("TODAS", "A_PAGAR", "VENCIDAS", "PAGAS").contains(valor)) {
            throw new RegraDeNegocioException("Filtro de contas inválido: " + filtro);
        }
        return valor;
    }

    private static List<ContaPessoalResponse> grupo(List<ContaPessoal> contas, String filtro, String nome,
                                                    Predicate<ContaPessoal> busca, LocalDate hoje) {
        if (!filtro.equals("TODAS") && !filtro.equals(nome)) {
            return List.of();
        }
        return contas.stream().filter(busca).map(c -> ContaPessoalResponse.de(c, hoje)).toList();
    }

    private static String resumir(List<ContaPessoal> contas) {
        return contas.stream()
                .limit(2)
                .map(c -> c.getDescricao() + " dia " + DIA.format(c.getDataVencimento()))
                .collect(Collectors.joining(" · "));
    }

    private static BigDecimal somar(List<ContaPessoal> contas, java.util.function.Function<ContaPessoal, BigDecimal> valor) {
        return contas.stream().map(valor).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    private static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String semAcento = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcento.toLowerCase(Locale.ROOT);
    }
}
