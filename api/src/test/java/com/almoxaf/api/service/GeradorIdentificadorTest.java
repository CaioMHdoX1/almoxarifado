package com.almoxaf.api.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class GeradorIdentificadorTest {

    @Test
    void geraPrimeiroUltimo() {
        assertEquals(Optional.of("ana.costa"), GeradorIdentificador.gerar("Ana Beatriz Côsta"));
        assertEquals(Optional.of("maria.silva"), GeradorIdentificador.gerar("Maria da Silva"));
        assertEquals(Optional.of("francisco.filho"), GeradorIdentificador.gerar("Francisco Felipe Fernando Filho"));
        assertEquals(Optional.of("ana.costa"), GeradorIdentificador.gerar("  ana   BEATRIZ  costa "));
    }

    @Test
    void vazioQuandoInvalido() {
        assertTrue(GeradorIdentificador.gerar("Maria").isEmpty());
        assertTrue(GeradorIdentificador.gerar("Maria da").isEmpty());
        assertTrue(GeradorIdentificador.gerar("123 456").isEmpty());
        assertTrue(GeradorIdentificador.gerar("李 王").isEmpty());
        assertTrue(GeradorIdentificador.gerar("").isEmpty());
        assertTrue(GeradorIdentificador.gerar(null).isEmpty());
    }

    @Test
    void sugereAlternativa() {
        assertEquals(Optional.of("joao.souza"), GeradorIdentificador.sugerirAlternativa("João de Souza Lima"));
        assertEquals(Optional.of("francisco.fernando"),
                GeradorIdentificador.sugerirAlternativa("Francisco Felipe Fernando Filho"));
        assertTrue(GeradorIdentificador.sugerirAlternativa("Ana Costa").isEmpty());
    }

    @Test
    void validaFormato() {
        assertTrue(GeradorIdentificador.formatoValido("ana.costa"));
        assertFalse(GeradorIdentificador.formatoValido("Ana.Costa"));
        assertFalse(GeradorIdentificador.formatoValido("ana"));
        assertFalse(GeradorIdentificador.formatoValido("ana..costa"));
        assertFalse(GeradorIdentificador.formatoValido("ana.costa."));
        assertFalse(GeradorIdentificador.formatoValido(null));
    }

    @Test
    void hifenNoNomeColapsaAsPartesEMaiusculasSaoNormalizadasSemDependerDoLocale() {
        // Comportamento registrado: "Ana-Maria" vira "anamaria" (hífen é removido, não vira separador).
        assertEquals(Optional.of("anamaria.costa"), GeradorIdentificador.gerar("Ana-Maria Costa"));
        java.util.Locale padrao = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr-TR"));
            assertEquals(Optional.of("irene.ilhas"), GeradorIdentificador.gerar("IRENE ILHAS"));
        } finally {
            java.util.Locale.setDefault(padrao);
        }
    }
}
