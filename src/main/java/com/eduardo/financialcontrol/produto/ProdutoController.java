package com.eduardo.financialcontrol.produto;

import com.eduardo.financialcontrol.produto.dto.ProdutoDetalheResponse;
import com.eduardo.financialcontrol.produto.dto.ProdutoRequest;
import com.eduardo.financialcontrol.produto.dto.ProdutoResponse;
import com.eduardo.financialcontrol.produto.dto.ProdutosResumoResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/produtos")
@RequiredArgsConstructor
public class ProdutoController {

    private final ProdutoService produtoService;

    @PostMapping
    public ResponseEntity<ProdutoResponse> criar(@Valid @RequestBody ProdutoRequest request) {
        ProdutoResponse response = produtoService.criar(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping
    public Page<ProdutoResponse> listar(
            @RequestParam(required = false) String nome,
            Pageable pageable) {
        return produtoService.listar(nome, pageable);
    }

    @GetMapping("/resumo")
    public ProdutosResumoResponse resumo(
            @RequestParam(required = false) String filtro,
            @RequestParam(required = false) String busca,
            Pageable pageable) {
        return produtoService.resumo(filtro, busca, pageable);
    }

    @GetMapping("/{id}/resumo")
    public ProdutoDetalheResponse detalhe(@PathVariable Long id) {
        return produtoService.detalhe(id);
    }

    @PostMapping("/{id}/reativar")
    public ResponseEntity<Void> reativar(@PathVariable Long id) {
        produtoService.reativar(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    public ProdutoResponse buscar(@PathVariable Long id) {
        return produtoService.buscarPorId(id);
    }

    @PutMapping("/{id}")
    public ProdutoResponse atualizar(@PathVariable Long id, @Valid @RequestBody ProdutoRequest request) {
        return produtoService.atualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> inativar(@PathVariable Long id) {
        produtoService.inativar(id);
        return ResponseEntity.noContent().build();
    }
}
