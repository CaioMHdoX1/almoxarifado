package com.almoxaf.api.dto;

/** Corpo esperado em PATCH /api/equipamentos/{id}/quantidade. */
public class AjusteQuantidadeRequestDTO {

    private int delta;

    public int getDelta() {
        return delta;
    }

    public void setDelta(int delta) {
        this.delta = delta;
    }
}
