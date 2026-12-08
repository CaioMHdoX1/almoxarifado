import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { Button } from "@/components/ui/Button";
import { Card } from "@/components/ui/Card";
import { Campo, Input, PasswordInput } from "@/components/ui/Input";
import { useCriarAdministrador } from "@/features/administradores/api";
import {
  type AdministradorFormValues,
  administradorSchema,
} from "@/features/administradores/types";

export function AdministradorForm() {
  const criarAdministrador = useCriarAdministrador();
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<AdministradorFormValues>({
    resolver: zodResolver(administradorSchema),
  });

  async function aoSubmeter(dados: AdministradorFormValues) {
    try {
      const criado = await criarAdministrador.mutateAsync(dados);
      const mensagemPerfil = dados.comoAdminMaster ? "Administrador master" : "Usuário comum";
      toast.success(
        `${mensagemPerfil} cadastrado com sucesso. Usuário de login: ${criado.usuario}`,
      );
      reset();
    } catch (erro) {
      const mensagem =
        erro instanceof Error ? erro.message : "Não foi possível cadastrar o usuário.";
      toast.error(mensagem);
    }
  }

  return (
    <Card className="max-w-lg">
      <div className="mb-4">
        <h3 className="font-serif text-lg font-semibold text-foreground">
          Novo Usuário do Sistema
        </h3>
        <p className="text-xs text-muted-foreground">
          Cadastre novos operadores para gerenciar o almoxarifado.
        </p>
      </div>
      <form onSubmit={handleSubmit(aoSubmeter)} className="flex flex-col gap-4">
        <Campo
          label="Nome completo"
          htmlFor="nome"
          erro={errors.nome?.message}
          dica="O usuário de login é gerado automaticamente (ex.: José Paulo Silva → jose.silva)"
        >
          <Input id="nome" placeholder="Ex.: José Paulo Silva" {...register("nome")} />
        </Campo>

        <Campo
          label="Senha"
          htmlFor="senha"
          erro={errors.senha?.message}
          dica="Mínimo 8 caracteres, com letra e número"
        >
          <PasswordInput id="senha" placeholder="••••••••" {...register("senha")} />
        </Campo>

        <label
          htmlFor="comoAdminMaster"
          className="flex items-center gap-2 text-sm text-foreground"
        >
          <input
            id="comoAdminMaster"
            type="checkbox"
            className="h-4 w-4 rounded border-border accent-primary"
            {...register("comoAdminMaster")}
          />
          Cadastrar como administrador master (acesso total, inclusive a outros administradores)
        </label>

        <Button type="submit" disabled={isSubmitting} className="mt-2 self-start">
          {isSubmitting ? "Cadastrando..." : "Cadastrar administrador"}
        </Button>
      </form>
    </Card>
  );
}
