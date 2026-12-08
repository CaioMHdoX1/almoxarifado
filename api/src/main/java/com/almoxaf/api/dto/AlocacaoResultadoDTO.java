package com.almoxaf.api.dto;

/** Resultado de entrega/devolução: só nome e identificador da pessoa (sem dados extras). */
public record AlocacaoResultadoDTO(String equipamentoNome, String equipamentoCodigo,
                                   String usuarioNome, String usuarioIdentificador) {
}
