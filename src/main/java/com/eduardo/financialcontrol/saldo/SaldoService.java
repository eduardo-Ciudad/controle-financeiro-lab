package com.eduardo.financialcontrol.saldo;

import com.eduardo.financialcontrol.cliente.Cliente;
import com.eduardo.financialcontrol.cliente.ClienteRepository;
import com.eduardo.financialcontrol.cliente.ClienteService;
import com.eduardo.financialcontrol.fornecedor.LancamentoFornecedor;
import com.eduardo.financialcontrol.fornecedor.LancamentoFornecedorRepository;
import com.eduardo.financialcontrol.lancamento.Lancamento;
import com.eduardo.financialcontrol.lancamento.LancamentoRepository;
import com.eduardo.financialcontrol.lancamento.Natureza;
import com.eduardo.financialcontrol.saldo.dto.*;
import com.eduardo.financialcontrol.security.UsuarioAutenticadoService;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
@Service
@RequiredArgsConstructor
public class SaldoService {

    private final LancamentoFornecedorRepository lancamentoFornecedorRepository;
    private final LancamentoRepository lancamentoRepository;
    private final ClienteRepository clienteRepository;
    private final ClienteService clienteService;
    private final UsuarioAutenticadoService usuarioAutenticadoService;

    @Transactional(readOnly = true)
    public SaldoClienteResponse saldoCliente(Long clienteId) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        Cliente cliente = clienteService.encontrarOuLancar(clienteId);
        BigDecimal saldo = lancamentoRepository.calcularSaldo(clienteId, usuarioId);
        return toResponse(cliente.getId(), cliente.getNome(), saldo);
    }

    @Transactional(readOnly = true)
    public Page<LinhaExtrato> extrato(Long clienteId, Pageable pageable) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        clienteService.encontrarOuLancar(clienteId);
        Page<Lancamento> page = lancamentoRepository
                .findByClienteIdAndUsuarioIdOrderByDataCompetenciaDescIdDesc(clienteId, usuarioId, pageable);

        BigDecimal saldoAtual = lancamentoRepository.calcularSaldo(clienteId, usuarioId);
        BigDecimal maisRecentes = pageable.getOffset() > 0
                ? lancamentoRepository.somaDosMaisRecentes(clienteId, usuarioId, (int) pageable.getOffset())
                : BigDecimal.ZERO;

        List<Long> ids = page.getContent().stream().map(Lancamento::getId).toList();
        Set<Long> estornados = ids.isEmpty()
                ? Set.of()
                : new HashSet<>(lancamentoRepository.idsEstornados(ids, usuarioId));

        BigDecimal saldo = valorOuZero(saldoAtual).subtract(valorOuZero(maisRecentes));
        List<LinhaExtrato> linhas = new ArrayList<>();
        for (Lancamento l : page.getContent()) {
            linhas.add(new LinhaExtrato(
                    l.getId(), l.getNatureza(), l.getCategoria(),
                    l.getValor(), saldo, l.getDataCompetencia(),
                    l.getDescricao(), l.getFormaPagamento(), l.getCriadoEm(),
                    estornados.contains(l.getId())
            ));
            saldo = l.getNatureza() == Natureza.DEBITO
                    ? saldo.subtract(l.getValor())
                    : saldo.add(l.getValor());
        }
        return new PageImpl<>(linhas, pageable, page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public ResumoClienteResponse resumoCliente(Long clienteId) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        clienteService.encontrarOuLancar(clienteId);

        BigDecimal saldo = valorOuZero(lancamentoRepository.calcularSaldo(clienteId, usuarioId));
        ResumoCliente resumo = ResumoCliente.calcular(
                lancamentoRepository.findByClienteIdAndUsuarioId(clienteId, usuarioId));

        return new ResumoClienteResponse(
                saldo,
                SituacaoSaldo.de(saldo),
                resumo.comprouTotal(),
                resumo.pagouTotal(),
                resumo.estornadoTotal(),
                resumo.ultimoPagamentoData(),
                resumo.ultimoPagamentoValor(),
                resumo.compradoDesdeUltimoPagamento()
        );
    }

    private static BigDecimal valorOuZero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

    @Transactional(readOnly = true)
    public ResumoDiario resumoDiario(LocalDate data) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();

        List<Lancamento> lancamentos = lancamentoRepository
                .findByDataCompetenciaAndUsuarioIdOrderByIdAsc(data, usuarioId);

        BigDecimal totalVendido = BigDecimal.ZERO;
        BigDecimal totalRecebido = BigDecimal.ZERO;
        int quantidadeVendas = 0;
        int quantidadePagamentos = 0;

        List<ResumoDiario.LancamentoDiarioItem> itensClientes = new ArrayList<>();

        for (Lancamento l : lancamentos) {
            if (l.getNatureza() == Natureza.DEBITO) {
                totalVendido = totalVendido.add(l.getValor());
                quantidadeVendas++;
            } else {
                totalRecebido = totalRecebido.add(l.getValor());
                quantidadePagamentos++;
            }

            itensClientes.add(new ResumoDiario.LancamentoDiarioItem(
                    l.getId(),
                    l.getCliente().getNome(),
                    l.getNatureza(),
                    l.getCategoria(),
                    l.getValor(),
                    l.getDescricao(),
                    l.getFormaPagamento()
            ));
        }

        List<LancamentoFornecedor> lancamentosFornecedor = lancamentoFornecedorRepository
                .findByDataCompetenciaAndUsuarioIdOrderByIdAsc(data, usuarioId);

        List<ResumoDiario.LancamentoDiarioItem> itensFornecedores = lancamentosFornecedor.stream()
                .map(lf -> new ResumoDiario.LancamentoDiarioItem(
                        lf.getId(),
                        lf.getFornecedor().getNome(),
                        lf.getNatureza(),
                        lf.getCategoria(),
                        lf.getValor(),
                        lf.getDescricao(),
                        lf.getFormaPagamento()
                ))
                .toList();

        return new ResumoDiario(
                data,
                totalVendido,
                totalRecebido,
                quantidadeVendas,
                quantidadePagamentos,
                itensClientes,
                itensFornecedores
        );
    }

    @Transactional(readOnly = true)
    public ResumoDashboard dashboard() {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();

        List<Cliente> clientes = clienteRepository.findByAtivoTrueAndUsuarioId(usuarioId, Pageable.unpaged())
                .getContent();

        List<ResumoDashboard.DevedorItem> devedores = new ArrayList<>();
        BigDecimal totalAReceber = BigDecimal.ZERO;

        for (Cliente c : clientes) {
            BigDecimal saldo = lancamentoRepository.calcularSaldo(c.getId(), usuarioId);
            if (saldo.compareTo(BigDecimal.ZERO) > 0) {
                totalAReceber = totalAReceber.add(saldo);
                devedores.add(new ResumoDashboard.DevedorItem(c.getId(), c.getNome(), saldo));
            }
        }

        devedores.sort(Comparator.comparing(ResumoDashboard.DevedorItem::saldo).reversed());

        return new ResumoDashboard(totalAReceber, devedores.size(), devedores);
    }

    @Transactional(readOnly = true)
    public List<ResumoMensalResponse> resumoMensal(YearMonth de, YearMonth ate) {
        if ((de == null) != (ate == null)) {
            throw new RegraDeNegocioException("Informe de e ate juntos.");
        }
        if (de != null && de.isAfter(ate)) {
            throw new RegraDeNegocioException("O mês inicial deve ser anterior ou igual ao final.");
        }

        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        List<Lancamento> lancamentos = de == null
                ? lancamentoRepository.buscarTodos(usuarioId)
                : lancamentoRepository.buscarDoPeriodo(usuarioId, de.atDay(1), ate.atEndOfMonth());

        return TotaisDoPeriodo.porMes(lancamentos).entrySet().stream()
                .map(mes -> new ResumoMensalResponse(
                        mes.getKey().toString(),
                        mes.getValue().recebido(),
                        mes.getValue().vendido()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ResumoMesResponse resumoMes(YearMonth mes) {
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();

        TotaisDoPeriodo doMes = totaisDoMes(usuarioId, mes);
        TotaisDoPeriodo doMesAnterior = totaisDoMes(usuarioId, mes.minusMonths(1));
        TotalEmAberto aReceber = lancamentoRepository.totalAReceber(usuarioId);
        TotalEmAberto aPagar = lancamentoFornecedorRepository.totalAPagar(usuarioId);

        return new ResumoMesResponse(
                mes.toString(),
                doMes.vendido(),
                doMes.recebido(),
                doMesAnterior.vendido(),
                doMesAnterior.recebido(),
                totalOuZero(aReceber),
                quantidadeOuZero(aReceber),
                totalOuZero(aPagar),
                quantidadeOuZero(aPagar)
        );
    }

    private TotaisDoPeriodo totaisDoMes(Long usuarioId, YearMonth mes) {
        List<Lancamento> lancamentos = lancamentoRepository
                .buscarDoPeriodo(usuarioId, mes.atDay(1), mes.atEndOfMonth());
        return TotaisDoPeriodo.calcular(lancamentos);
    }

    private static BigDecimal totalOuZero(TotalEmAberto emAberto) {
        return emAberto == null || emAberto.getTotal() == null ? BigDecimal.ZERO : emAberto.getTotal();
    }

    private static long quantidadeOuZero(TotalEmAberto emAberto) {
        return emAberto == null || emAberto.getQuantidade() == null ? 0L : emAberto.getQuantidade();
    }

    private SaldoClienteResponse toResponse(Long id, String nome, BigDecimal saldo) {
        SituacaoSaldo situacao;
        if (saldo.compareTo(BigDecimal.ZERO) > 0) {
            situacao = SituacaoSaldo.DEVEDOR;
        } else if (saldo.compareTo(BigDecimal.ZERO) < 0) {
            situacao = SituacaoSaldo.CREDOR;
        } else {
            situacao = SituacaoSaldo.QUITADO;
        }
        return new SaldoClienteResponse(id, nome, saldo, situacao, saldo.abs());
    }
}