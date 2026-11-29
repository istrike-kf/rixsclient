import { useEffect, useRef } from "react";

type Ember = { x: number; y: number; vy: number; vx: number; r: number; hue: number; life: number };

/**
 * Fundo vivo do launcher: brasas subindo e luzes que respiram, num canvas atrás de tudo.
 * Com "reduzir animações" vira um quadro parado.
 */
export function Embers({ reduceMotion }: { reduceMotion: boolean }) {
  const ref = useRef<HTMLCanvasElement>(null);

  useEffect(() => {
    const canvas = ref.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;
    let raf = 0;
    let w = 0;
    let h = 0;
    const dpr = Math.min(2, window.devicePixelRatio || 1);
    const embers: Ember[] = [];
    const spawn = (initial: boolean): Ember => ({
      x: Math.random() * w,
      y: initial ? Math.random() * h : h + 10,
      vy: 0.15 + Math.random() * 0.55,
      vx: (Math.random() - 0.5) * 0.15,
      r: 0.6 + Math.random() * 1.6,
      hue: Math.random() > 0.72 ? 32 : 350,
      life: Math.random() * Math.PI * 2,
    });
    const resize = () => {
      w = canvas.clientWidth;
      h = canvas.clientHeight;
      canvas.width = w * dpr;
      canvas.height = h * dpr;
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      embers.length = 0;
      const n = Math.round((w * h) / 16000);
      for (let i = 0; i < n; i++) embers.push(spawn(true));
    };
    resize();
    window.addEventListener("resize", resize);

    const draw = (t: number) => {
      ctx.clearRect(0, 0, w, h);
      // Luzes grandes que respiram.
      const breathe = 0.75 + 0.25 * Math.sin(t / 2400);
      const glow = (x: number, y: number, r: number, color: string, a: number) => {
        const g = ctx.createRadialGradient(x, y, 0, x, y, r);
        g.addColorStop(0, color.replace("A", String(a)));
        g.addColorStop(1, color.replace("A", "0"));
        ctx.fillStyle = g;
        ctx.fillRect(x - r, y - r, r * 2, r * 2);
      };
      glow(w * 0.5, h * 1.15, h * 1.1, "rgba(255,46,77,A)", 0.22 * breathe);
      glow(w * 0.1, h * 0.05, h * 0.6, "rgba(255,120,60,A)", 0.07);
      glow(w * 0.92, h * 0.25, h * 0.55, "rgba(140,60,255,A)", 0.06);
      const sweep = ((t % 11000) / 11000) * 1.6 - 0.3;
      glow(w * sweep, h * 0.4, h * 0.6, "rgba(255,210,220,A)", 0.035);
      // Brasas.
      for (const e of embers) {
        if (!reduceMotion) {
          e.y -= e.vy;
          e.x += e.vx + Math.sin(t / 1300 + e.life) * 0.12;
          if (e.y < -10) Object.assign(e, spawn(false));
        }
        const fade = Math.max(0, Math.min(1, e.y / h));
        const a = (0.35 + 0.4 * Math.sin(t / 600 + e.life) ** 2) * fade;
        const color = e.hue === 32 ? `rgba(255,179,71,${a})` : `rgba(255,46,77,${a})`;
        const g = ctx.createRadialGradient(e.x, e.y, 0, e.x, e.y, e.r * 5);
        g.addColorStop(0, color);
        g.addColorStop(1, "rgba(0,0,0,0)");
        ctx.fillStyle = g;
        ctx.fillRect(e.x - e.r * 5, e.y - e.r * 5, e.r * 10, e.r * 10);
      }
      if (!reduceMotion) raf = requestAnimationFrame(draw);
    };
    raf = requestAnimationFrame(draw);
    return () => {
      cancelAnimationFrame(raf);
      window.removeEventListener("resize", resize);
    };
  }, [reduceMotion]);

  return (
    <div className="pointer-events-none fixed inset-0 -z-10" aria-hidden="true">
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,#1a0f17_0%,#0b0a10_55%,#07070a_100%)]" />
      <canvas ref={ref} className="absolute inset-0 h-full w-full" />
      <div className="rx-grain absolute inset-0 opacity-[0.06]" />
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,transparent_55%,rgba(0,0,0,0.65)_100%)]" />
    </div>
  );
}
