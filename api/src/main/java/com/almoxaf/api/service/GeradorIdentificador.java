package com.almoxaf.api.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** Gera identificadores no formato primeiro.ultimo a partir do nome completo. */
public final class GeradorIdentificador {

    private static final Set<String> PARTICULAS = Set.of("da", "de", "do", "das", "dos", "e");
    private static final Pattern MARCAS = Pattern.compile("\\p{M}+");
    private static final Pattern NAO_LETRA = Pattern.compile("[^a-z]");
    private static final Pattern FORMATO = Pattern.compile("^[a-z]+(\\.[a-z]+)+$");

    private GeradorIdentificador() {
    }

    public static Optional<String> gerar(String nome) {
        List<String> tokens = tokens(nome);
        if (tokens.size() < 2) {
            return Optional.empty();
        }
        return Optional.of(tokens.get(0) + "." + tokens.get(tokens.size() - 1));
    }

    public static Optional<String> sugerirAlternativa(String nome) {
        List<String> tokens = tokens(nome);
        if (tokens.size() < 3) {
            return Optional.empty();
        }
        return Optional.of(tokens.get(0) + "." + tokens.get(tokens.size() - 2));
    }

    public static boolean formatoValido(String identificador) {
        return identificador != null && FORMATO.matcher(identificador).matches();
    }

    private static List<String> tokens(String nome) {
        List<String> resultado = new ArrayList<>();
        if (nome == null) {
            return resultado;
        }
        String normalizado = MARCAS.matcher(Normalizer.normalize(nome, Normalizer.Form.NFD)).replaceAll("");
        for (String parte : normalizado.toLowerCase(Locale.ROOT).split("\\s+")) {
            String token = NAO_LETRA.matcher(parte).replaceAll("");
            if (!token.isEmpty() && !PARTICULAS.contains(token)) {
                resultado.add(token);
            }
        }
        return resultado;
    }
}
