import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { apiClient } from "@/lib/api-client";
import type { AcaoAuditoria } from "@/lib/types";

const CHAVE_BASE = ["auditoria"] as const;

export function useAuditoria() {
  return useQuery({
    queryKey: CHAVE_BASE,
    queryFn: () => apiClient.get<AcaoAuditoria[]>("/api/auditoria"),
  });
}

export function useDesfazerAcao() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => apiClient.post(`/api/auditoria/${id}/desfazer`, {}),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: CHAVE_BASE });
      queryClient.invalidateQueries({ queryKey: ["equipamentos"] });
    },
  });
}
