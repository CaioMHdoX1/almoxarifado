import { z } from "zod";

export const usuarioSchema = z.object({
  nome: z.string().trim().min(3, "Informe o nome completo").max(150, "Nome muito longo"),
  identificador: z
    .string()
    .max(100, "Máximo de 100 caracteres")
    .regex(/^[a-z]+(\.[a-z]+)+$/, "Use o formato primeiro.ultimo"),
  projeto: z.string().trim().min(1, "Informe o projeto associado"),
});

export type UsuarioFormValues = z.infer<typeof usuarioSchema>;

export type PrevisaoIdentificador = {
  identificador: string;
  disponivel: boolean;
  sugestao: string | null;
};
