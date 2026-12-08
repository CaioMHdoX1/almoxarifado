import { zodResolver } from "@hookform/resolvers/zod";
import { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { toast } from "sonner";
import { Button } from "@/components/ui/Button";
import { Card } from "@/components/ui/Card";
import { Campo, Input } from "@/components/ui/Input";
import { useCriarUsuario, usePrevisaoIdentificador } from "@/features/usuarios/api";
import { type UsuarioFormValues, usuarioSchema } from "@/features/usuarios/types";
import { ApiError } from "@/lib/api-client";

export function UsuarioForm() {
  const criarUsuario = useCriarUsuario();
  const {
    register,
    handleSubmit,
    reset,
    setValue,
    formState: { errors, isSubmitting, dirtyFields },
  } = useForm<UsuarioFormValues>({
    resolver: zodResolver(usuarioSchema),
  });

  const [nomePrevia, setNomePrevia] = useState("");
  const [sugestaoConflito, setSugestaoConflito] = useState<string | null>(null);
  const previa = usePrevisaoIdentificador(nomePrevia).data;

  useEffect(() => {
    // Prévia tardia nunca sobrescreve o que o usuário digitou.
    if (previa && !dirtyFields.identificador) {
      setValue("identificador", previa.identificador, { shouldValidate: true });
      setSugestaoConflito(null);
    }
  }, [previa, setValue, dirtyFields.identificador]);

  const sugestao = previa && !previa.disponivel ? previa.sugestao : sugestaoConflito;
  const indisponivel = (previa && !previa.disponivel) || sugestaoConflito !== null;

  function usarSugestao(valor: string) {
    setValue("identificador", valor, { shouldValidate: true });
    setSugestaoConflito(null);
    setNomePrevia("");
  }

  async function aoSubmeter(dados: UsuarioFormValues) {
    try {
      await criarUsuario.mutateAsync(dados);
      toast.success("Usuário adicionado com sucesso.");
      reset();
      setNomePrevia("");
      setSugestaoConflito(null);
    } catch (erro) {
      if (erro instanceof ApiError && erro.status === 409) {
        setSugestaoConflito(erro.sugestao ?? "");
      }
      const mensagem =
        erro instanceof Error ? erro.message : "Não foi possível adicionar o usuário.";
      toast.error(mensagem);
    }
  }

  return (
    <Card className="max-w-lg">
      <form onSubmit={handleSubmit(aoSubmeter)} className="flex flex-col gap-4">
        <Campo label="Nome completo" htmlFor="nome" erro={errors.nome?.message}>
          <Input
            id="nome"
            placeholder="Ex.: Ana Beatriz Costa"
            {...register("nome", {
              onBlur: (e) => setNomePrevia(e.target.value),
            })}
          />
        </Campo>

        <Campo
          label="Identificador"
          htmlFor="identificador"
          erro={errors.identificador?.message}
          dica="Gerado a partir do nome (primeiro.ultimo); pode ser editado"
        >
          <Input
            id="identificador"
            placeholder="ana.costa"
            {...register("identificador", {
              onChange: () => {
                // Edição manual invalida a prévia/alerta anteriores.
                setNomePrevia("");
                setSugestaoConflito(null);
              },
            })}
          />
        </Campo>

        {indisponivel && (
          <p role="alert" className="text-sm text-amber-700">
            Este identificador já está em uso.{" "}
            {sugestao ? (
              <Button type="button" onClick={() => usarSugestao(sugestao)}>
                Usar {sugestao}
              </Button>
            ) : (
              "Edite o identificador manualmente."
            )}
          </p>
        )}

        <Campo label="Projeto associado" htmlFor="projeto" erro={errors.projeto?.message}>
          <Input id="projeto" placeholder="Ex.: Projeto Orion" {...register("projeto")} />
        </Campo>

        <Button type="submit" disabled={isSubmitting} className="mt-2 self-start">
          {isSubmitting ? "Salvando..." : "Adicionar usuário"}
        </Button>
      </form>
    </Card>
  );
}
