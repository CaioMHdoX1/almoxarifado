import { useMutation, useQueryClient } from "@tanstack/react-query";
import type { AlocacaoResultado } from "@/features/alocacoes/types";
import { ApiError, apiClient } from "@/lib/api-client";

export function entregar(codigo: string, usuarioId: number): Promise<AlocacaoResultado> {
  return apiClient.post<AlocacaoResultado>("/api/alocacoes", { codigo, usuarioId });
}

export function devolver(codigo: string): Promise<AlocacaoResultado> {
  return apiClient.post<AlocacaoResultado>("/api/alocacoes/devolucao", { codigo });
}

/**
 * Depois de qualquer mudança de posse, as buscas em cache (equipamentos e
 * usuários) ficam velhas; e um 401 significa sessão expirada — revalida a
 * sessão para o App voltar ao login.
 */
function useAposAlocacao() {
  const queryClient = useQueryClient();
  return {
    aoConcluir: () => {
      queryClient.invalidateQueries({ queryKey: ["equipamentos"] });
      queryClient.invalidateQueries({ queryKey: ["usuarios"] });
    },
    aoFalhar: (erro: unknown) => {
      if (erro instanceof ApiError && erro.status === 401) {
        queryClient.invalidateQueries({ queryKey: ["auth", "me"] });
      }
    },
  };
}

export function useEntregar() {
  const { aoConcluir, aoFalhar } = useAposAlocacao();
  return useMutation({
    mutationFn: ({ codigo, usuarioId }: { codigo: string; usuarioId: number }) =>
      entregar(codigo, usuarioId),
    onSuccess: aoConcluir,
    onError: aoFalhar,
  });
}

export function useDevolver() {
  const { aoConcluir, aoFalhar } = useAposAlocacao();
  return useMutation({
    mutationFn: (codigo: string) => devolver(codigo),
    onSuccess: aoConcluir,
    onError: aoFalhar,
  });
}
