import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import type { AdministradorFormValues } from "@/features/administradores/types";
import { apiClient } from "@/lib/api-client";
import type { Administrador, PerfilUsuario } from "@/lib/types";

const CHAVE_BASE = ["administradores"] as const;

type AdministradorCreatePayload = {
  nome: string;
  senha: string;
  perfil: PerfilUsuario;
};

export function useAdministradores() {
  return useQuery({
    queryKey: CHAVE_BASE,
    queryFn: () => apiClient.get<Administrador[]>("/api/administradores"),
  });
}

export function useCriarAdministrador() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (dados: AdministradorFormValues) => {
      const payload: AdministradorCreatePayload = {
        nome: dados.nome,
        senha: dados.senha,
        perfil: dados.comoAdminMaster ? "ADMIN" : "COMUM",
      };
      return apiClient.post<Administrador>("/api/administradores", payload);
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CHAVE_BASE }),
  });
}

export function useRemoverAdministrador() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => apiClient.delete(`/api/administradores/${id}`),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CHAVE_BASE }),
  });
}

/** Promove um administrador existente (perfil COMUM) a administrador master (ADMIN). */
export function usePromoverAdministrador() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: number) =>
      apiClient.put<Administrador>(`/api/administradores/${id}/perfil`, { perfil: "ADMIN" }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CHAVE_BASE }),
  });
}
