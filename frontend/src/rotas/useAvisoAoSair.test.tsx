import { renderHook } from "@testing-library/react";
import { expect, it } from "vitest";
import { useAvisoAoSair } from "./useAvisoAoSair";

/** O navegador pergunta antes de sair quando alguém cancela o beforeunload. */
function pergunta(): boolean {
  return !window.dispatchEvent(new Event("beforeunload", { cancelable: true }));
}

it("só pergunta enquanto há o que perder", () => {
  const { rerender, unmount } = renderHook(
    ({ haOQuePerder }) => {
      useAvisoAoSair(haOQuePerder);
    },
    { initialProps: { haOQuePerder: false } },
  );
  expect(pergunta()).toBe(false);

  rerender({ haOQuePerder: true });
  expect(pergunta()).toBe(true);

  unmount();
  expect(pergunta()).toBe(false);
});
