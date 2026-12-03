package com.eduardo.financialcontrol.pessoal;

import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

public final class Recorrencia {

    public static final int MIN_PARCELAS = 2;
    public static final int MAX_PARCELAS = 48;
    public static final int MESES_A_FRENTE = 12;

    private Recorrencia() {
    }

    public static List<BigDecimal> valoresDasParcelas(BigDecimal total, int quantidade) {
        validarQuantidade(quantidade);
        BigDecimal parcela = total.divide(BigDecimal.valueOf(quantidade), 2, RoundingMode.HALF_UP);
        BigDecimal ultima = total.subtract(parcela.multiply(BigDecimal.valueOf(quantidade - 1)));
        List<BigDecimal> valores = new ArrayList<>();
        for (int i = 1; i <= quantidade; i++) {
            valores.add(i == quantidade ? ultima : parcela);
        }
        return valores;
    }

    public static List<LocalDate> datas(LocalDate primeiro, int quantidade) {
        int dia = primeiro.getDayOfMonth();
        YearMonth inicio = YearMonth.from(primeiro);
        List<LocalDate> datas = new ArrayList<>();
        for (int i = 0; i < quantidade; i++) {
            datas.add(dataNoMes(inicio.plusMonths(i), dia));
        }
        return datas;
    }

    public static List<LocalDate> datasAte(LocalDate primeiro, YearMonth ate) {
        int quantidade = (int) Math.max(1, mesesEntre(YearMonth.from(primeiro), ate) + 1);
        return datas(primeiro, quantidade);
    }

    public static List<LocalDate> proximasDatas(LocalDate ultima, int dia, YearMonth ate) {
        List<LocalDate> datas = new ArrayList<>();
        for (YearMonth mes = YearMonth.from(ultima).plusMonths(1); !mes.isAfter(ate); mes = mes.plusMonths(1)) {
            datas.add(dataNoMes(mes, dia));
        }
        return datas;
    }

    public static LocalDate dataNoMes(YearMonth mes, int dia) {
        return mes.atDay(Math.min(dia, mes.lengthOfMonth()));
    }

    public static YearMonth horizonte(LocalDate hoje) {
        return YearMonth.from(hoje).plusMonths(MESES_A_FRENTE - 1L);
    }

    private static long mesesEntre(YearMonth de, YearMonth ate) {
        return java.time.temporal.ChronoUnit.MONTHS.between(de, ate);
    }

    private static void validarQuantidade(int quantidade) {
        if (quantidade < MIN_PARCELAS || quantidade > MAX_PARCELAS) {
            throw new RegraDeNegocioException("Informe de " + MIN_PARCELAS + " a " + MAX_PARCELAS + " parcelas.");
        }
    }
}
