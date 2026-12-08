import { describe, expect, it } from "vitest";
import { cn } from "@/lib/utils";

describe("cn", () => {
  it("junta classes ignorando valores falsy", () => {
    expect(cn("a", false, "b", undefined, null, "c")).toBe("a b c");
  });
});
