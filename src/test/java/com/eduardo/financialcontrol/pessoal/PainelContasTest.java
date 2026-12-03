package com.eduardo.financialcontrol.pessoal;

import com.eduardo.financialcontrol.auth.Usuario;
import com.eduardo.financialcontrol.pessoal.dto.ContaPessoalResponse;
import com.eduardo.financialcontrol.pessoal.dto.PainelContasResponse;
import com.eduardo.financialcontrol.shared.exception.RegraDeNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PainelContasTest {

    private static final Usuario USUARIO = new Usuario("Teste", "teste@lab.com", "hash");
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 3);
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);

    private final ContaPessoal das = pendente(1L, "Simples Nacional (DAS)", "286.40", LocalDate.of(2026, 11, 20));
    private final ContaPessoal energia = pendente(2L, "Energia elétrica", "342.18", LocalDate.of(2026, 11, 28));
    private final ContaPessoal aluguel = pendente(3L, "Aluguel da loja", "1800.00", LocalDate.of(2026, 12, 5));
    private final ContaPessoal internet = pendente(4L, "Internet fibra", "119.90", LocalDate.of(2026, 12, 9));
    private final ContaPessoal contador = pendente(5L, "Honorários do contador", "350.00", LocalDate.of(2026, 12, 20));
    private final ContaPessoal agua = paga(6L, "Água e esgoto", "98.30", LocalDate.of(2026, 12, 1), "98.30");
    private final ContaPessoal energiaOutubroPagaEmDezembro = paga(7L, "Energia outubro", "300.00",
            LocalDate.of(2026, 10, 28), "312.50");
    private final List<ContaPessoal> contas = List.of(contador, agua, internet, energia, aluguel, das,
            energiaOutubroPagaEmDezembro);

    @Test
    void grupos_vencidasDeQualquerMesAPagarDoMesEPagasNoMes() {
        PainelContasResponse painel = PainelContas.montar(contas, DEZEMBRO, HOJE, null, null);

        assertThat(painel.vencidas()).extracting(ContaPessoalResponse::id).containsExactly(1L, 2L);
        assertThat(painel.aPagar()).extracting(ContaPessoalResponse::id).containsExactly(3L, 4L, 5L);
        assertThat(painel.pagas()).extracting(ContaPessoalResponse::id).containsExactlyInAnyOrder(6L, 7L);
        assertThat(painel.mes()).isEqualTo("2026-12");
    }

    @Test
    void indicadores() {
        PainelContasResponse painel = PainelContas.montar(contas, DEZEMBRO, HOJE, null, null);

        assertThat(painel.indicadores().vencidasTotal()).isEqualByComparingTo("628.58");
        assertThat(painel.indicadores().vencidasQuantidade()).isEqualTo(2);
        assertThat(painel.indicadores().aPagarTotal()).isEqualByComparingTo("2269.90");
        assertThat(painel.indicadores().proximos7DiasTotal()).isEqualByComparingTo("1919.90");
        assertThat(painel.indicadores().proximos7DiasResumo()).isEqualTo("Aluguel da loja dia 05 · Internet fibra dia 09");
        assertThat(painel.indicadores().pagoTotal()).isEqualByComparingTo("410.80");
        assertThat(painel.indicadores().pagoQuantidade()).isEqualTo(2);
    }

    @Test
    void contagem() {
        PainelContasResponse painel = PainelContas.montar(contas, DEZEMBRO, HOJE, null, null);

        assertThat(painel.contagem().todas()).isEqualTo(7);
        assertThat(painel.contagem().aPagar()).isEqualTo(3);
        assertThat(painel.contagem().vencidas()).isEqualTo(2);
        assertThat(painel.contagem().pagas()).isEqualTo(2);
    }

    @Test
    void filtro_mostraSoOGrupoEscolhidoMasMantemOsTotais() {
        PainelContasResponse painel = PainelContas.montar(contas, DEZEMBRO, HOJE, "vencidas", null);

        assertThat(painel.vencidas()).hasSize(2);
        assertThat(painel.aPagar()).isEmpty();
        assertThat(painel.pagas()).isEmpty();
        assertThat(painel.indicadores().aPagarQuantidade()).isEqualTo(3);
    }

    @Test
    void filtroInvalido_lancaExcecao() {
        assertThatThrownBy(() -> PainelContas.montar(contas, DEZEMBRO, HOJE, "ATRASADAS", null))
                .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void busca_semAcento() {
        PainelContasResponse painel = PainelContas.montar(contas, DEZEMBRO, HOJE, null, "agua");

        assertThat(painel.pagas()).extracting(ContaPessoalResponse::id).containsExactly(6L);
        assertThat(painel.vencidas()).isEmpty();
    }

    @Test
    void mesFuturo_vencidasContinuamNoTopo() {
        PainelContasResponse painel = PainelContas.montar(contas, YearMonth.of(2027, 1), HOJE, null, null);

        assertThat(painel.vencidas()).hasSize(2);
        assertThat(painel.aPagar()).isEmpty();
        assertThat(painel.pagas()).isEmpty();
    }

    @Test
    void venceHoje_entraEmAPagarENosProximos7Dias() {
        ContaPessoal hoje = pendente(8L, "Boleto", "10.00", HOJE);

        PainelContasResponse painel = PainelContas.montar(List.of(hoje), DEZEMBRO, HOJE, null, null);

        assertThat(painel.aPagar()).hasSize(1);
        assertThat(painel.aPagar().get(0).situacao()).isEqualTo(SituacaoConta.VENCE_LOGO);
        assertThat(painel.indicadores().proximos7DiasQuantidade()).isEqualTo(1);
    }

    @Test
    void valorEfetivo_usaValorPagoQuandoExiste() {
        assertThat(PainelContas.valorEfetivo(energiaOutubroPagaEmDezembro)).isEqualByComparingTo("312.50");
        assertThat(PainelContas.valorEfetivo(aluguel)).isEqualByComparingTo("1800.00");
    }

    private static ContaPessoal pendente(Long id, String descricao, String valor, LocalDate vencimento) {
        ContaPessoal c = new ContaPessoal(USUARIO);
        c.setId(id);
        c.setDescricao(descricao);
        c.setValor(new BigDecimal(valor));
        c.setDataVencimento(vencimento);
        return c;
    }

    private static ContaPessoal paga(Long id, String descricao, String valor, LocalDate vencimento, String valorPago) {
        ContaPessoal c = pendente(id, descricao, valor, vencimento);
        c.setStatus(StatusConta.PAGA);
        c.setDataPagamento(LocalDate.of(2026, 12, 1));
        c.setValorPago(new BigDecimal(valorPago));
        return c;
    }
}
