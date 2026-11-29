"use client";

import { motion, useReducedMotion } from "motion/react";
import { useMemo } from "react";

const COLORS = ["#ff5a36", "#2459e0", "#ffc85a", "#0a8a5c", "#7239e6", "#ff7ab2"];

/** Lluvia de confeti para celebrar una oferta. Se monta, explota y se queda quieto (pointer-events: none). */
export function Confetti({ burst }: { burst: number }) {
  const reduce = useReducedMotion();
  const pieces = useMemo(
    () =>
      Array.from({ length: 70 }, (_, i) => {
        // pseudoaleatorio determinista por pieza y ráfaga
        const r = (n: number) => {
          const x = Math.sin((i + 1) * 9301 + burst * 49297 + n * 233) * 10000;
          return x - Math.floor(x);
        };
        return {
          x: (r(1) - 0.5) * 900,
          y: -(200 + r(2) * 420),
          rotate: r(3) * 720 - 360,
          w: 6 + r(4) * 8,
          h: 8 + r(5) * 10,
          color: COLORS[i % COLORS.length],
          delay: r(6) * 0.15,
          round: r(7) > 0.6,
        };
      }),
    [burst],
  );

  if (reduce || burst === 0) return null;

  return (
    <div key={burst} className="pointer-events-none fixed inset-0 z-50 overflow-hidden" aria-hidden>
      {pieces.map((p, i) => (
        <motion.span
          key={i}
          className="absolute top-1/2 left-1/2"
          style={{ width: p.w, height: p.h, background: p.color, borderRadius: p.round ? 999 : 2 }}
          initial={{ x: 0, y: 0, opacity: 1, rotate: 0, scale: 0.6 }}
          animate={{ x: p.x, y: [0, p.y, p.y + 900], rotate: p.rotate, opacity: [1, 1, 0], scale: 1 }}
          transition={{ duration: 2.2, delay: p.delay, ease: [0.2, 0.7, 0.4, 1], times: [0, 0.35, 1] }}
        />
      ))}
    </div>
  );
}
