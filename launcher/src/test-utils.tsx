import { render } from "@testing-library/react";
import App from "./App";
import { setBackend } from "./api/backend";
import { createMockBackend, type MockOptions } from "./api/mock";
import { useStore } from "./state/store";

/** Renderiza o app com um backend simulado novo e o estado zerado. */
export function renderApp(opts: MockOptions = {}, onboardingDone = false) {
  const b = createMockBackend({ stepMs: 20, ...opts });
  if (onboardingDone)
    void b.saveSettings({
      ...useStore.getState().settings,
      onboardingCompleted: true,
      locale: "pt-BR",
    });
  else
    void b.saveSettings({
      ...useStore.getState().settings,
      onboardingCompleted: false,
      locale: "pt-BR",
    });
  setBackend(b);
  useStore.setState({
    page: "home",
    logs: [],
    lastExit: null,
    playError: null,
    phase: "idle",
    progress: null,
  });
  return { backend: b, ...render(<App />) };
}
