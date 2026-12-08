package com.almoxaf.api.util;

import com.almoxaf.api.exception.RegraDeNegocioException;

import java.text.Normalizer;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Gera o campo {@code usuario} (login) de um administrador a partir do nome
 * completo — formato {@code primeironome.ultimonome} (ex.: "José Paulo da
 * Silva" → "jose.paulo"), sempre em minúsculas e sem acentos.
 *
 * <p>Se o nome tiver só uma palavra, o usuário vira essa única palavra (sem
 * ponto). Se o usuário gerado já existir, {@link #gerarDisponivel} tenta
 * sufixos numéricos crescentes (jose.paulo2, jose.paulo3, ...) até achar um
 * livre.</p>
 */
public final class UsernameGenerator {

    private static final Pattern DIACRITICOS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
    private static final Pattern NAO_ALFANUMERICO = Pattern.compile("[^a-z0-9]");

    private UsernameGenerator() {
    }

    /** Gera a base do usuário (sem checar duplicidade) a partir do nome completo. */
    public static String gerarBase(String nomeCompleto) {
        if (nomeCompleto == null || nomeCompleto.isBlank()) {
            throw new RegraDeNegocioException("Informe o nome do administrador.");
        }

        String[] partes = nomeCompleto.trim().split("\\s+");
        String primeiro = normalizar(partes[0]);
        String ultimo = partes.length > 1 ? normalizar(partes[partes.length - 1]) : null;

        if (primeiro.isEmpty()) {
            throw new RegraDeNegocioException("Nome inválido para gerar o usuário de login.");
        }

        if (ultimo == null || ultimo.isEmpty() || ultimo.equals(primeiro)) {
            return primeiro;
        }
        return primeiro + "." + ultimo;
    }

    /**
     * Gera um usuário garantidamente disponível, testando sufixos numéricos
     * (2, 3, 4, ...) caso a base já esteja em uso.
     *
     * @param nomeCompleto nome completo do administrador
     * @param jaExiste     função que diz se um determinado usuário já está em uso
     */
    public static String gerarDisponivel(String nomeCompleto, Predicate<String> jaExiste) {
        String base = gerarBase(nomeCompleto);
        if (!jaExiste.test(base)) {
            return base;
        }

        for (int sufixo = 2; sufixo < 1000; sufixo++) {
            String candidato = base + sufixo;
            if (!jaExiste.test(candidato)) {
                return candidato;
            }
        }
        throw new IllegalStateException("Não foi possível gerar um usuário disponível para \"" + nomeCompleto + "\".");
    }

    private static String normalizar(String parte) {
        String semAcento = Normalizer.normalize(parte, Normalizer.Form.NFD);
        semAcento = DIACRITICOS.matcher(semAcento).replaceAll("");
        String minusculo = semAcento.toLowerCase();
        return NAO_ALFANUMERICO.matcher(minusculo).replaceAll("");
    }
}
