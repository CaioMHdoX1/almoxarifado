package com.almoxaf.api.dto;

/** Corpo de POST /api/alocacoes. O administrador vem sempre da sessão, nunca do corpo. */
public record EntregaRequestDTO(String codigo, long usuarioId) {
}
