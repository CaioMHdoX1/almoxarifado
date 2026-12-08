import { PackageCheck } from "lucide-react";
import { useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/Button";
import { Card } from "@/components/ui/Card";
import { useEntregar } from "@/features/alocacoes/api";
import { SeletorItem } from "@/features/alocacoes/components/SeletorItem";
import { SeletorPessoa } from "@/features/alocacoes/components/SeletorPessoa";
import type { Usuario } from "@/lib/types";

export function EntregarItem() {
  const [codigo, setCodigo] = useState<string | null>(null);
  const [pessoa, setPessoa] = useState<Usuario | null>(null);
  const entregar = useEntregar();

  async function confirmar() {
    if (!codigo || !pessoa || entregar.isPending) return;
    try {
      const resultado = await entregar.mutateAsync({ codigo, usuarioId: pessoa.id });
      toast.success(`${resultado.equipamentoNome} entregue a ${resultado.usuarioNome}`);
      setCodigo(null);
      setPessoa(null);
    } catch (erro) {
      toast.error(erro instanceof Error ? erro.message : "Não foi possível entregar o item.");
    }
  }

  return (
    <div className="flex max-w-lg flex-col gap-4">
      <Card className="flex flex-col gap-3">
        <h3 className="font-serif text-lg text-foreground">1. Item</h3>
        <SeletorItem codigo={codigo} aoMudar={setCodigo} desabilitado={entregar.isPending} />
      </Card>
      <Card className="flex flex-col gap-3">
        <h3 className="font-serif text-lg text-foreground">2. Pessoa</h3>
        <SeletorPessoa pessoa={pessoa} aoMudar={setPessoa} desabilitado={entregar.isPending} />
      </Card>
      <Button
        icone={<PackageCheck className="h-4 w-4" />}
        disabled={!codigo || !pessoa || entregar.isPending}
        onClick={confirmar}
        className="self-start"
      >
        {entregar.isPending ? "Entregando..." : "Confirmar entrega"}
      </Button>
    </div>
  );
}
