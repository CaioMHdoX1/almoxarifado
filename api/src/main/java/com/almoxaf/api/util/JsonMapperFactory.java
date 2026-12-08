package com.almoxaf.api.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * Cria a instância única de {@link ObjectMapper} usada em toda a API.
 * Centralizado aqui para não haver configuração divergente entre
 * {@code JsonResponseWriter} e qualquer outro lugar que precise
 * serializar/desserializar JSON (ex.: leitura do corpo da requisição nos
 * controllers).
 */
public final class JsonMapperFactory {

    private JsonMapperFactory() {
    }

    public static ObjectMapper create() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        // Datas como "2026-07-13T10:00:00Z" em vez de timestamp numérico
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }
}
