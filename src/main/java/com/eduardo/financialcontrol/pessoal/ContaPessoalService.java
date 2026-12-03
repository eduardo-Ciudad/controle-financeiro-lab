package com.eduardo.financialcontrol.pessoal;

import com.eduardo.financialcontrol.pessoal.dto.AtualizarContaRequest;
import com.eduardo.financialcontrol.pessoal.dto.ContaPessoalRequest;
import com.eduardo.financialcontrol.pessoal.dto.ContaPessoalResponse;
import com.eduardo.financialcontrol.pessoal.dto.PagamentoContaRequest;
import com.eduardo.financialcontrol.pessoal.dto.PainelContasResponse;
import com.eduardo.financialcontrol.pessoal.dto.ParcelamentoRequest;
import com.eduardo.financialcontrol.pessoal.dto.ResumoMensalPessoalResponse;
import com.eduardo.financialcontrol.security.UsuarioAutenticadoService;
import com.eduardo.financialcontrol.shared.exception.RecursoNaoEncontradoException;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ContaPessoalService {

    private static final ZoneId FUSO_PADRAO = ZoneId.of("America/Sao_Paulo");

    private final ContaPessoalRepository contaPessoalRepository;
    private final GrupoContaRepository grupoContaRepository;
    private final UsuarioAutenticadoService usuarioAutenticadoService;

    @Transactional
    public ContaPessoalResponse criar(ContaPessoalRequest request) {
        LocalDate hoje = hoje();
        return switch (request.repeticaoOuPadrao()) {
            case UNICA -> {
                ContaPessoal conta = novaConta(request.descricao(), request.categoriaOuPadrao(), request.valor(),
                        request.dataVencimento());
                yield ContaPessoalResponse.de(contaPessoalRepository.save(conta), hoje);
            }
            case PARCELADA -> criarParcelas(request.descricao(), request.categoriaOuPadrao(), request.valor(),
                    quantidadeParcelas(request.parcelas()), request.dataVencimento(), false).get(0);
            case MENSAL -> criarMensal(request, hoje);
        };
    }

    @Transactional
    public List<ContaPessoalResponse> criarParcelamento(ParcelamentoRequest request) {
        return criarParcelas(request.descricao(), CategoriaConta.OUTROS, request.valorTotal(),
                request.quantidadeParcelas(), request.dataVencimentoPrimeira(), true);
    }

    @Transactional
    public PainelContasResponse painel(String mes, String filtro, String busca) {
        LocalDate hoje = hoje();
        YearMonth ym = mes(mes, hoje);
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        YearMonth horizonte = Recorrencia.horizonte(hoje);
        completarMensais(usuarioId, ym.isAfter(horizonte) ? ym : horizonte);
        List<ContaPessoal> contas = contaPessoalRepository.buscarParaPainel(
                usuarioId, ym.atDay(1), ym.atEndOfMonth(), hoje.plusDays(7));
        return PainelContas.montar(contas, ym, hoje, filtro, busca);
    }

    @Transactional(readOnly = true)
    public List<ContaPessoalResponse> vencidas() {
        LocalDate hoje = hoje();
        return contaPessoalRepository
                .findByStatusAndDataVencimentoBeforeAndUsuarioIdOrderByDataVencimentoAsc(
                        StatusConta.PENDENTE, hoje, usuarioAutenticadoService.getUsuarioId())
                .stream().map(c -> ContaPessoalResponse.de(c, hoje)).toList();
    }

    @Transactional
    public void completarMensais(Long usuarioId, YearMonth ate) {
        for (GrupoConta grupo : grupoContaRepository.findByUsuarioIdAndTipoAndAtivoTrue(usuarioId, TipoGrupoConta.MENSAL)) {
            List<ContaPessoal> contas = contaPessoalRepository.findByGrupoIdOrderByNumeroParcelaAsc(grupo.getId());
            if (contas.isEmpty()) {
                continue;
            }
            ContaPessoal ultima = contas.get(contas.size() - 1);
            int dia = contas.stream().mapToInt(c -> c.getDataVencimento().getDayOfMonth()).max().orElse(1);
            List<LocalDate> datas = Recorrencia.proximasDatas(ultima.getDataVencimento(), dia, ate);
            if (datas.isEmpty()) {
                continue;
            }
            int numero = ultima.getNumeroParcela() == null ? contas.size() : ultima.getNumeroParcela();
            List<ContaPessoal> novas = new ArrayList<>();
            for (LocalDate data : datas) {
                ContaPessoal conta = novaConta(ultima.getDescricao(), ultima.getCategoria(), ultima.getValor(), data);
                conta.setGrupo(grupo);
                conta.setNumeroParcela(++numero);
                novas.add(conta);
            }
            contaPessoalRepository.saveAll(novas);
        }
    }

    @Transactional(readOnly = true)
    public List<ContaPessoalResponse> listar(String mes, StatusConta status) {
        LocalDate hoje = hoje();
        YearMonth ym = mes(mes, hoje);
        Long usuarioId = usuarioAutenticadoService.getUsuarioId();
        List<ContaPessoal> contas = status != null
                ? contaPessoalRepository.findByDataVencimentoBetweenAndStatusAndUsuarioIdOrderByDataVencimentoAsc(
                        ym.atDay(1), ym.atEndOfMonth(), status, usuarioId)
                : contaPessoalRepository.findByDataVencimentoBetweenAndUsuarioIdOrderByDataVencimentoAsc(
                        ym.atDay(1), ym.atEndOfMonth(), usuarioId);
        return contas.stream().map(c -> ContaPessoalResponse.de(c, hoje)).toList();
    }

    @Transactional(readOnly = true)
    public ResumoMensalPessoalResponse resumo(String mes) {
        YearMonth ym = mes(mes, hoje());
        List<ContaPessoal> contas = contaPessoalRepository
                .findByDataVencimentoBetweenAndUsuarioIdOrderByDataVencimentoAsc(
                        ym.atDay(1), ym.atEndOfMonth(), usuarioAutenticadoService.getUsuarioId());

        BigDecimal totalMes = contas.stream().map(ContaPessoal::getValor).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalPago = contas.stream()
                .filter(c -> c.getStatus() == StatusConta.PAGA)
                .map(ContaPessoal::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int pagas = (int) contas.stream().filter(c -> c.getStatus() == StatusConta.PAGA).count();
        return new ResumoMensalPessoalResponse(ym.toString(), totalMes, totalPago, totalMes.subtract(totalPago),
                contas.size(), pagas, contas.size() - pagas);
    }

    @Transactional
    public ContaPessoalResponse pagar(Long id) {
        return pagar(id, null);
    }

    @Transactional
    public ContaPessoalResponse pagar(Long id, PagamentoContaRequest request) {
        LocalDate hoje = hoje();
        ContaPessoal conta = encontrarOuLancar(id);
        if (conta.getStatus() == StatusConta.PAGA) {
            throw new RegraDeNegocioException("Esta conta já está paga.");
        }
        LocalDate data = request != null && request.dataPagamento() != null ? request.dataPagamento() : hoje;
        if (data.isAfter(hoje)) {
            throw new RegraDeNegocioException("A data do pagamento não pode ser futura.");
        }
        conta.setStatus(StatusConta.PAGA);
        conta.setDataPagamento(data);
        conta.setValorPago(request != null && request.valorPago() != null ? request.valorPago() : conta.getValor());
        conta.setFormaPagamento(request != null ? request.formaPagamento() : null);
        conta.setObservacao(request != null && request.observacao() != null && !request.observacao().isBlank()
                ? request.observacao().trim()
                : null);
        return ContaPessoalResponse.de(conta, hoje);
    }

    @Transactional
    public ContaPessoalResponse desfazerPagamento(Long id) {
        ContaPessoal conta = encontrarOuLancar(id);
        if (conta.getStatus() != StatusConta.PAGA) {
            throw new RegraDeNegocioException("Esta conta não está paga.");
        }
        conta.setStatus(StatusConta.PENDENTE);
        conta.setDataPagamento(null);
        conta.setValorPago(null);
        conta.setFormaPagamento(null);
        conta.setObservacao(null);
        return ContaPessoalResponse.de(conta, hoje());
    }

    @Transactional
    public ContaPessoalResponse atualizar(Long id, AtualizarContaRequest request) {
        ContaPessoal conta = encontrarOuLancar(id);
        CategoriaConta categoria = request.categoria() == null ? conta.getCategoria() : request.categoria();
        conta.setDescricao(request.descricao().trim());
        conta.setCategoria(categoria);
        conta.setValor(request.valor());
        conta.setDataVencimento(request.dataVencimento());
        if (request.aplicarNasProximas() && conta.getGrupo() != null) {
            for (ContaPessoal proxima : proximasPendentes(conta)) {
                proxima.setDescricao(conta.getDescricao());
                proxima.setCategoria(categoria);
                proxima.setValor(request.valor());
            }
        }
        return ContaPessoalResponse.de(conta, hoje());
    }

    @Transactional
    public void deletar(Long id) {
        deletar(id, EscopoConta.ESTA);
    }

    @Transactional
    public void deletar(Long id, EscopoConta escopo) {
        ContaPessoal conta = encontrarOuLancar(id);
        if (escopo != EscopoConta.PROXIMAS || conta.getGrupo() == null) {
            contaPessoalRepository.delete(conta);
            return;
        }
        List<ContaPessoal> apagar = new ArrayList<>(proximasPendentes(conta));
        if (conta.getStatus() == StatusConta.PENDENTE) {
            apagar.add(0, conta);
        }
        contaPessoalRepository.deleteAll(apagar);
        conta.getGrupo().setAtivo(false);
    }

    private List<ContaPessoal> proximasPendentes(ContaPessoal conta) {
        int numero = conta.getNumeroParcela() == null ? 0 : conta.getNumeroParcela();
        return contaPessoalRepository.findByGrupoIdOrderByNumeroParcelaAsc(conta.getGrupo().getId()).stream()
                .filter(c -> !c.getId().equals(conta.getId()))
                .filter(c -> c.getStatus() == StatusConta.PENDENTE)
                .filter(c -> c.getNumeroParcela() != null && c.getNumeroParcela() > numero)
                .toList();
    }

    private List<ContaPessoalResponse> criarParcelas(String descricao, CategoriaConta categoria, BigDecimal total,
                                                     int quantidade, LocalDate primeiro, boolean numerarDescricao) {
        List<BigDecimal> valores = Recorrencia.valoresDasParcelas(total, quantidade);
        List<LocalDate> datas = Recorrencia.datas(primeiro, quantidade);
        GrupoConta grupo = novoGrupo(TipoGrupoConta.PARCELADA, descricao, quantidade);
        List<ContaPessoal> parcelas = new ArrayList<>();
        for (int i = 0; i < quantidade; i++) {
            String texto = numerarDescricao ? descricao + " (" + (i + 1) + "/" + quantidade + ")" : descricao;
            ContaPessoal conta = novaConta(texto, categoria, valores.get(i), datas.get(i));
            conta.setGrupo(grupo);
            conta.setNumeroParcela(i + 1);
            parcelas.add(conta);
        }
        LocalDate hoje = hoje();
        return contaPessoalRepository.saveAll(parcelas).stream().map(c -> ContaPessoalResponse.de(c, hoje)).toList();
    }

    private ContaPessoalResponse criarMensal(ContaPessoalRequest request, LocalDate hoje) {
        GrupoConta grupo = novoGrupo(TipoGrupoConta.MENSAL, request.descricao(), null);
        List<LocalDate> datas = Recorrencia.datasAte(request.dataVencimento(), Recorrencia.horizonte(hoje));
        List<ContaPessoal> contas = new ArrayList<>();
        for (int i = 0; i < datas.size(); i++) {
            ContaPessoal conta = novaConta(request.descricao(), request.categoriaOuPadrao(), request.valor(), datas.get(i));
            conta.setGrupo(grupo);
            conta.setNumeroParcela(i + 1);
            contas.add(conta);
        }
        return ContaPessoalResponse.de(contaPessoalRepository.saveAll(contas).get(0), hoje);
    }

    private GrupoConta novoGrupo(TipoGrupoConta tipo, String descricao, Integer totalParcelas) {
        GrupoConta grupo = new GrupoConta(usuarioAutenticadoService.getUsuario());
        grupo.setTipo(tipo);
        grupo.setDescricao(descricao.trim());
        grupo.setTotalParcelas(totalParcelas);
        return grupoContaRepository.save(grupo);
    }

    private ContaPessoal novaConta(String descricao, CategoriaConta categoria, BigDecimal valor, LocalDate vencimento) {
        ContaPessoal conta = new ContaPessoal(usuarioAutenticadoService.getUsuario());
        conta.setDescricao(descricao.trim());
        conta.setCategoria(categoria);
        conta.setValor(valor);
        conta.setDataVencimento(vencimento);
        return conta;
    }

    private int quantidadeParcelas(Integer parcelas) {
        if (parcelas == null) {
            throw new RegraDeNegocioException("Informe o número de parcelas.");
        }
        return parcelas;
    }

    private YearMonth mes(String mes, LocalDate hoje) {
        return mes != null && !mes.isBlank() ? YearMonth.parse(mes) : YearMonth.from(hoje);
    }

    private ContaPessoal encontrarOuLancar(Long id) {
        return contaPessoalRepository.findByIdAndUsuarioId(id, usuarioAutenticadoService.getUsuarioId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta não encontrada."));
    }

    private LocalDate hoje() {
        return LocalDate.now(FUSO_PADRAO);
    }
}
