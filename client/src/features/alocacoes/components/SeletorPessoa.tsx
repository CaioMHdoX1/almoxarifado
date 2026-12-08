import { Search, X } from "lucide-react";
import { useState } from "react";
import { Button } from "@/components/ui/Button";
import { Input } from "@/components/ui/Input";
import { useBuscaUsuarioPorNome } from "@/features/usuarios/api";
import type { Usuario } from "@/lib/types";

type SeletorPessoaProps = {
  pessoa: Usuario | null;
  aoMudar: (pessoa: Usuario | null) => void;
  desabilitado?: boolean;
};

/** Busca uma pessoa por nome e permite escolher exatamente uma. */
export function SeletorPessoa({ pessoa, aoMudar, desabilitado }: SeletorPessoaProps) {
  const [termo, setTermo] = useState("");
  const { data: resultados, isFetching } = useBuscaUsuarioPorNome(termo);

  if (pessoa) {
    return (
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <p className="font-medium text-foreground">{pessoa.nome}</p>
          <p className="text-sm text-muted-foreground">Projeto {pessoa.projeto}</p>
        </div>
        <Button
          variante="fantasma"
          icone={<X className="h-4 w-4" />}
          disabled={desabilitado}
          onClick={() => aoMudar(null)}
        >
          Trocar pessoa
        </Button>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-3">
      <div className="relative">
        <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground" />
        <Input
          placeholder="Buscar pessoa por nome..."
          value={termo}
          onChange={(e) => setTermo(e.target.value)}
          disabled={desabilitado}
          className="pl-9"
        />
      </div>
      {isFetching && <p className="text-sm text-muted-foreground">Buscando...</p>}
      {!isFetching && termo.trim() !== "" && resultados?.length === 0 && (
        <p className="text-sm text-muted-foreground">Nenhuma pessoa encontrada com esse nome.</p>
      )}
      <ul className="flex flex-col gap-1">
        {resultados?.map(({ usuario }) => (
          <li key={usuario.id}>
            <button
              type="button"
              disabled={desabilitado}
              onClick={() => aoMudar(usuario)}
              className="flex w-full flex-col rounded-md border border-border px-3 py-2 text-left text-sm hover:bg-secondary disabled:cursor-not-allowed disabled:opacity-50"
            >
              <span className="font-medium text-foreground">{usuario.nome}</span>
              <span className="text-muted-foreground">Projeto {usuario.projeto}</span>
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}
