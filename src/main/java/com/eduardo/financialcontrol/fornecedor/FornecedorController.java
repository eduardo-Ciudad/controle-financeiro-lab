package com.eduardo.financialcontrol.fornecedor;

import com.eduardo.financialcontrol.fornecedor.dto.FornecedorDetalheResponse;
import com.eduardo.financialcontrol.fornecedor.dto.FornecedorRequest;
import com.eduardo.financialcontrol.fornecedor.dto.FornecedorResponse;
import com.eduardo.financialcontrol.fornecedor.dto.FornecedoresResumoResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/fornecedores")
@RequiredArgsConstructor
public class FornecedorController {

    private final FornecedorService fornecedorService;

    @PostMapping
    public ResponseEntity<FornecedorResponse> criar(@Valid @RequestBody FornecedorRequest request) {
        FornecedorResponse response = fornecedorService.criar(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    public Page<FornecedorResponse> listar(
            @RequestParam(required = false) String nome,
            Pageable pageable) {
        return fornecedorService.listar(nome, pageable);
    }

    @GetMapping("/resumo")
    public FornecedoresResumoResponse resumo(
            @RequestParam(required = false) String filtro,
            @RequestParam(required = false) String busca,
            Pageable pageable) {
        return fornecedorService.resumo(filtro, busca, pageable);
    }

    @GetMapping("/{id}/resumo")
    public FornecedorDetalheResponse detalhe(@PathVariable Long id) {
        return fornecedorService.detalhe(id);
    }

    @PostMapping("/{id}/reativar")
    public ResponseEntity<Void> reativar(@PathVariable Long id) {
        fornecedorService.reativar(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    public FornecedorResponse buscar(@PathVariable Long id) {
        return fornecedorService.buscarPorId(id);
    }

    @PutMapping("/{id}")
    public FornecedorResponse atualizar(@PathVariable Long id, @Valid @RequestBody FornecedorRequest request) {
        return fornecedorService.atualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> inativar(@PathVariable Long id) {
        fornecedorService.inativar(id);
        return ResponseEntity.noContent().build();
    }
}
