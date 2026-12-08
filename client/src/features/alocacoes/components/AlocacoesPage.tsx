import { useState } from "react";
import { DevolverItem } from "@/features/alocacoes/components/DevolverItem";
import { EntregarItem } from "@/features/alocacoes/components/EntregarItem";
import { cn } from "@/lib/utils";

type Aba = "entregar" | "devolver";

const ABAS: Array<{ id: Aba; label: string }> = [
  { id: "entregar", label: "Entregar" },
  { id: "devolver", label: "Devolver" },
];

export function AlocacoesPage() {
  const [aba, setAba] = useState<Aba>("entregar");

  return (
    <div className="flex flex-col gap-6">
      <div role="tablist" className="flex gap-1 border-b border-border">
        {ABAS.map((item) => (
          <button
            key={item.id}
            type="button"
            role="tab"
            aria-selected={aba === item.id}
            onClick={() => setAba(item.id)}
            className={cn(
              "-mb-px border-b-2 px-4 py-2.5 text-sm font-medium transition-colors",
              aba === item.id
                ? "border-primary text-foreground"
                : "border-transparent text-muted-foreground hover:text-foreground",
            )}
          >
            {item.label}
          </button>
        ))}
      </div>

      {aba === "entregar" ? <EntregarItem /> : <DevolverItem />}
    </div>
  );
}
