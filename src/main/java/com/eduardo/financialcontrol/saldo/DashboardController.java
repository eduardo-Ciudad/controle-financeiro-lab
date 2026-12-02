package com.eduardo.financialcontrol.saldo;

import com.eduardo.financialcontrol.saldo.dto.ResumoDashboard;
import com.eduardo.financialcontrol.saldo.dto.ResumoDiario;
import com.eduardo.financialcontrol.saldo.dto.ResumoMesResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private static final ZoneId FUSO_PADRAO = ZoneId.of("America/Sao_Paulo");

    private final SaldoService saldoService;

    @GetMapping
    public ResumoDashboard dashboard() {
        return saldoService.dashboard();
    }

    @GetMapping("/resumo-diario")
    public ResumoDiario resumoDiario(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data
    ) {
        if (data == null) {
            data = LocalDate.now();
        }
        return saldoService.resumoDiario(data);
    }

    @GetMapping("/resumo-mes")
    public ResumoMesResponse resumoMes(
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes
    ) {
        return saldoService.resumoMes(mes != null ? mes : YearMonth.now(FUSO_PADRAO));
    }
}
