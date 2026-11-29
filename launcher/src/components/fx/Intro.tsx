import { AnimatePresence, motion } from "framer-motion";
import { useEffect, useState } from "react";

const DURATION = 2300;

/**
 * Abertura cinematográfica: barras de cinema, logo surgindo com brilho, nome com letras
 * espaçadas e a cortina abrindo. Clique ou qualquer tecla pula. Só aparece uma vez por sessão.
 */
export function Intro({ skip }: { skip: boolean }) {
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
          className="fixed inset-0 z-[100] grid cursor-pointer place-items-center bg-black"
          onClick={() => setShow(false)}
          exit={{ opacity: 0 }}
          transition={{ duration: 0.7, ease: [0.65, 0, 0.35, 1] }}
        >
          <motion.div
            className="absolute inset-x-0 top-0 bg-black"
            initial={{ height: "50%" }}
            animate={{ height: "9%" }}
            transition={{ duration: 1.1, ease: [0.65, 0, 0.35, 1], delay: 0.15 }}
            style={{ zIndex: 2 }}
          />
          <motion.div
            className="absolute inset-x-0 bottom-0 bg-black"
            initial={{ height: "50%" }}
            animate={{ height: "9%" }}
            transition={{ duration: 1.1, ease: [0.65, 0, 0.35, 1], delay: 0.15 }}
            style={{ zIndex: 2 }}
          />
          <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_center,#2a0b14_0%,#07070a_70%)]" />
          <div className="relative flex flex-col items-center">
            <motion.div
              className="absolute -inset-24 rounded-full bg-accent blur-3xl"
              initial={{ opacity: 0, scale: 0.6 }}
              animate={{ opacity: 0.35, scale: 1 }}
              transition={{ duration: 1.4, delay: 0.5 }}
            />
            <motion.img
              src="/rixs-icon.svg"
              alt=""
              width={132}
              height={132}
              className="relative rounded-3xl"
              initial={{ opacity: 0, scale: 1.25, filter: "blur(14px)" }}
              animate={{ opacity: 1, scale: 1, filter: "blur(0px)" }}
              transition={{ duration: 1.1, delay: 0.45, ease: [0.16, 1, 0.3, 1] }}
            />
            <motion.div
              className="relative mt-7 text-2xl font-extrabold tracking-[0.6em] text-white"
              initial={{ opacity: 0, letterSpacing: "1.2em" }}
              animate={{ opacity: 1, letterSpacing: "0.6em" }}
              transition={{ duration: 1.2, delay: 0.9, ease: [0.16, 1, 0.3, 1] }}
            >
              RIXS<span className="text-accent"> CLIENT</span>
            </motion.div>
            <motion.div
              className="relative mt-4 h-px w-64 bg-gradient-to-r from-transparent via-accent to-transparent"
              initial={{ scaleX: 0 }}
              animate={{ scaleX: 1 }}
              transition={{ duration: 0.9, delay: 1.3 }}
            />
          </div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
