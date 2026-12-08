import { describe, expect, it } from "vitest";
import { usuarioSchema } from "@/features/usuarios/types";

const base = { nome: "Ana Costa", projeto: "Projeto Orion" };

describe("usuarioSchema", () => {
  it("aceita identificador no formato primeiro.ultimo", () => {
    expect(usuarioSchema.safeParse({ ...base, identificador: "ana.costa" }).success).toBe(true);
  });

  it.each(["Ana.Costa", "ana", "ana..costa", ""])("rejeita %j", (identificador) => {
    const r = usuarioSchema.safeParse({ ...base, identificador });
    expect(r.success).toBe(false);
  });

  it("mostra a mensagem de formato", () => {
    const r = usuarioSchema.safeParse({ ...base, identificador: "ana" });
    expect(r.success ? "" : r.error.issues[0].message).toBe("Use o formato primeiro.ultimo");
  });

  it("rejeita identificador acima de 100 caracteres e aceita 100", () => {
    const com = (n: number) => `${"a".repeat(n - 4)}.${"b".repeat(3)}`;
    expect(usuarioSchema.safeParse({ ...base, identificador: com(101) }).success).toBe(false);
    expect(usuarioSchema.safeParse({ ...base, identificador: com(100) }).success).toBe(true);
  });

  it("possui somente nome, identificador e projeto", () => {
    expect(Object.keys(usuarioSchema.shape).sort()).toEqual(["identificador", "nome", "projeto"]);
  });
});
