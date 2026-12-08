import { AdministradorForm } from "@/features/administradores/components/AdministradorForm";
import { AdministradorLista } from "@/features/administradores/components/AdministradorLista";
import { PainelAuditoria } from "@/features/auditoria/components/PainelAuditoria";

export function Administradores() {
  return (
    <div className="flex flex-col gap-8">
      <div className="flex flex-col gap-6 lg:flex-row lg:items-start">
        <div className="lg:w-[28rem] lg:shrink-0">
          <AdministradorForm />
        </div>
        <div className="flex-1">
          <AdministradorLista />
        </div>
      </div>
      <div>
        <PainelAuditoria />
      </div>
    </div>
  );
}
