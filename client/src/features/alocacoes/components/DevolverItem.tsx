import { PackageMinus } from "lucide-react";
import { useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/Button";
import { Card } from "@/components/ui/Card";
import { useDevolver } from "@/features/alocacoes/api";
import { SeletorItem } from "@/features/alocacoes/components/SeletorItem";

export function DevolverItem() {
  const [codigo, setCodigo] = useState<string | null>(null);
  const devolver = useDevolver();

  async function confirmar() {
    if (!codigo || devolver.isPending) return;
    try {
      const resultado = await devolver.mutateAsync(codigo);
      toast.success(`${resultado.equipamentoNome} devolvido por ${resultado.usuarioNome}`);
      setCodigo(null);
    } catch (erro) {
      toast.error(erro instanceof Error ? erro.message : "Não foi possível devolver o item.");
    }
  }

  return (
    <div className="flex max-w-lg flex-col gap-4">
      <Card className="flex flex-col gap-3">
        <h3 className="font-serif text-lg text-foreground">Item</h3>
        <SeletorItem codigo={codigo} aoMudar={setCodigo} desabilitado={devolver.isPending} />
      </Card>
      <Button
        icone={<PackageMinus className="h-4 w-4" />}
        disabled={!codigo || devolver.isPending}
        onClick={confirmar}
        className="self-start"
      >
        {devolver.isPending ? "Devolvendo..." : "Confirmar devolução"}
      </Button>
    </div>
  );
}
