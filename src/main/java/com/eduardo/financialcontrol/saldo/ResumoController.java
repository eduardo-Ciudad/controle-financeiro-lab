package com.eduardo.financialcontrol.saldo;

import com.eduardo.financialcontrol.saldo.dto.ResumoMensalResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class ResumoController {

    private final SaldoService saldoService;

    @GetMapping("/lancamentos/resumo-mensal")
    public List<ResumoMensalResponse> resumoMensal(
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth de,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth ate
    ) {
        return saldoService.resumoMensal(de, ate);
    }
}
