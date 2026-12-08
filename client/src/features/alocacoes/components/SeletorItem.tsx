import { type IDetectedBarcode, Scanner } from "@yudiel/react-qr-scanner";
import { CameraOff, QrCode, X } from "lucide-react";
import { useState } from "react";
import { Button } from "@/components/ui/Button";
import { Input } from "@/components/ui/Input";
import { StatusBadge } from "@/components/ui/StatusBadge";
import { useEquipamentoPorCodigo } from "@/features/equipamentos/api";
import type { Equipamento } from "@/lib/types";

type SeletorItemProps = {
  /** Código confirmado (lido pelo QR ou digitado); `null` enquanto nada foi escolhido. */
  codigo: string | null;
  aoMudar: (codigo: string | null) => void;
  desabilitado?: boolean;
};

/**
 * Escolhe um item individual: lê o QR code pela câmera ou aceita o código
 * digitado. O código só vira "item" depois de a API confirmar que ele existe.
 */
export function SeletorItem({ codigo, aoMudar, desabilitado }: SeletorItemProps) {
  const [digitado, setDigitado] = useState("");
  const [erroCamera, setErroCamera] = useState<string | null>(null);
  const { data: equipamento, isFetching, isError } = useEquipamentoPorCodigo(codigo ?? "");

  function aoDetectar(resultados: IDetectedBarcode[]) {
    const lido = resultados[0]?.rawValue?.trim();
    if (lido && lido !== codigo) aoMudar(lido);
  }

  function confirmarDigitado() {
    const valor = digitado.trim();
    if (!valor) return;
    aoMudar(valor);
    setDigitado("");
  }

  if (codigo) {
    return (
      <div className="flex flex-col gap-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <p className="font-mono text-sm text-foreground">{codigo}</p>
          <Button
            variante="fantasma"
            icone={<X className="h-4 w-4" />}
            disabled={desabilitado}
            onClick={() => aoMudar(null)}
          >
            Trocar item
          </Button>
        </div>
        {isFetching && <p className="text-sm text-muted-foreground">Buscando...</p>}
        {isError && <p className="text-sm text-destructive">código não reconhecido</p>}
        {equipamento && <ResumoItem equipamento={equipamento} />}
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-4">
      <div className="overflow-hidden rounded-lg border border-border">
        <Scanner
          onScan={aoDetectar}
          onError={(erro) => setErroCamera(erro instanceof Error ? erro.message : String(erro))}
          formats={["qr_code"]}
          constraints={{ facingMode: "environment" }}
          components={{ finder: true }}
        />
      </div>
      {erroCamera && (
        <p className="flex items-start gap-2 text-sm text-muted-foreground">
          <CameraOff className="mt-0.5 h-4 w-4 shrink-0 text-destructive" />
          Não foi possível acessar a câmera. Digite o código do item abaixo.
        </p>
      )}
      <form
        className="flex gap-2"
        onSubmit={(e) => {
          e.preventDefault();
          confirmarDigitado();
        }}
      >
        <Input
          placeholder="Ou digite o código do item..."
          value={digitado}
          onChange={(e) => setDigitado(e.target.value)}
          disabled={desabilitado}
        />
        <Button
          type="submit"
          variante="secundaria"
          icone={<QrCode className="h-4 w-4" />}
          disabled={desabilitado || digitado.trim() === ""}
        >
          Usar
        </Button>
      </form>
    </div>
  );
}

function ResumoItem({ equipamento }: { equipamento: Equipamento }) {
  return (
    <div className="flex flex-col gap-1 border-t border-border pt-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="font-serif text-lg text-foreground">{equipamento.nome}</h3>
        <StatusBadge status={equipamento.status} />
      </div>
      <p className="text-sm text-muted-foreground">Marca: {equipamento.marca}</p>
      {equipamento.usuarioAtual && (
        <p className="text-sm text-muted-foreground">Com: {equipamento.usuarioAtual.nome}</p>
      )}
    </div>
  );
}
