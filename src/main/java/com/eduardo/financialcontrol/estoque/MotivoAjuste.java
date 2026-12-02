package com.eduardo.financialcontrol.estoque;

public enum MotivoAjuste {
    CONTAGEM("Contagem do estoque"),
    AVARIA("Avaria ou perda"),
    BRINDE("Brinde"),
    USO_INTERNO("Uso interno"),
    OUTRO("Outro");

    private final String rotulo;

    MotivoAjuste(String rotulo) {
        this.rotulo = rotulo;
    }

    public String rotulo() {
        return rotulo;
    }
}
