import { AnimatePresence, motion } from "framer-motion";
import { useEffect, useState } from "react";
import { useT } from "../../state/store";

const DURATION = 2100;
const EASE = [0.2, 0.8, 0.2, 1] as const;
/** Polígonos com o mesmo número de pontos, para o framer-motion interpolar o corte. */
const FULL = "polygon(-20% 0%, 120% 0%, 120% 100%, -40% 100%)";
const GONE = "polygon(140% 0%, 140% 0%, 120% 100%, 120% 100%)";

/**
 * Abertura: uma faixa carmim corta a tela, o logo aparece num corte diagonal e a cortina
 * sai cortando no mesmo ângulo. Clique ou qualquer tecla pula. Só aparece uma vez por sessão.
 */
export function Intro({ skip }: { skip: boolean }) {
  const t = useT();
  const [show, setShow] = useState(() => {
    if (skip) return false;
    try {
      return sessionStorage.getItem("rx-intro") !== "1";
    } catch {
      return true;
    }
  });

  useEffect(() => {
    if (!show) return;
    try {
      sessionStorage.setItem("rx-intro", "1");
    } catch {
      /* sem armazenamento: tudo bem */
    }
    const done = () => setShow(false);
    const id = window.setTimeout(done, DURATION);
    window.addEventListener("keydown", done);
    return () => {
      window.clearTimeout(id);
      window.removeEventListener("keydown", done);
    };
  }, [show]);

  return (
    <AnimatePresence>
      {show && (
        <motion.div
          key="intro"
          className="fixed inset-0 z-[100] grid cursor-pointer place-items-center overflow-hidden bg-ink"
          onClick={() => setShow(false)}
          initial={{ clipPath: FULL }}
          exit={{ clipPath: GONE }}
          transition={{ duration: 0.45, ease: [0.7, 0, 0.2, 1] }}
        >
          <div className="rx-stripes absolute inset-0 opacity-60" />
          <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,transparent_30%,var(--rx-ink)_80%)]" />
          {/* Faixa carmim que corta a tela. */}
          <motion.div
            className="absolute inset-y-[-10%] left-0 w-[22vw] bg-accent-strong"
            style={{ skewX: -30 }}
            initial={{ x: "-40vw" }}
            animate={{ x: "130vw" }}
            transition={{ duration: 0.55, delay: 0.1, ease: [0.6, 0, 0.3, 1] }}
          />
          <motion.div
            className="absolute inset-y-[-10%] left-0 w-[3px] bg-white"
            style={{ skewX: -30 }}
            initial={{ x: "-40vw" }}
            animate={{ x: "130vw" }}
            transition={{ duration: 0.55, delay: 0.16, ease: [0.6, 0, 0.3, 1] }}
          />
          <div className="relative flex flex-col items-center">
            <motion.img
              src="/rixs-logo.svg"
              alt=""
              width={420}
              height={159}
              draggable={false}
              initial={{ clipPath: "polygon(0% 0%, 0% 0%, -30% 100%, -30% 100%)", x: -24 }}
              animate={{ clipPath: "polygon(0% 0%, 130% 0%, 100% 100%, -30% 100%)", x: 0 }}
              transition={{ duration: 0.5, delay: 0.42, ease: EASE }}
            />
            <motion.div
              className="mt-6 h-[2px] w-72 origin-left bg-accent"
              initial={{ scaleX: 0 }}
              animate={{ scaleX: 1 }}
              transition={{ duration: 0.35, delay: 0.8, ease: EASE }}
            />
            <motion.p
              className="rx-display mt-4 text-sm tracking-[0.6em] text-fg-muted"
              initial={{ opacity: 0, y: 8 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.3, delay: 1.0, ease: EASE }}
            >
              {t("app.slogan")}
            </motion.p>
          </div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
