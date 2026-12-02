package com.eduardo.financialcontrol.cliente;

import com.eduardo.financialcontrol.cliente.dto.ClienteRequest;
import com.eduardo.financialcontrol.cliente.dto.ClienteResponse;
import com.eduardo.financialcontrol.cliente.dto.ClienteResumoResponse;
import com.eduardo.financialcontrol.cliente.dto.ContagemClientesResponse;
import com.eduardo.financialcontrol.lancamento.Categoria;
import com.eduardo.financialcontrol.lancamento.FormaPagamento;
import com.eduardo.financialcontrol.lancamento.LancamentoRepository;
import com.eduardo.financialcontrol.saldo.SituacaoSaldo;
import com.eduardo.financialcontrol.security.UsuarioAutenticadoService;
import com.eduardo.financialcontrol.shared.exception.RecursoNaoEncontradoException;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ClienteService {

    private static final Set<String> SITUACOES = Set.of("TODOS", "DEVENDO", "CREDITO", "INATIVOS");
    private static final String NOME_BALCAO = "Consumidor balcão";

    private final ClienteRepository clienteRepository;
    private final LancamentoRepository lancamentoRepository;
    private final UsuarioAutenticadoService usuarioAutenticadoService;

    @Transactional
    public ClienteResponse criar(ClienteRequest request) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        validarDocumentoUnico(request.documento(), null, usuarioId);
        Cliente cliente = new Cliente(usuarioAutenticadoService.getUsuario());
        mapear(request, cliente);
        return ClienteResponse.de(clienteRepository.save(cliente));
    }

    @Transactional(readOnly = true)
    public Page<ClienteResponse> listar(
            String nome,
            Boolean comDivida,
            Pageable pageable) {

        Long usuarioId = usuarioAutenticadoService.getUsuarioId();

        boolean filtrarNome =
                nome != null && !nome.isBlank();

        Page<Cliente> page;

        if (Boolean.TRUE.equals(comDivida)) {

            if (filtrarNome) {
                page = clienteRepository
                        .buscarAtivosComDividaPorNome(nome, usuarioId, pageable);
            } else {
                page = clienteRepository
                        .buscarAtivosComDivida(usuarioId, pageable);
            }

        } else {

            if (filtrarNome) {
                page = clienteRepository
                        .buscarAtivosPorNome(nome, usuarioId, pageable);
            } else {
                page = clienteRepository
                        .findByAtivoTrueAndUsuarioId(usuarioId, pageable);
            }
        }

        return page.map(ClienteResponse::de);
    }

    @Transactional(readOnly = true)
    public Page<ClienteResumoResponse> resumo(String situacao, String busca, Pageable pageable) {
        String filtro = situacao == null || situacao.isBlank() ? "TODOS" : situacao.trim().toUpperCase(Locale.ROOT);
        if (!SITUACOES.contains(filtro)) {
            throw new RegraDeNegocioException("Situação inválida: " + situacao);
        }

        boolean inativos = filtro.equals("INATIVOS");
        String termo = busca == null ? "" : busca.trim();
        Pageable pagina = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());

        return clienteRepository
                .buscarResumo(usuarioAutenticadoService.getUsuarioId(), !inativos,
                        inativos ? "TODOS" : filtro, termo, pagina)
                .map(ClienteService::toResumo);
    }

    @Transactional(readOnly = true)
    public ContagemClientesResponse contagem() {
        ContagemClientesView view = clienteRepository.contarPorSituacao(usuarioAutenticadoService.getUsuarioId());
        if (view == null) {
            return new ContagemClientesResponse(0, 0, 0, 0);
        }
        return new ContagemClientesResponse(
                zeroSeNulo(view.getTodos()),
                zeroSeNulo(view.getDevendo()),
                zeroSeNulo(view.getCredito()),
                zeroSeNulo(view.getInativos())
        );
    }

    private static ClienteResumoResponse toResumo(ClienteResumoView view) {
        BigDecimal saldo = view.getSaldo() == null ? BigDecimal.ZERO : view.getSaldo();
        return new ClienteResumoResponse(
                view.getId(),
                view.getNome(),
                view.getTelefone(),
                Boolean.TRUE.equals(view.getAtivo()),
                saldo,
                SituacaoSaldo.de(saldo),
                view.getUltimaData(),
                view.getUltimaCategoria() == null ? null : Categoria.valueOf(view.getUltimaCategoria()),
                view.getUltimaForma() == null ? null : FormaPagamento.valueOf(view.getUltimaForma())
        );
    }

    private static long zeroSeNulo(Long valor) {
        return valor == null ? 0L : valor;
    }

    @Transactional(readOnly = true)
    public ClienteResponse buscarPorId(Long id) {
        return ClienteResponse.de(encontrarOuLancar(id));
    }

    @Transactional
    public ClienteResponse atualizar(Long id, ClienteRequest request) {
        Cliente cliente = encontrarOuLancar(id);
        bloquearSeBalcao(cliente);
        validarDocumentoUnico(request.documento(), id, usuarioAutenticadoService.getUsuarioId());
        mapear(request, cliente);
        return ClienteResponse.de(clienteRepository.save(cliente));
    }

    @Transactional
    public void inativar(Long id) {
        Cliente cliente = encontrarOuLancar(id);
        bloquearSeBalcao(cliente);

        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        BigDecimal saldo = lancamentoRepository.calcularSaldo(id, usuarioId);
        if (saldo != null && saldo.compareTo(BigDecimal.ZERO) != 0) {
            throw new RegraDeNegocioException("Cliente possui saldo pendente de R$ " + saldo);
        }

        cliente.setAtivo(false);
        clienteRepository.save(cliente);
    }

    @Transactional
    public Cliente consumidorBalcao() {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        return clienteRepository.findByUsuarioIdAndBalcaoTrue(usuarioId)
                .orElseGet(() -> {
                    Cliente balcao = new Cliente(usuarioAutenticadoService.getUsuario());
                    balcao.setNome(NOME_BALCAO);
                    balcao.setBalcao(true);
                    balcao.setAtivo(true);
                    return clienteRepository.save(balcao);
                });
    }

    private void bloquearSeBalcao(Cliente cliente) {
        if (Boolean.TRUE.equals(cliente.getBalcao())) {
            throw new RegraDeNegocioException("O consumidor balcão não pode ser alterado.");
        }
    }

    public Cliente encontrarOuLancar(Long id) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        return clienteRepository.findByIdAndUsuarioId(id, usuarioId)
                .filter(c -> Boolean.TRUE.equals(c.getAtivo()))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cliente não encontrado: " + id));
    }

    private void validarDocumentoUnico(String documento, Long idAtual, Long usuarioId) {
        if (documento == null || documento.isBlank()) return;
        clienteRepository.findByDocumentoAndUsuarioId(documento, usuarioId)
                .filter(c -> !c.getId().equals(idAtual))
                .ifPresent(c -> {
                    throw new RegraDeNegocioException("Documento já cadastrado para outro cliente.");
                });
    }

    private void mapear(ClienteRequest request, Cliente cliente) {
        cliente.setNome(request.nome());
        cliente.setDocumento(request.documento());
        cliente.setTelefone(request.telefone());
        cliente.setEmail(request.email());
        cliente.setObservacao(request.observacao());
    }
}
