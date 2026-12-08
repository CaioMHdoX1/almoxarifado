package com.almoxaf.api.util;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Limitador de tentativas por "chave" (ex.: IP, ou IP+email) em janela
 * deslizante, guardado em memória — não precisa de Redis nem de nenhuma
 * dependência externa.
 *
 * <p><b>Limitação conhecida:</b> como é em memória, cada instância da API
 * tem seu próprio contador. Rodando só 1 container (nosso caso hoje) isso é
 * suficiente. Se um dia a API escalar para múltiplas instâncias atrás de um
 * load balancer, isso precisa migrar para um contador compartilhado (Redis,
 * por exemplo) — do contrário um atacante pode "diluir" as tentativas entre
 * as instâncias.</p>
 */
public class RateLimiter {

    private final int maxTentativas;
    private final long janelaMs;
    private final ConcurrentMap<String, Deque<Long>> tentativasPorChave = new ConcurrentHashMap<>();

    public RateLimiter(int maxTentativas, Duration janela) {
        this.maxTentativas = maxTentativas;
        this.janelaMs = janela.toMillis();
    }

    /**
     * Registra uma tentativa para a chave informada.
     *
     * @return {@code true} se a tentativa é permitida (ainda dentro do
     *         limite), {@code false} se deve ser bloqueada.
     */
    public boolean permitir(String chave) {
        long agora = System.currentTimeMillis();
        Deque<Long> tentativas = tentativasPorChave.computeIfAbsent(chave, k -> new ArrayDeque<>());

        synchronized (tentativas) {
            while (!tentativas.isEmpty() && agora - tentativas.peekFirst() > janelaMs) {
                tentativas.pollFirst();
            }
            if (tentativas.size() >= maxTentativas) {
                return false;
            }
            tentativas.addLast(agora);
            return true;
        }
    }
}
