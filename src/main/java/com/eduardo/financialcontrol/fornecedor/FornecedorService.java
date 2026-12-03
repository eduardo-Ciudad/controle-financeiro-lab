package com.eduardo.financialcontrol.fornecedor;

import com.eduardo.financialcontrol.estoque.MovimentacaoEstoqueRepository;
import com.eduardo.financialcontrol.fornecedor.dto.FornecedorDetalheResponse;
import com.eduardo.financialcontrol.fornecedor.dto.FornecedorResumoResponse;
import com.eduardo.financialcontrol.fornecedor.dto.FornecedoresResumoResponse;
import com.eduardo.financialcontrol.fornecedor.dto.IndicadoresFornecedores;
import com.eduardo.financialcontrol.fornecedor.dto.FornecedorRequest;
import com.eduardo.financialcontrol.fornecedor.dto.FornecedorResponse;
import com.eduardo.financialcontrol.security.UsuarioAutenticadoService;
import com.eduardo.financialcontrol.shared.exception.RecursoNaoEncontradoException;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class FornecedorService {

    private final FornecedorRepository fornecedorRepository;
    private final LancamentoFornecedorRepository lancamentoFornecedorRepository;
    private final UsuarioAutenticadoService usuarioAutenticadoService;
    private final MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;

    private static final ZoneId FUSO_PADRAO = ZoneId.of("America/Sao_Paulo");

    @Transactional
    public FornecedorResponse criar(FornecedorRequest request) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        validarDocumentoUnico(request.documento(), null, usuarioId);
        Fornecedor fornecedor = new Fornecedor(usuarioAutenticadoService.getUsuario());
        mapear(request, fornecedor);
        return FornecedorResponse.de(fornecedorRepository.save(fornecedor));
    }
    @Transactional(readOnly = true)
    public Page<FornecedorResponse> listar(String nome, Pageable pageable) {

        Long usuarioId = usuarioAutenticadoService.getUsuarioId();

        Page<Fornecedor> page;

        if (nome != null && !nome.isBlank()) {
            page = fornecedorRepository.buscarAtivosPorNome(nome, usuarioId, pageable);
        } else {
            page = fornecedorRepository.findByAtivoTrueAndUsuarioId(usuarioId, pageable);
        }

        return page.map(FornecedorResponse::de);
    }

    @Transactional(readOnly = true)
    public FornecedorResponse buscarPorId(Long id) {
        return FornecedorResponse.de(encontrarOuLancar(id));
    }

    @Transactional
    public FornecedorResponse atualizar(Long id, FornecedorRequest request) {
        Fornecedor fornecedor = encontrarOuLancar(id);
        validarDocumentoUnico(request.documento(), id, usuarioAutenticadoService.getUsuarioId());
        mapear(request, fornecedor);
        return FornecedorResponse.de(fornecedorRepository.save(fornecedor));
    }

    @Transactional
    public void inativar(Long id) {
        Fornecedor fornecedor = encontrarOuLancar(id);
        fornecedor.setAtivo(false);
        fornecedorRepository.save(fornecedor);
    }

    @Transactional(readOnly = true)
    public FornecedoresResumoResponse resumo(String filtro, String busca, Pageable pageable) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        List<FornecedorComSaldo> fornecedores = fornecedorRepository.buscarComSaldo(usuarioId).stream()
                .map(FornecedorComSaldo::de)
                .toList();
        List<FornecedorComSaldo> filtrados = CatalogoFornecedores.filtrar(fornecedores, filtro, busca);
        return new FornecedoresResumoResponse(
                indicadores(usuarioId, fornecedores),
                CatalogoFornecedores.contagem(fornecedores),
                paginar(filtrados, pageable)
        );
    }

    @Transactional(readOnly = true)
    public FornecedorDetalheResponse detalhe(Long id) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        Fornecedor fornecedor = encontrarIncluindoInativo(id);
        BigDecimal saldo = lancamentoFornecedorRepository.calcularSaldoAPagar(id, usuarioId);
        ResumoFornecedor resumo = ResumoFornecedor.calcular(
                lancamentoFornecedorRepository.findByFornecedorIdAndUsuarioId(id, usuarioId));
        return FornecedorDetalheResponse.de(fornecedor, saldo, resumo);
    }

    @Transactional
    public void reativar(Long id) {
        Fornecedor fornecedor = encontrarIncluindoInativo(id);
        if (!Boolean.TRUE.equals(fornecedor.getAtivo())) {
            fornecedor.setAtivo(true);
            fornecedorRepository.save(fornecedor);
        }
    }

    public Fornecedor encontrarIncluindoInativo(Long id) {
        return fornecedorRepository.findByIdAndUsuarioId(id, usuarioAutenticadoService.getUsuarioId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Fornecedor não encontrado: " + id));
    }

    private IndicadoresFornecedores indicadores(Long usuarioId, List<FornecedorComSaldo> fornecedores) {
        YearMonth mes = YearMonth.now(FUSO_PADRAO);
        LocalDate de = mes.atDay(1);
        LocalDate ate = mes.atEndOfMonth();
        TotaisFornecedorMes totais = TotaisFornecedorMes.calcular(
                lancamentoFornecedorRepository.buscarDoPeriodo(usuarioId, de, ate));
        BigDecimal itens = movimentacaoEstoqueRepository.itensCompradosNoPeriodo(usuarioId, de, ate);
        Optional<FornecedorComSaldo> maior = CatalogoFornecedores.maiorDivida(fornecedores);
        return new IndicadoresFornecedores(
                CatalogoFornecedores.totalDevido(fornecedores),
                CatalogoFornecedores.contagem(fornecedores).devendo(),
                maior.map(FornecedorComSaldo::nome).orElse(null),
                maior.map(FornecedorComSaldo::saldo).orElse(null),
                mes.toString(),
                totais.comprado(),
                totais.compras(),
                itens == null ? BigDecimal.ZERO : itens,
                totais.pago(),
                totais.pagamentos()
        );
    }

    private Page<FornecedorResumoResponse> paginar(List<FornecedorComSaldo> fornecedores, Pageable pageable) {
        if (pageable.isUnpaged()) {
            return new PageImpl<>(fornecedores.stream().map(FornecedorResumoResponse::de).toList());
        }
        int inicio = (int) Math.min(pageable.getOffset(), fornecedores.size());
        int fim = Math.min(inicio + pageable.getPageSize(), fornecedores.size());
        List<FornecedorResumoResponse> conteudo = fornecedores.subList(inicio, fim).stream()
                .map(FornecedorResumoResponse::de)
                .toList();
        return new PageImpl<>(conteudo, pageable, fornecedores.size());
    }

    public Fornecedor encontrarOuLancar(Long id) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        return fornecedorRepository.findByIdAndUsuarioId(id, usuarioId)
                .filter(f -> Boolean.TRUE.equals(f.getAtivo()))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Fornecedor não encontrado: " + id));
    }

    private void validarDocumentoUnico(String documento, Long idAtual, Long usuarioId) {
        if (documento == null || documento.isBlank()) return;
        fornecedorRepository.findByDocumentoAndUsuarioId(documento, usuarioId)
                .filter(f -> !f.getId().equals(idAtual))
                .ifPresent(f -> {
                    throw new RegraDeNegocioException("Documento já cadastrado para outro fornecedor.");
                });
    }

    private void mapear(FornecedorRequest request, Fornecedor fornecedor) {
        fornecedor.setNome(request.nome());
        fornecedor.setDocumento(request.documento());
        fornecedor.setTelefone(request.telefone());
        fornecedor.setEmail(request.email());
        fornecedor.setObservacao(request.observacao());
    }
}
