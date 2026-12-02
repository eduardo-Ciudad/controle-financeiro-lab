package com.eduardo.financialcontrol.lancamento;

import com.eduardo.financialcontrol.lancamento.dto.TotaisVendas;
import com.eduardo.financialcontrol.lancamento.dto.VendaResumo;
import com.eduardo.financialcontrol.lancamento.dto.VendasDoMesResponse;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

public final class ResumoDeVendas {

    private ResumoDeVendas() {
    }

    public static VendasDoMesResponse montar(String mes, List<VendaResumo> vendas, String tipo, String busca) {
        Predicate<VendaResumo> filtroTipo = filtroPorTipo(tipo);
        String termo = normalizar(busca);

        List<VendaResumo> filtradas = vendas.stream()
                .filter(filtroTipo)
                .filter(venda -> termo.isEmpty() || contem(venda, termo))
                .toList();

        return new VendasDoMesResponse(mes, totais(vendas), filtradas);
    }

    public static boolean ehFiado(FormaPagamento forma) {
        return forma == null || forma == FormaPagamento.FIADO;
    }

    private static TotaisVendas totais(List<VendaResumo> vendas) {
        List<VendaResumo> validas = vendas.stream().filter(venda -> !venda.estornada()).toList();
        BigDecimal vendido = somar(validas, venda -> true);
        BigDecimal pagoNaHora = somar(validas, venda -> !ehFiado(venda.formaPagamento()));
        BigDecimal fiado = somar(validas, venda -> ehFiado(venda.formaPagamento()));
        long quantidade = validas.size();
        BigDecimal ticketMedio = quantidade == 0
                ? BigDecimal.ZERO.setScale(2)
                : vendido.divide(BigDecimal.valueOf(quantidade), 2, RoundingMode.HALF_UP);
        return new TotaisVendas(vendido, pagoNaHora, fiado, quantidade, ticketMedio, vendas.size() - quantidade);
    }

    private static BigDecimal somar(List<VendaResumo> vendas, Predicate<VendaResumo> filtro) {
        return vendas.stream()
                .filter(filtro)
                .map(VendaResumo::valor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static Predicate<VendaResumo> filtroPorTipo(String tipo) {
        String valor = tipo == null || tipo.isBlank() ? "TODAS" : tipo.trim().toUpperCase(Locale.ROOT);
        return switch (valor) {
            case "TODAS" -> venda -> true;
            case "PAGAS" -> venda -> !ehFiado(venda.formaPagamento());
            case "FIADO" -> venda -> ehFiado(venda.formaPagamento());
            default -> throw new RegraDeNegocioException("Tipo de venda inválido: " + tipo);
        };
    }

    private static boolean contem(VendaResumo venda, String termo) {
        if (normalizar(venda.clienteNome()).contains(termo)) {
            return true;
        }
        return venda.itens() != null && venda.itens().stream()
                .anyMatch(item -> normalizar(item.nomeProduto()).contains(termo));
    }

    private static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String semAcento = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcento.toLowerCase(Locale.ROOT);
    }
}
