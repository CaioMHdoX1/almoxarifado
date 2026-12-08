import { z } from "zod";

export const administradorSchema = z.object({
  nome: z
    .string()
    .trim()
    .min(2, "Informe o nome completo")
    .refine((nome) => nome.split(/\s+/).length >= 2, {
      message: "Informe nome e sobrenome — o usuário de login é gerado a partir dos dois",
    }),
  senha: z
    .string()
    .min(8, "A senha deve ter pelo menos 8 caracteres")
    .refine((senha) => /[a-zA-Z]/.test(senha) && /[0-9]/.test(senha), {
      message: "A senha deve conter pelo menos uma letra e um número",
    }),
  comoAdminMaster: z.boolean().optional(),
});

export type AdministradorFormValues = z.infer<typeof administradorSchema>;
