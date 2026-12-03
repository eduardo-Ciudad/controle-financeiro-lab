package com.eduardo.financialcontrol.pessoal;

import com.eduardo.financialcontrol.auth.Usuario;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;

@Entity
@Table(name = "grupos_conta")
@Getter @Setter @NoArgsConstructor
public class GrupoConta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Setter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoGrupoConta tipo;

    @Column(nullable = false, length = 255)
    private String descricao;

    @Column(name = "total_parcelas")
    private Integer totalParcelas;

    @Column(nullable = false)
    private Boolean ativo = true;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private OffsetDateTime criadoEm = OffsetDateTime.now();

    public GrupoConta(Usuario usuario) {
        this.usuario = usuario;
    }
}
