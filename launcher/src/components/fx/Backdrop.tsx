/**
 * Fundo do launcher na identidade Rixs: quase preto, uma faixa de listras no ângulo do corte,
 * um feixe carmim fino atravessando a tela e, de vez em quando, um risco que corta o fundo.
 * Com "reduzir animações" fica parado.
 */
export function Backdrop({ reduceMotion }: { reduceMotion: boolean }) {
  return (
    <div
      className="pointer-events-none fixed inset-0 -z-10 overflow-hidden bg-ink"
      aria-hidden="true"
    >
      {/* Luz carmim baixa, vinda do canto de baixo à direita. */}
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_70%_60%_at_85%_110%,color-mix(in_srgb,var(--rx-accent-strong)_22%,transparent)_0%,transparent_70%)]" />
      {/* Faixa diagonal de listras. */}
      <div
        className="rx-stripes absolute inset-0 opacity-70"
        style={{
          clipPath: "polygon(58% 0, 86% 0, 62% 100%, 34% 100%)",
          maskImage:
            "linear-gradient(to bottom, transparent 0%, black 45%, black 75%, transparent 100%)",
        }}
      />
      {/* Feixe: o corte do "R/" atravessando a tela. */}
      <div
        className="absolute left-[64%] top-1/2 h-[160vh] w-px origin-center bg-gradient-to-b from-transparent via-accent/50 to-transparent"
        style={{ transform: "translate(-50%, -50%) rotate(30deg)" }}
      />
      <div
        className="absolute left-[67%] top-1/2 h-[120vh] w-px origin-center bg-gradient-to-b from-transparent via-accent/20 to-transparent"
        style={{ transform: "translate(-50%, -50%) rotate(30deg)" }}
      />
      {!reduceMotion && (
        <div className="rx-streak absolute left-0 top-0 h-px w-[40vw] bg-gradient-to-r from-transparent via-accent to-white/80 opacity-0" />
      )}
      {/* Vinheta. */}
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,transparent_55%,rgba(0,0,0,0.55)_100%)]" />
    </div>
  );
}
