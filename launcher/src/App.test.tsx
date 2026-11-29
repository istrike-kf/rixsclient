import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import App from "./App";

function renderApp() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <App />
    </QueryClientProvider>,
  );
}

describe("App", () => {
  it("mostra o nome do launcher e o botão Jogar", async () => {
    Object.defineProperty(navigator, "languages", { value: ["pt-BR"], configurable: true });
    renderApp();
    expect(screen.getByRole("heading", { name: "Rixs Launcher" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Jogar" })).toBeInTheDocument();
    expect(await screen.findByText("rixs-core: modo navegador")).toBeInTheDocument();
  });
});
